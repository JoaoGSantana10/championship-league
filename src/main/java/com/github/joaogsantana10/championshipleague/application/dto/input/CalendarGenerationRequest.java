package com.github.joaogsantana10.championshipleague.application.dto.input;

import java.time.LocalDateTime;
import java.util.UUID;

public record CalendarGenerationRequest(UUID organizerId, UUID editionId, LocalDateTime firstMatchDate,
                                        int matchIntervalDays) {
}
