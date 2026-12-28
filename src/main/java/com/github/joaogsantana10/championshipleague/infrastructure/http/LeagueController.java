package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.dto.input.LeagueRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.LeagueResponse;
import com.github.joaogsantana10.championshipleague.application.service.LeagueService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/leagues")
public class LeagueController {

    private final LeagueService leagueService;

    public LeagueController(LeagueService leagueService) {
        this.leagueService = leagueService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeagueResponse registerLeague(@RequestBody LeagueRequest request) {
        return leagueService.registerLeague(request);
    }
}
