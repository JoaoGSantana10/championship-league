package com.github.joaogsantana10.championshipleague.application.dto.output;

import java.time.LocalDateTime;
import java.util.UUID;

public record CorrectMatchResultResponse(
        UUID matchId,
        UUID editionId,
        UUID homeTeamId,
        UUID awayTeamId,
        Integer homeScore,
        Integer awayScore,
        int matchDay,
        LocalDateTime matchDate
) {
}
