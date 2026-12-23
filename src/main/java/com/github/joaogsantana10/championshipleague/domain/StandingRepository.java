package com.github.joaogsantana10.championshipleague.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StandingRepository extends JpaRepository<Standing, UUID> {
    Optional<Standing> findByRegistrationId(UUID registrationId);
    List<Standing> findByRegistrationEditionId(UUID editionId);
}
