package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.dto.input.CalendarGenerationRequest;
import com.github.joaogsantana10.championshipleague.application.service.CalendarService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/editions/{editionId}/calendar")
public class CalendarController {

    private final CalendarService calendarService;

    public CalendarController(CalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void createCalendar(@PathVariable UUID editionId,
                               @RequestHeader ("X-Organizer-Id") UUID organizerId,
                               @RequestBody CreateCalendarBody createCalendarBody) {
        var request = new CalendarGenerationRequest(
                organizerId,
                editionId,
                createCalendarBody.firstMatchDate(),
                createCalendarBody.matchIntervalDays()
        );
        calendarService.generateCalendar(request);
    }
}
