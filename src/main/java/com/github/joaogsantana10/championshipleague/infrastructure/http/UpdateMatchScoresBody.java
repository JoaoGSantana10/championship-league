package com.github.joaogsantana10.championshipleague.infrastructure.http;

public record UpdateMatchScoresBody(
        Integer homeScore,
        Integer awayScore
) {
}
