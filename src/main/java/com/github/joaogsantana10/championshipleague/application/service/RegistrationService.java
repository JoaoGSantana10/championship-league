package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.RegistrationRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.RegistrationResponse;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class RegistrationService {
    private final RegistrationRepository registrationRepository;
    private final EditionRepository editionRepository;
    private final TeamRepository teamRepository;

    public RegistrationService(RegistrationRepository registrationRepository, EditionRepository editionRepository,
                               TeamRepository teamRepository) {
        this.registrationRepository = registrationRepository;
        this.editionRepository = editionRepository;
        this.teamRepository = teamRepository;
    }

    public RegistrationResponse registerTeamInEdition(RegistrationRequest registrationRequest) {
        Edition edition = editionRepository.findById(registrationRequest.editionId())
                .orElseThrow(() -> new ResourceNotFoundException("Edition not found"));
        Team team = teamRepository.findById(registrationRequest.teamId())
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        if (!edition.isRegistrationOpen(LocalDateTime.now())){
            throw new IllegalStateException("Registration is closed for this edition.");
        }
        if (registrationRepository.existsByEditionIdAndTeamId(registrationRequest.editionId(),
                registrationRequest.teamId())) {
            throw new IllegalStateException("Team is already registered for this edition.");
        }
        Registration registration = new Registration(edition, team);
        Registration savedRegistration = registrationRepository.save(registration);
        return new RegistrationResponse(savedRegistration.getId(), savedRegistration.getEdition().getId(),
                savedRegistration.getTeam().getId(), savedRegistration.getStatus());
    }
}
