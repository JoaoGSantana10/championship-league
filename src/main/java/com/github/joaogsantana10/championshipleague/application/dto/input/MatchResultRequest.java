package com.github.joaogsantana10.championshipleague.application.dto.input;

import java.util.UUID;

public record MatchResultRequest(UUID organizerId, UUID matchId, Integer homeScore, Integer awayScore) {
}
