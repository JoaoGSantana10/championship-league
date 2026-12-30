package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.CorrectMatchResultRequest;
import com.github.joaogsantana10.championshipleague.application.dto.input.MatchResultRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.CorrectMatchResultResponse;
import com.github.joaogsantana10.championshipleague.application.dto.output.MatchResponse;
import com.github.joaogsantana10.championshipleague.application.dto.output.MatchResultResponse;
import com.github.joaogsantana10.championshipleague.application.exception.BadRequestException;
import com.github.joaogsantana10.championshipleague.application.exception.ConflictException;
import com.github.joaogsantana10.championshipleague.application.exception.NotAllowedException;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.EditionRepository;
import com.github.joaogsantana10.championshipleague.domain.Match;
import com.github.joaogsantana10.championshipleague.domain.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MatchService {
    private final MatchRepository matchRepository;
    private final StandingService standingService;
    private final EditionRepository editionRepository;

    public MatchService(MatchRepository matchRepository, StandingService standingService,
                        EditionRepository editionRepository) {
        this.matchRepository = matchRepository;
        this.standingService = standingService;
        this.editionRepository = editionRepository;
    }

    @Transactional
    public MatchResultResponse registerMatchResult(MatchResultRequest matchResultRequest){
        if (matchResultRequest.homeScore() == null || matchResultRequest.awayScore() == null) {
            throw new BadRequestException("Both home and away scores must be provided");
        }
        if (matchResultRequest.homeScore() < 0 || matchResultRequest.awayScore() < 0) {
            throw new BadRequestException("Scores cannot be negative");
        }
        if (matchResultRequest.matchId() == null || matchResultRequest.organizerId() == null) {
            throw new BadRequestException("Match ID and Organizer ID must be provided");
        }

        Match match = matchRepository.findById(matchResultRequest.matchId())
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));

        if (!match.getEdition().getOrganizer().getId().equals(matchResultRequest.organizerId())){
            throw new NotAllowedException("Organizer not authorized for this match");
        }

        if (!match.hasNoScore()) {
            throw new ConflictException("Match result has already been registered");
        }

        match.defineMatchScore(matchResultRequest.homeScore(), matchResultRequest.awayScore());
        matchRepository.save(match);
        standingService.recalculateStanding(match.getEdition().getId(), match.getHomeTeam().getId());
        standingService.recalculateStanding(match.getEdition().getId(), match.getAwayTeam().getId());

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

    @Transactional
    public CorrectMatchResultResponse correctMatchResult(CorrectMatchResultRequest correctMatchResultRequest) {
        if (correctMatchResultRequest.homeScore() == null || correctMatchResultRequest.awayScore() == null) {
            throw new BadRequestException("Both home and away scores must be provided");
        }
        if (correctMatchResultRequest.homeScore() < 0 || correctMatchResultRequest.awayScore() < 0) {
            throw new BadRequestException("Scores cannot be negative");
        }
        if (correctMatchResultRequest.matchId() == null || correctMatchResultRequest.organizerId() == null) {
            throw new BadRequestException("Match ID and Organizer ID must be provided");
        }

        Match match = matchRepository.findById(correctMatchResultRequest.matchId())
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));

        if (!match.getEdition().getOrganizer().getId().equals(correctMatchResultRequest.organizerId())) {
            throw new NotAllowedException("Organizer not authorized for this match");
        }

        if (!match.isScoreDefined()){
            throw new ConflictException("Match result has not been registered yet");
        }

        match.defineMatchScore(correctMatchResultRequest.homeScore(), correctMatchResultRequest.awayScore());
        matchRepository.save(match);
        standingService.recalculateStanding(match.getEdition().getId(), match.getHomeTeam().getId());
        standingService.recalculateStanding(match.getEdition().getId(), match.getAwayTeam().getId());

        return new CorrectMatchResultResponse(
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

    @Transactional(readOnly = true)
    public List<MatchResponse> findMatchesByEditionId(UUID editionId) {
        if (editionId == null) {
            throw new BadRequestException("Edition ID must be provided");
        }
        if (!editionRepository.existsById(editionId)) {
            throw new ResourceNotFoundException("Edition not found");
        }
        return matchRepository.findByEditionIdOrderByMatchDayAscHomeTeamName(editionId)
                .stream()
                .map(match -> new MatchResponse(
                        match.getId(),
                        match.getMatchDay(),
                        match.getMatchDate(),
                        match.getHomeTeam().getId(),
                        match.getHomeTeam().getName(),
                        match.getAwayTeam().getId(),
                        match.getAwayTeam().getName(),
                        match.getHomeScore(),
                        match.getAwayScore()
                ))
                .toList();
    }
}
