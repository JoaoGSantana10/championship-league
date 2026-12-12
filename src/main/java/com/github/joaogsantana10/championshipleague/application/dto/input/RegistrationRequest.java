package com.github.joaogsantana10.championshipleague.application.dto.input;

import java.util.UUID;

public record RegistrationRequest(UUID editionId, UUID teamId) {
}
