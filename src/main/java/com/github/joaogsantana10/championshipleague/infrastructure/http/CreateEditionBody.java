package com.github.joaogsantana10.championshipleague.infrastructure.http;

import java.time.LocalDateTime;

public record CreateEditionBody(
        LocalDateTime startOfRegistration,
        LocalDateTime endOfRegistration,
        int seatLimit
) {
}
