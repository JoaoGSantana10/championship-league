package com.github.joaogsantana10.championshipleague.application.dto.input;

import java.util.UUID;

public record CorrectMatchResultRequest(UUID matchId, UUID organizerId, Integer homeScore, Integer awayScore) {
}
