package com.github.joaogsantana10.championshipleague.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface MatchRepository extends JpaRepository<Match, UUID> {
    boolean existsByEditionId(UUID editionId);
    @Query("SELECT m FROM Match m WHERE m.edition.id = :editionId AND " +
            "(m.homeTeam.id = :teamId OR m.awayTeam.id = :teamId) AND m.homeScore IS NOT NULL AND m.awayScore IS NOT NULL")
    List<Match> findMatchesByEditionAndTeamAndScoreDefined(@Param("editionId") UUID editionId,
                                                               @Param("teamId") UUID teamId);
    List<Match> findByEditionIdOrderByMatchDayAscHomeTeamName(UUID editionId);
}
