package com.github.joaogsantana10.championshipleague.application.dto.input;

import com.github.joaogsantana10.championshipleague.domain.Registration;
import com.github.joaogsantana10.championshipleague.domain.RegistrationStatus;

import java.util.UUID;

public record HandleRegistrationRequest(
        UUID registrationId,
        UUID organizerId,
        UUID editionId,
        RegistrationStatus status
) {
}
