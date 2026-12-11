package com.github.joaogsantana10.championshipleague.application.dto.output;

import java.time.LocalDateTime;
import java.util.UUID;

public record EditionResponse(
        UUID id,
        UUID organizerId,
        UUID leagueId,
        LocalDateTime startOfRegistration,
        LocalDateTime endOfRegistration,
        int seatLimit
) {
}
