package com.github.joaogsantana10.championshipleague.application.dto.output;

public record StandingResponse(
    String nameTeam,
    int wins,
    int draws,
    int losses,
    int goalsFor,
    int goalsAgainst,
    int pointsDeduction,
    int totalPoints,
    int goalDifference,
    int position
) {
}
