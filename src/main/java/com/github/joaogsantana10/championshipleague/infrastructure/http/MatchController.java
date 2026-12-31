package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.dto.input.CorrectMatchResultRequest;
import com.github.joaogsantana10.championshipleague.application.dto.input.MatchResultRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.CorrectMatchResultResponse;
import com.github.joaogsantana10.championshipleague.application.dto.output.MatchResponse;
import com.github.joaogsantana10.championshipleague.application.dto.output.MatchResultResponse;
import com.github.joaogsantana10.championshipleague.application.service.MatchService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    @PatchMapping("/matches/{matchId}")
    public MatchResultResponse registerMatchResult(@PathVariable UUID matchId,
                                                   @RequestHeader ("X-Organizer-Id") UUID organizerId,
                                                   @RequestBody UpdateMatchScoresBody body) {
        var request = new MatchResultRequest(
                organizerId,
                matchId,
                body.homeScore(),
                body.awayScore()
        );
        return matchService.registerMatchResult(request);
    }

    @PatchMapping("/matches/{matchId}/score-correction")
    public CorrectMatchResultResponse correctMatchResult(@PathVariable UUID matchId,
                                                         @RequestHeader ("X-Organizer-Id") UUID organizerId,
                                                         @RequestBody UpdateMatchScoresBody body) {
        var request = new CorrectMatchResultRequest(
                matchId,
                organizerId,
                body.homeScore(),
                body.awayScore()
        );
        return matchService.correctMatchResult(request);
    }

    @GetMapping("/editions/{editionId}/matches")
    public List<MatchResponse> getMatchesByEdition(@PathVariable UUID editionId) {
        return matchService.findMatchesByEditionId(editionId);
    }

}
