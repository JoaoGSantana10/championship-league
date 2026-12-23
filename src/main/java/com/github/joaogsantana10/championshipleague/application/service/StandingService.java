package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.HandlePointsDeductionRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.HandlePointsDeductionResponse;
import com.github.joaogsantana10.championshipleague.application.dto.output.StandingResponse;
import com.github.joaogsantana10.championshipleague.application.exception.BadRequestException;
import com.github.joaogsantana10.championshipleague.application.exception.InternalServerErrorException;
import com.github.joaogsantana10.championshipleague.application.exception.NotAllowedException;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.*;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class StandingService {
    private final RegistrationRepository registrationRepository;
    private final StandingRepository standingRepository;
    private final MatchRepository matchRepository;
    private final EditionRepository editionRepository;

    public StandingService(RegistrationRepository registrationRepository, StandingRepository standingRepository,
                           MatchRepository matchRepository, EditionRepository editionRepository) {
        this.registrationRepository = registrationRepository;
        this.standingRepository = standingRepository;
        this.matchRepository = matchRepository;
        this.editionRepository = editionRepository;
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

    private Standing findStandingForOrganizer(HandlePointsDeductionRequest handlePointsDeductionRequest) {
        if (handlePointsDeductionRequest.editionId() == null || handlePointsDeductionRequest.teamId() == null
                || handlePointsDeductionRequest.organizerId() == null) {
            throw new BadRequestException("Edition ID, Team ID, and Organizer ID must not be null.");
        }
        Registration registration = registrationRepository.findByEditionIdAndTeamId(
                        handlePointsDeductionRequest.editionId(), handlePointsDeductionRequest.teamId())
                .orElseThrow(() -> new ResourceNotFoundException("Registration not found for editionId: "
                        + handlePointsDeductionRequest.editionId() + " and teamId: "
                        + handlePointsDeductionRequest.teamId()));
        if (!registration.getEdition().getOrganizer().getId().equals(handlePointsDeductionRequest.organizerId())) {
            throw new NotAllowedException("Organizer with ID " + handlePointsDeductionRequest.organizerId() +
                    " is not allowed to deduct points for this edition.");
        }
        return standingRepository.findByRegistrationId(registration.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Standing not found for registrationId: "
                        + registration.getId()));
    }

    public HandlePointsDeductionResponse applyPointsDeduction(
            HandlePointsDeductionRequest handlePointsDeductionRequest) {
        if (handlePointsDeductionRequest.pointsDeduction() == null ||
                handlePointsDeductionRequest.pointsDeduction() <= 0 ) {
            throw new BadRequestException("Points deduction must be a positive integer.");
        }

        Standing standing = findStandingForOrganizer(handlePointsDeductionRequest);

        standing.applyPointsDeduction(handlePointsDeductionRequest.pointsDeduction());
        standingRepository.save(standing);
        return new HandlePointsDeductionResponse(
                handlePointsDeductionRequest.editionId(),
                handlePointsDeductionRequest.teamId(),
                standing.getPointsDeduction(),
                standing.pointsTotalAfterDeduction()
        );
    }

    public HandlePointsDeductionResponse correctPointsDeduction(
            HandlePointsDeductionRequest handlePointsDeductionRequest) {
        if (handlePointsDeductionRequest.pointsDeduction() == null ||
            handlePointsDeductionRequest.pointsDeduction() < 0 ) {
            throw new BadRequestException("Points deduction must be a non-negative integer.");
        }
        Standing standing = findStandingForOrganizer(handlePointsDeductionRequest);
        standing.correctPointsDeduction(handlePointsDeductionRequest.pointsDeduction());
        standingRepository.save(standing);
        return new HandlePointsDeductionResponse(
                handlePointsDeductionRequest.editionId(),
                handlePointsDeductionRequest.teamId(),
                standing.getPointsDeduction(),
                standing.pointsTotalAfterDeduction()
        );
    }

    @Transactional(readOnly = true)
    public List<StandingResponse> findStandingsByEdition(UUID editionId) {
        if (editionId == null) {
            throw new BadRequestException("Edition ID must not be null.");
        }
        editionRepository.findById(editionId)
         .orElseThrow(() -> new ResourceNotFoundException("No edition found for editionId: " + editionId));

        List<Standing> standings = new ArrayList<>(standingRepository.findByRegistrationEditionId(editionId));

        standings.sort(Comparator
                .comparing(Standing::pointsTotalAfterDeduction, Comparator.reverseOrder())
                .thenComparing(Standing::getWins, Comparator.reverseOrder())
                .thenComparing(Standing::goalDifference, Comparator.reverseOrder())
                .thenComparing(Standing::getGoalsFor, Comparator.reverseOrder())
                .thenComparing(t -> t.getRegistration().getTeam().getName(), String.CASE_INSENSITIVE_ORDER));

        return createRankedStandings(standings);
    }

    private static @NonNull List<StandingResponse> createRankedStandings(List<Standing> standings) {
        List<StandingResponse> rankedStandings = new ArrayList<>();
        for (int i = 0; i < standings.size(); i++) {
            Standing standing = standings.get(i);
            rankedStandings.add(new  StandingResponse(
                    standing.getRegistration().getTeam().getName(),
                    standing.getWins(),
                    standing.getDraws(),
                    standing.getLosses(),
                    standing.getGoalsFor(),
                    standing.getGoalsAgainst(),
                    standing.getPointsDeduction(),
                    standing.pointsTotalAfterDeduction(),
                    standing.goalDifference(),
                    i + 1
            ));
        }
        return rankedStandings;
    }
}
