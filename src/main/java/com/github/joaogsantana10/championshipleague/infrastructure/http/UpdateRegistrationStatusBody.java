package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.domain.RegistrationStatus;

public record UpdateRegistrationStatusBody(
        RegistrationStatus status
) {
}
