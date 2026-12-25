package com.github.joaogsantana10.championshipleague.domain;

import com.github.joaogsantana10.championshipleague.domain.exception.InvalidDataException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Table(name = "editions")
public class Edition {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private LocalDateTime startOfRegistration;

    @Column(nullable = false)
    private LocalDateTime endOfRegistration;

    @Column(nullable = false)
    private int seatLimit;

    @ManyToOne
    @JoinColumn(name = "organizer_id", nullable = false)
    private Organizer organizer;

    @ManyToOne
    @JoinColumn(name = "league_id", nullable = false)
    private League league;

    public Edition(LocalDateTime startOfRegistration, LocalDateTime endOfRegistration,
                   int seatLimit, Organizer organizer, League league) {
        validateDates(startOfRegistration, endOfRegistration);
        this.organizer = validatedOrganizer(organizer);
        this.league = validatedLeague(league);
        this.startOfRegistration = startOfRegistration;
        this.endOfRegistration = endOfRegistration;
        this.seatLimit = validatedSeatLimit(seatLimit);
    }

    private static void validateDates(LocalDateTime startOfRegistration, LocalDateTime endOfRegistration) {
        if (startOfRegistration == null || endOfRegistration == null) {
            throw new InvalidDataException("Start and end of registration dates cannot be null.");
        }
        if (!startOfRegistration.isBefore(endOfRegistration)){
            throw new InvalidDataException("Start of registration must be before end of registration.");
        }
    }

    public boolean isRegistrationOpen(LocalDateTime moment) {
        return !moment.isBefore(startOfRegistration) && !moment.isAfter(endOfRegistration);
    }



    public boolean isRegistrationClosed(LocalDateTime moment) {
        return moment.isAfter(endOfRegistration);
    }

    private static Organizer validatedOrganizer(Organizer organizer) {
        if (organizer == null) {
            throw new IllegalArgumentException("Organizer cannot be null.");
        }
        return organizer;
    }

    private static League validatedLeague(League league) {
        if (league == null) {
            throw new IllegalArgumentException("League cannot be null.");
        }
        return league;
    }

    private static int validatedSeatLimit(int seatLimit){
        if (seatLimit <= 0) {
            throw new InvalidDataException("Seat limit must be greater than zero.");
        }
        return seatLimit;
    }

    public void rescheduleRegistrationPeriod(LocalDateTime newStartOfRegistration,
                                                     LocalDateTime newEndOfRegistration) {
        validateDates(newStartOfRegistration, newEndOfRegistration);
        this.startOfRegistration = newStartOfRegistration;
        this.endOfRegistration = newEndOfRegistration;
    }

    public void setSeatLimit(int newSeatLimit) {
        this.seatLimit = validatedSeatLimit(newSeatLimit);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Edition other)) return false;
        if (this.getId() == null || other.getId() == null) return false;
        return this.getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Edition.class.hashCode();
    }

}