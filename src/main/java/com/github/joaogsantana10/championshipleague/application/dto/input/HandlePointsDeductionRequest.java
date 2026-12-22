package com.github.joaogsantana10.championshipleague.application.dto.input;

import java.util.UUID;

public record HandlePointsDeductionRequest(
        UUID editionId,
        UUID teamId,
        UUID organizerId,
        Integer pointsDeduction
) {
}
