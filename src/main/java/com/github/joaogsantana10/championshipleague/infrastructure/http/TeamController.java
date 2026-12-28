package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.dto.input.TeamRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.TeamResponse;
import com.github.joaogsantana10.championshipleague.application.service.TeamService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/teams")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamResponse registerTeam(@RequestBody TeamRequest request) {
        return teamService.registerTeam(request);
    }
}
