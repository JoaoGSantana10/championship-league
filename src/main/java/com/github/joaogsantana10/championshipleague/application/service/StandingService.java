package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.HandlePointsDeductionRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.HandlePointsDeductionResponse;
import com.github.joaogsantana10.championshipleague.application.exception.BadRequestException;
import com.github.joaogsantana10.championshipleague.application.exception.InternalServerErrorException;
import com.github.joaogsantana10.championshipleague.application.exception.NotAllowedException;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class StandingService {
    private final RegistrationRepository registrationRepository;
    private final StandingRepository standingRepository;
    private final MatchRepository matchRepository;

    public StandingService(RegistrationRepository registrationRepository, StandingRepository standingRepository,
                           MatchRepository matchRepository) {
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
}
