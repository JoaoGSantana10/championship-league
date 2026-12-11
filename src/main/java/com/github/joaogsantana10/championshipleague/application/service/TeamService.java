package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.TeamRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.TeamResponse;
import com.github.joaogsantana10.championshipleague.domain.Team;
import com.github.joaogsantana10.championshipleague.domain.TeamRepository;
import org.springframework.stereotype.Service;

@Service
public class TeamService {
    private final TeamRepository teamRepository;

    public TeamService(TeamRepository teamRepository) {
        this.teamRepository = teamRepository;
    }

    public TeamResponse registerTeam(TeamRequest teamRequest) {
        Team team = new Team(teamRequest.name());
        Team savedTeam = teamRepository.save(team);
        return new TeamResponse(savedTeam.getId(), savedTeam.getName());
    }
}
