package com.github.joaogsantana10.championshipleague.infrastructure.http;

import java.time.LocalDateTime;

public record CreateCalendarBody(
        LocalDateTime firstMatchDate,
        int matchIntervalDays
) {
}
