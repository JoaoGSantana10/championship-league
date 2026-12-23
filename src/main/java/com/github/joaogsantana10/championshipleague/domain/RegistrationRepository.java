package com.github.joaogsantana10.championshipleague.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RegistrationRepository extends JpaRepository<Registration, UUID> {
    boolean existsByEditionIdAndTeamId(UUID editionId, UUID teamId);
    long countByEditionIdAndStatus(UUID editionId, RegistrationStatus status);
    List<Registration> findByEditionIdAndStatus(UUID editionId, RegistrationStatus status);
    Optional<Registration> findByEditionIdAndTeamId(UUID editionId, UUID teamId);
    List<Registration> findByEditionIdOrderByStatusAscTeamNameAsc(UUID editionId);
}
