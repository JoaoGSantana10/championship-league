package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.dto.input.HandleRegistrationRequest;
import com.github.joaogsantana10.championshipleague.application.dto.input.RegistrationRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.EditionRegistrationResponse;
import com.github.joaogsantana10.championshipleague.application.dto.output.RegistrationResponse;
import com.github.joaogsantana10.championshipleague.application.service.RegistrationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/editions/{editionId}/registrations")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse registerTeamInEdition(@PathVariable UUID editionId,
                                      @RequestHeader ("X-Team-Id") UUID teamId) {
        var request = new RegistrationRequest(
                editionId,
                teamId
        );
        return registrationService.registerTeamInEdition(request);
    }

    @PatchMapping("{registrationId}")
    public RegistrationResponse updateRegistrationStatus(@PathVariable UUID editionId,
                                                         @PathVariable UUID registrationId,
                                                         @RequestHeader ("X-Organizer-Id") UUID organizerId,
                                                         @RequestBody UpdateRegistrationStatusBody body) {
        var request = new HandleRegistrationRequest(
                registrationId,
                organizerId,
                editionId,
                body.status()
        );
        return registrationService.changeStatus(request);
    }

    @GetMapping
    public List<EditionRegistrationResponse> getRegistrationsForEdition(@PathVariable UUID editionId,
                                                                       @RequestHeader ("X-Organizer-Id")
                                                                       UUID organizerId) {
        return registrationService.findRegistrationsByEditionId(editionId, organizerId);
    }
}
