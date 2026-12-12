package com.github.joaogsantana10.championshipleague.application.dto.input;

import java.util.UUID;

public record HandleRegistrationRequest(UUID registrationId, UUID organizerId){
}
