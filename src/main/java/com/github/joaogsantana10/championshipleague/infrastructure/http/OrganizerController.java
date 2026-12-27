package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.dto.input.OrganizerRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.OrganizerResponse;
import com.github.joaogsantana10.championshipleague.application.service.OrganizerService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/organizers")
public class OrganizerController {

    private final OrganizerService organizerService;

    public OrganizerController(OrganizerService organizerService) {
        this.organizerService = organizerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizerResponse registerOrganizer(@RequestBody OrganizerRequest request) {
        return organizerService.registerOrganizer(request);
    }
}
