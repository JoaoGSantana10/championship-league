package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.HandleRegistrationRequest;
import com.github.joaogsantana10.championshipleague.application.dto.input.RegistrationRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.EditionRegistrationResponse;
import com.github.joaogsantana10.championshipleague.application.dto.output.RegistrationResponse;
import com.github.joaogsantana10.championshipleague.application.exception.BadRequestException;
import com.github.joaogsantana10.championshipleague.application.exception.ConflictException;
import com.github.joaogsantana10.championshipleague.application.exception.NotAllowedException;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class RegistrationService {
    private final RegistrationRepository registrationRepository;
    private final EditionRepository editionRepository;
    private final TeamRepository teamRepository;
    private final StandingRepository standingRepository;
    private final MatchRepository matchRepository;

    public RegistrationService(RegistrationRepository registrationRepository, EditionRepository editionRepository,
                               TeamRepository teamRepository,
                               StandingRepository standingRepository, MatchRepository matchRepository) {
        this.registrationRepository = registrationRepository;
        this.editionRepository = editionRepository;
        this.teamRepository = teamRepository;
        this.standingRepository = standingRepository;
        this.matchRepository = matchRepository;
    }

    public RegistrationResponse registerTeamInEdition(RegistrationRequest registrationRequest) {
        if (registrationRequest.editionId() == null || registrationRequest.teamId() == null) {
            throw new BadRequestException("Edition ID and Team ID cannot be null.");
        }
        Edition edition = editionRepository.findById(registrationRequest.editionId())
                .orElseThrow(() -> new ResourceNotFoundException("Edition not found"));
        Team team = teamRepository.findById(registrationRequest.teamId())
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        if (!edition.isRegistrationOpen(LocalDateTime.now())) {
            throw new ConflictException("Registration is closed for this edition.");
        }
        if (registrationRepository.existsByEditionIdAndTeamId(registrationRequest.editionId(),
                registrationRequest.teamId())) {
            throw new ConflictException("Team is already registered for this edition.");
        }
        Registration registration = new Registration(edition, team);
        Registration savedRegistration = registrationRepository.save(registration);
        return new RegistrationResponse(savedRegistration.getId(), savedRegistration.getEdition().getId(),
                savedRegistration.getTeam().getId(), savedRegistration.getStatus());
    }

    private Registration findRegistrationForOrganizer(UUID registrationId, UUID organizerId, UUID editionId) {
        if (registrationId == null || organizerId == null || editionId == null) {
            throw new BadRequestException("Registration ID, Organizer ID, and Edition ID cannot be null.");
        }
        Registration registration = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration not found"));
        Organizer organizer = registration.getEdition().getOrganizer();
        if (!registration.getEdition().getId().equals(editionId)){
            throw new ResourceNotFoundException("Registration does not belong to the specified edition.");
        }
        if (!organizer.getId().equals(organizerId)) {
            throw new NotAllowedException("Organizer not authorized for this registration.");
        }
        return registration;
    }

    private RegistrationResponse approveRegistration(HandleRegistrationRequest handleRegistrationRequest) {
        Registration registration = findRegistrationForOrganizer(handleRegistrationRequest.registrationId(),
                handleRegistrationRequest.organizerId(), handleRegistrationRequest.editionId());

        boolean hasMatches = matchRepository.existsByEditionId(registration.getEdition().getId());
        if (hasMatches) {
            throw new ConflictException("Cannot approve registration with existing matches.");
        }

        long approved = registrationRepository.countByEditionIdAndStatus(registration.getEdition().getId(),
                RegistrationStatus.APPROVED);
        if (approved >= registration.getEdition().getSeatLimit()) {
            throw new ConflictException("Seat limit reached for this edition.");
        }

        registration.approve();

        standingRepository.save(new Standing(registration));

        return new RegistrationResponse(registration.getId(), registration.getEdition().getId(),
                registration.getTeam().getId(), registration.getStatus());
    }

    private RegistrationResponse rejectRegistration(HandleRegistrationRequest handleRegistrationRequest) {
        Registration registration = findRegistrationForOrganizer(handleRegistrationRequest.registrationId(),
                handleRegistrationRequest.organizerId(), handleRegistrationRequest.editionId());

        registration.reject();

        return new RegistrationResponse(registration.getId(), registration.getEdition().getId(),
                registration.getTeam().getId(), registration.getStatus());
    }

    @Transactional
    public RegistrationResponse changeStatus(HandleRegistrationRequest request) {
        if (request.status() == null) {
            throw new BadRequestException("Status cannot be null.");
        }
        return switch (request.status()) {
            case APPROVED -> approveRegistration(request);
            case REJECTED -> rejectRegistration(request);
            case PENDING -> throw new BadRequestException("Status must be APPROVED or REJECTED.");
        };
    }

    @Transactional(readOnly = true)
    public List<EditionRegistrationResponse> findRegistrationsByEditionId(UUID editionId, UUID organizerId) {
        if (editionId == null || organizerId == null) {
            throw new BadRequestException("Edition ID and Organizer ID must be provided");
        }
        Edition edition = editionRepository.findById(editionId)
                .orElseThrow(() -> new ResourceNotFoundException("Edition not found"));
        if (!edition.getOrganizer().getId().equals(organizerId)) {
            throw new NotAllowedException("Organizer not authorized for this edition.");
        }
        // OrderByStatusAsc relies on alphabetical order: APPROVED, PENDING, REJECTED.
        // A new status may change this order.
        return registrationRepository.findByEditionIdOrderByStatusAscTeamNameAsc(editionId)
                .stream()
                .map(registration -> new EditionRegistrationResponse(
                        registration.getId(),
                        registration.getTeam().getId(),
                        registration.getTeam().getName(),
                        registration.getStatus()
                ))
                .toList();
    }
}
