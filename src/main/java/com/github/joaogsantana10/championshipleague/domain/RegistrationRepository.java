package com.github.joaogsantana10.championshipleague.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RegistrationRepository extends JpaRepository<Registration, UUID> {
    boolean existsByEditionIdAndTeamId(UUID editionId, UUID teamId);
    long countByEditionIdAndStatus(UUID editionId, RegistrationStatus status);
}
