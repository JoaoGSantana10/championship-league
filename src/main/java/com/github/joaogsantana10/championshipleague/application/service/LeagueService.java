package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.LeagueRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.LeagueResponse;
import com.github.joaogsantana10.championshipleague.domain.League;
import com.github.joaogsantana10.championshipleague.domain.LeagueRepository;
import org.springframework.stereotype.Service;

@Service
public class LeagueService {
    private final LeagueRepository leagueRepository;

    public LeagueService(LeagueRepository leagueRepository) {
        this.leagueRepository = leagueRepository;
    }

    public LeagueResponse registerLeague(LeagueRequest leagueRequest) {
        League league = new League(leagueRequest.name());
        League savedLeague = leagueRepository.save(league);
        return new LeagueResponse(savedLeague.getId(), savedLeague.getName());
    }
}
