package com.github.joaogsantana10.championshipleague.application.dto.output;

import com.github.joaogsantana10.championshipleague.domain.RegistrationStatus;

import java.util.UUID;

public record EditionRegistrationResponse(
        UUID registrationId,
        UUID teamId,
        String teamName,
        RegistrationStatus status
) {
}
