package com.github.joaogsantana10.championshipleague.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Table(name = "matches")
public class Match {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private int matchDay;

    @Column(nullable = false)
    private LocalDateTime matchDate;

    @Column
    private Integer homeScore;

    @Column
    private Integer awayScore;

    @ManyToOne
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    @ManyToOne
    @JoinColumn(name = "home_team_id", nullable = false)
    private Team homeTeam;

    @ManyToOne
    @JoinColumn(name = "away_team_id", nullable = false)
    private Team awayTeam;



    public Match(Edition edition, Team homeTeam, Team awayTeam, int matchDay, LocalDateTime matchDate) {
        Team validatedHomeTeam = validatedTeam(homeTeam, "Home team");
        Team validatedAwayTeam = validatedTeam(awayTeam, "Away team");
        validateDifferentTeams(validatedHomeTeam, validatedAwayTeam);

        this.homeTeam = validatedHomeTeam;
        this.awayTeam = validatedAwayTeam;
        this.edition = validatedEdition(edition);
        this.matchDay = validatedMatchDay(matchDay);
        this.matchDate = validatedMatchDate(matchDate);
    }

    private static void validateDifferentTeams(Team homeTeam, Team awayTeam) {
        if (homeTeam.equals(awayTeam)) {
            throw new IllegalArgumentException("Home team and away team cannot be the same");
        }
    }

    public void defineScore(Integer homeScore, Integer awayScore) {
        validateBothOrNoneScores(homeScore, awayScore);
        validateNonNegativeScores(homeScore, "Home score");
        validateNonNegativeScores(awayScore, "Away score");

        this.homeScore = homeScore;
        this.awayScore = awayScore;
    }

    private static void validateBothOrNoneScores(Integer firstScore, Integer secondScore) {
        if ((firstScore == null) != (secondScore == null)) {
            throw new IllegalArgumentException("Both scores must be either null or non-null");
        }
    }

    private static void validateNonNegativeScores(Integer value, String fieldName) {
        if (value != null && value < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative");
        }
    }

    private static Edition validatedEdition(Edition edition) {
        if (edition == null) {
            throw new IllegalArgumentException("Edition cannot be null");
        }
        return edition;
    }

    private static int validatedMatchDay(int matchDay) {
        if (matchDay < 1) {
            throw new IllegalArgumentException("Match day cannot be less than 1");
        }
        return matchDay;
    }

    private static LocalDateTime validatedMatchDate(LocalDateTime matchDate) {
        if (matchDate == null) {
            throw new IllegalArgumentException("Match date cannot be null");
        }
        return matchDate;
    }

    private static Team validatedTeam(Team team, String fieldName) {
        if (team == null) {
            throw new IllegalArgumentException(fieldName + " cannot be null");
        }
        return team;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Match other)) return false;
        if (getId() == null || other.getId() == null) return false;
        return getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Match.class.hashCode();
    }



}
