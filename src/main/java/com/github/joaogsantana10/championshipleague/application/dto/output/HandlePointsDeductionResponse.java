package com.github.joaogsantana10.championshipleague.application.dto.output;

import java.util.UUID;

public record HandlePointsDeductionResponse(
        UUID editionId,
        UUID teamId,
        int pointsDeduction,
        int pointsTotalAfterDeduction
) {
}
