package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.dto.input.HandlePointsDeductionRequest;
import com.github.joaogsantana10.championshipleague.application.dto.output.HandlePointsDeductionResponse;
import com.github.joaogsantana10.championshipleague.application.service.StandingService;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/editions/{editionId}/teams/{teamId}/points-deduction")
public class StandingController {

    private final StandingService standingService;

    public StandingController(StandingService standingService) {
        this.standingService = standingService;
    }

    @PostMapping
    public HandlePointsDeductionResponse applyPointsDeduction(@PathVariable UUID editionId,
                                                              @PathVariable UUID teamId,
                                                              @RequestHeader ("X-Organizer-Id") UUID organizerId,
                                                              @RequestBody UpdatePointsDeductionBody body) {
        var request = new HandlePointsDeductionRequest(
                editionId,
                teamId,
                organizerId,
                body.pointsDeduction()
        );
        return standingService.applyPointsDeduction(request);
    }

    @PatchMapping
    public HandlePointsDeductionResponse correctPointsDeduction(@PathVariable UUID editionId,
                                                              @PathVariable UUID teamId,
                                                              @RequestHeader ("X-Organizer-Id") UUID organizerId,
                                                              @RequestBody UpdatePointsDeductionBody body) {
        var request = new HandlePointsDeductionRequest(
                editionId,
                teamId,
                organizerId,
                body.pointsDeduction()
        );
        return standingService.correctPointsDeduction(request);
    }

}
