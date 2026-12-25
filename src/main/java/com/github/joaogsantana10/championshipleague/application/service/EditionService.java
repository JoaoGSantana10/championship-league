package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.EditionRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.EditionResponse;
import com.github.joaogsantana10.championshipleague.application.exception.BadRequestException;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.*;
import org.springframework.stereotype.Service;

@Service
public class EditionService {
    private final EditionRepository editionRepository;
    private final OrganizerRepository organizerRepository;
    private final LeagueRepository leagueRepository;

    public EditionService(EditionRepository editionRepository, OrganizerRepository organizerRepository,
                          LeagueRepository leagueRepository) {
        this.editionRepository = editionRepository;
        this.organizerRepository = organizerRepository;
        this.leagueRepository = leagueRepository;
    }

    public EditionResponse registerEdition(EditionRequest editionRequest) {
        if (editionRequest.organizerId() == null || editionRequest.leagueId() == null) {
            throw new BadRequestException("Organizer ID and League ID cannot be null.");
        }
        Organizer organizer = organizerRepository.findById(editionRequest.organizerId())
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));
        League league = leagueRepository.findById(editionRequest.leagueId())
                .orElseThrow(() -> new ResourceNotFoundException("League not found"));
        Edition edition = new Edition(editionRequest.startOfRegistration(), editionRequest.endOfRegistration(),
                editionRequest.seatLimit(), organizer, league);
        Edition savedEdition = editionRepository.save(edition);
        return new EditionResponse(savedEdition.getId(), savedEdition.getOrganizer().getId(),
                savedEdition.getLeague().getId(), savedEdition.getStartOfRegistration(),
                savedEdition.getEndOfRegistration(), savedEdition.getSeatLimit());
    }
}
