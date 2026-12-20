package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.exception.InternalServerErrorException;
import com.github.joaogsantana10.championshipleague.domain.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class StandingService {
    private final RegistrationRepository registrationRepository;
    private final StandingRepository standingRepository;
    private final MatchRepository matchRepository;

    public StandingService(RegistrationRepository registrationRepository, StandingRepository standingRepository, MatchRepository matchRepository) {
        this.registrationRepository = registrationRepository;
        this.standingRepository = standingRepository;
        this.matchRepository = matchRepository;
    }

    public void recalculateStanding(UUID editionId, UUID teamId) {
        Registration registration = registrationRepository.findByEditionIdAndTeamId(editionId, teamId)
                .orElseThrow(() -> new InternalServerErrorException("Registration not found for editionId: "
                        + editionId + " and teamId: " + teamId));
        Standing standing = standingRepository.findByRegistrationId(registration.getId())
                .orElseThrow(() -> new InternalServerErrorException("Standing not found for registrationId: "
                        + registration.getId()));
        List<Match> matches = matchRepository.findMatchesByEditionAndTeamAndScoreDefined(editionId, teamId);
        standing.recalculate(matches);
        standingRepository.save(standing);
    }

}
