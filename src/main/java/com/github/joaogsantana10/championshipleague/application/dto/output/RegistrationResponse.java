package com.github.joaogsantana10.championshipleague.application.dto.output;

import com.github.joaogsantana10.championshipleague.domain.RegistrationStatus;

import java.util.UUID;

public record RegistrationResponse(
        UUID id,
        UUID editionId,
        UUID teamId,
        RegistrationStatus status
) {
}
