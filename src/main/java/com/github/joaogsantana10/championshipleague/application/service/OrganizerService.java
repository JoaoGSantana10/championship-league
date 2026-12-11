package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.OrganizerRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.OrganizerResponse;
import com.github.joaogsantana10.championshipleague.domain.Organizer;
import com.github.joaogsantana10.championshipleague.domain.OrganizerRepository;
import org.springframework.stereotype.Service;

@Service
public class OrganizerService {
    private final OrganizerRepository organizerRepository;

    public OrganizerService(OrganizerRepository organizerRepository) {
        this.organizerRepository = organizerRepository;
    }

    public OrganizerResponse registerOrganizer(OrganizerRequest organizerRequest) {
        Organizer organizer = new Organizer(organizerRequest.name());
        Organizer savedOrganizer = organizerRepository.save(organizer);
        return new OrganizerResponse((savedOrganizer.getId()), savedOrganizer.getName());
    }
}
