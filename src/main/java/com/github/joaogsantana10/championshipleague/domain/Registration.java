package com.github.joaogsantana10.championshipleague.domain;

import com.github.joaogsantana10.championshipleague.domain.exception.InvalidDataException;
import com.github.joaogsantana10.championshipleague.domain.exception.InvalidStateException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Table(name = "registrations")
public class Registration {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RegistrationStatus status;

    @ManyToOne
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    @ManyToOne
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    public Registration(Edition edition, Team team) {
        this.edition = validatedEdition(edition);
        this.team = validatedTeam(team);
        this.status = RegistrationStatus.PENDING;
    }

    private static Edition validatedEdition(Edition edition) {
        if (edition == null){
            throw new IllegalArgumentException("Edition cannot be null");
        }
        return edition;
    }

    private static Team validatedTeam(Team team) {
        if (team == null){
            throw new IllegalArgumentException("Team cannot be null");
        }
        return team;
    }

    public void approve() {
        ensurePending();
        this.status = RegistrationStatus.APPROVED;
    }

    public void reject() {
        ensurePending();
        this.status = RegistrationStatus.REJECTED;
    }

    private void ensurePending() {
        if (this.status != RegistrationStatus.PENDING) {
            throw new InvalidStateException("Only pending registrations can be approved or rejected.");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Registration other)) return false;
        if (getId() == null || other.getId() == null) return false;
        return getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Registration.class.hashCode();
    }
}
