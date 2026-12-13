package com.github.joaogsantana10.championshipleague.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MatchRepository extends JpaRepository<Match, UUID> {
    boolean existsByEditionId(UUID editionId);
}
