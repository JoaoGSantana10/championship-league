package com.github.joaogsantana10.championshipleague.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Table(name = "standings")
public class Standing {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column
    private int pointsDeduction;

    @Column
    private int points;
    @Column
    private int wins;
    @Column
    private int draws;
    @Column
    private int losses;
    @Column
    private int matches;
    @Column
    private int goalsFor;
    @Column
    private int goalsAgainst;


    @OneToOne
    @JoinColumn(name = "registration_id", nullable = false)
    private Registration registration;


    public Standing(Registration registration) {
        this.registration = validatedRegistration(registration);
    }

    private static Registration validatedRegistration(Registration registration) {
        if (registration == null){
            throw new IllegalArgumentException("Registration cannot be null.");
        }
        if (registration.getStatus() != RegistrationStatus.APPROVED){
            throw new IllegalArgumentException("Registration must be approved to create a standing.");
        }
        return registration;
    }

    public void updateStanding(int points, int wins, int draws, int losses,
                               int goalsFor, int goalsAgainst) {
        int validatedPoints = validatedNonNegative(points, "Points");
        int validatedWins = validatedNonNegative(wins, "Wins");
        int validatedDraws = validatedNonNegative(draws, "Draws");
        int validatedLosses = validatedNonNegative(losses, "Losses");
        int validatedGoalsFor = validatedNonNegative(goalsFor, "Goals for");
        int validatedGoalsAgainst = validatedNonNegative(goalsAgainst, "Goals against");

        this.points = validatedPoints;
        this.wins = validatedWins;
        this.draws = validatedDraws;
        this.losses = validatedLosses;
        this.goalsFor = validatedGoalsFor;
        this.goalsAgainst = validatedGoalsAgainst;
        this.matches = validatedWins + validatedDraws + validatedLosses;
    }

    private int validatedNonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative.");
        }
        return value;
    }

    public void applyPointsDeduction(int additionalPointsDeduction) {
        int validatedAdditionalPointsDeduction = validatedPositive(additionalPointsDeduction,
                "Additional points deduction");
        this.pointsDeduction += validatedAdditionalPointsDeduction;
    }

    public void correctPointsDeduction(int newPointsDeduction) {
        this.pointsDeduction = validatedNonNegative(newPointsDeduction, "New points deduction");
    }

    public void recalculate(List<Match> matches) {
        UUID registrationTeamId = registration.getTeam().getId();
        int totalPoints = 0;
        int totalWins = 0;
        int totalDraws = 0;
        int totalLosses = 0;
        int totalGoalsFor = 0;
        int totalGoalsAgainst = 0;

        for (Match match : matches) {
            int matchGoalsFor;
            int matchGoalsAgainst;

            if (registrationTeamId.equals(match.getHomeTeam().getId())) {
                matchGoalsFor = match.getHomeScore();
                matchGoalsAgainst = match.getAwayScore();
            } else {
                matchGoalsFor = match.getAwayScore();
                matchGoalsAgainst = match.getHomeScore();
            }

            totalGoalsFor += matchGoalsFor;
            totalGoalsAgainst += matchGoalsAgainst;

            if (matchGoalsFor > matchGoalsAgainst) {
                totalWins++;
                totalPoints += 3;
            } else if (matchGoalsFor == matchGoalsAgainst) {
                totalDraws++;
                totalPoints+= 1;
            } else {
                totalLosses++;
            }
        }
        updateStanding(totalPoints, totalWins, totalDraws, totalLosses, totalGoalsFor, totalGoalsAgainst);
    }

    public int pointsTotalAfterDeduction() {
        return points - pointsDeduction;
    }

    public int goalDifference() {
        return goalsFor - goalsAgainst;
    }

    private int validatedPositive(int value, String fieldName) {
        if (value <= 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than zero.");
        }
        return value;
    }

    @Override
    public boolean equals(Object o){
        if (this == o) return true;
        if (!(o instanceof Standing other)) return false;
        if (getId() == null || other.getId() == null) return false;
        return getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Standing.class.hashCode();
    }
}
