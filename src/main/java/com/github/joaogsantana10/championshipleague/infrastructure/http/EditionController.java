package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.dto.input.EditionRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.EditionResponse;
import com.github.joaogsantana10.championshipleague.application.service.EditionService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/leagues/{leagueId}/editions")
public class EditionController {

    private final EditionService editionService;

    public EditionController(EditionService editionService) {
        this.editionService = editionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EditionResponse registerEdition(@PathVariable UUID leagueId,
                                           @RequestHeader("X-Organizer-Id") UUID organizerId,
                                           @RequestBody CreateEditionBody body){
        var request = new EditionRequest(
                organizerId,
                leagueId,
                body.startOfRegistration(),
                body.endOfRegistration(),
                body.seatLimit()
        );
        return editionService.registerEdition(request);
    }
}
