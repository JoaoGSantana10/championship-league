package com.github.joaogsantana10.championshipleague.application.service;

import com.github.joaogsantana10.championshipleague.application.dto.input.CalendarGenerationRequest;
import com.github.joaogsantana10.championshipleague.application.exception.BadRequestException;
import com.github.joaogsantana10.championshipleague.application.exception.ConflictException;
import com.github.joaogsantana10.championshipleague.application.exception.NotAllowedException;
import com.github.joaogsantana10.championshipleague.application.exception.ResourceNotFoundException;
import com.github.joaogsantana10.championshipleague.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class CalendarService {
    private final EditionRepository editionRepository;
    private final RegistrationRepository registrationRepository;
    private final MatchRepository matchRepository;

    public CalendarService(EditionRepository editionRepository, RegistrationRepository registrationRepository, MatchRepository matchRepository) {
        this.editionRepository = editionRepository;
        this.registrationRepository = registrationRepository;
        this.matchRepository = matchRepository;
    }

    @Transactional
    public void generateCalendar(CalendarGenerationRequest calendarGenerationRequest) {
        if (calendarGenerationRequest.firstMatchDate() == null || calendarGenerationRequest.matchIntervalDays() < 1) {
            throw new BadRequestException("Invalid first match date or match interval days.");
        }

        Edition edition = editionRepository.findById(calendarGenerationRequest.editionId())
                .orElseThrow(() -> new ResourceNotFoundException("Edition not found"));

        if (!edition.getOrganizer().getId().equals(calendarGenerationRequest.organizerId())) {
            throw new NotAllowedException("Organizer not authorized for this edition.");
        }
        if (!edition.isRegistrationClosed(calendarGenerationRequest.firstMatchDate())) {
            throw new BadRequestException("Registration is not closed for the specified date.");
        }
        if (!edition.isRegistrationClosed(LocalDateTime.now())) {
            throw new ConflictException("Cannot generate calendar while registration is still open.");
        }
        boolean hasMatches = matchRepository.existsByEditionId(edition.getId());
        if (hasMatches) {
            throw new ConflictException("Calendar has already been generated for this edition.");
        }
        long approvedTeams = registrationRepository.countByEditionIdAndStatus(edition.getId(),
                RegistrationStatus.APPROVED);
        if (approvedTeams < 2) {
            throw new ConflictException("At least two approved teams are required to generate the calendar.");
        }

        List<Registration> registrations = registrationRepository.findByEditionIdAndStatus(
                edition.getId(), RegistrationStatus.APPROVED);

        List<Team> teams = new ArrayList<>();
        for (Registration registration : registrations){
            teams.add(registration.getTeam());
        }

        if (teams.size() % 2 != 0){
            teams.add(null);
        }

        int n = teams.size();

        List<Match> matches = new ArrayList<>();

        for (int matchDay = 1; matchDay < n; matchDay++) {

             LocalDateTime matchDate = calendarGenerationRequest.firstMatchDate()
                     .plusDays((long) (matchDay - 1) * calendarGenerationRequest.matchIntervalDays());

            for (int i = 0; i < n / 2; i++){
                Team homeTeam = teams.get(i);
                Team awayTeam = teams.get(n - 1 - i);

                if (homeTeam == null || awayTeam == null) {
                    continue;
                }

                if (i == 0 && matchDay % 2 == 0){
                    Team tempTeam = homeTeam;
                    homeTeam = awayTeam;
                    awayTeam = tempTeam;
                }
                Match match = new Match(edition, homeTeam, awayTeam, matchDay, matchDate);
                matches.add(match);
            }

            Team lastTeam = teams.remove(n - 1);
            teams.add(1, lastTeam);
        }
        matchRepository.saveAll(matches);
    }
}
