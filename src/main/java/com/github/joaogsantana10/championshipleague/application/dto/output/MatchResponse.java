package com.github.joaogsantana10.championshipleague.application.dto.output;

import java.time.LocalDateTime;
import java.util.UUID;

public record MatchResponse(
        UUID matchId,
        int matchDay,
        LocalDateTime matchDate,
        UUID homeTeamId,
        String homeTeamName,
        UUID awayTeamId,
        String awayTeamName,
        Integer homeScore,
        Integer awayScore
) {
}
