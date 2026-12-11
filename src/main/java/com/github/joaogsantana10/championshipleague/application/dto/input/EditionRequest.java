package com.github.joaogsantana10.championshipleague.application.dto.input;

import java.time.LocalDateTime;
import java.util.UUID;

public record EditionRequest(
        UUID organizerId,
        UUID leagueId,
        LocalDateTime startOfRegistration,
        LocalDateTime endOfRegistration,
        int seatLimit
) {
}
