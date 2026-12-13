package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.CalendarGenerationRequest;
import com.github.joaogsantana10.championshipleague.application.exception.NotAllowedException;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class CalendarService {
    private final EditionRepository editionRepository;
    private final RegistrationRepository registrationRepository;
    private final MatchRepository matchRepository;

    public CalendarService(EditionRepository editionRepository, RegistrationRepository registrationRepository, MatchRepository matchRepository) {
        this.editionRepository = editionRepository;
        this.registrationRepository = registrationRepository;
        this.matchRepository = matchRepository;
    }

    public void generateCalendar(CalendarGenerationRequest calendarGenerationRequest) {
        Edition edition = editionRepository.findById(calendarGenerationRequest.editionId())
                .orElseThrow(() -> new ResourceNotFoundException("Edition not found"));

        if (!edition.getOrganizer().getId().equals(calendarGenerationRequest.organizerId())) {
            throw new NotAllowedException("Organizer not authorized for this edition.");
        }
        if (!edition.isRegistrationClosed(LocalDateTime.now())) {
            throw new IllegalStateException("Cannot generate calendar while registration is still open.");
        }
        boolean hasMatches = matchRepository.existsByEditionId(edition.getId());
        if (hasMatches) {
            throw new IllegalStateException("Calendar has already been generated for this edition.");
        }
        long approvedTeams = registrationRepository.countByEditionIdAndStatus(edition.getId(),
                RegistrationStatus.APPROVED);
        if (approvedTeams < 2) {
            throw new IllegalStateException("At least two approved teams are required to generate the calendar.");
        }

    }
}
