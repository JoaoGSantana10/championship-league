package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.MatchResultRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.MatchResultResponse;
import com.github.joaogsantana10.championshipleague.application.exception.BadRequestException;
import com.github.joaogsantana10.championshipleague.application.exception.ConflictException;
import com.github.joaogsantana10.championshipleague.application.exception.NotAllowedException;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.Match;
import com.github.joaogsantana10.championshipleague.domain.MatchRepository;
import org.springframework.stereotype.Service;

@Service
public class MatchService {
    private final MatchRepository matchRepository;

    public MatchService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    public MatchResultResponse registerMatchResult(MatchResultRequest request){
        if (request.homeScore() == null || request.awayScore() == null) {
            throw new BadRequestException("Both home and away scores must be provided");
        }
        if (request.homeScore() < 0 || request.awayScore() < 0) {
            throw new BadRequestException("Scores cannot be negative");
        }
        if (request.matchId() == null || request.organizerId() == null) {
            throw new BadRequestException("Match ID and Organizer ID must be provided");
        }

        Match match = matchRepository.findById(request.matchId())
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));

        if (!match.getEdition().getOrganizer().getId().equals(request.organizerId())){
            throw new NotAllowedException("Organizer not authorized for this match");
        }

        if (!match.hasNoScore()) {
            throw new ConflictException("Match result has already been registered");
        }

        match.defineMatchScore(request.homeScore(), request.awayScore());
        matchRepository.save(match);

        return new MatchResultResponse(
                match.getId(),
                match.getEdition().getId(),
                match.getHomeTeam().getId(),
                match.getAwayTeam().getId(),
                match.getHomeScore(),
                match.getAwayScore(),
                match.getMatchDay(),
                match.getMatchDate()
        );
    }
}
