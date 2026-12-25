package com.github.joaogsantana10.championshipleague.domain;

import com.github.joaogsantana10.championshipleague.domain.exception.InvalidDataException;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Table(name = "organizers")
public class Organizer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    private static final int MAX_NAME_LENGTH = 255;

    public Organizer(String name){
        this.name = validatedName(name);
    }

    public void setName(String name){
        this.name = validatedName(name);
    }

    private String validatedName(String name){
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("Name cannot be null or blank");
        }
        if (name.length() > MAX_NAME_LENGTH ) {
            throw new InvalidDataException("Name cannot exceed " + MAX_NAME_LENGTH + " characters");
        }
        return name;
    }

    @Override
    public boolean equals(Object o){
        if (this == o ) return true;
        if (!(o instanceof Organizer other)) return false;
        if (this.getId() == null || other.getId() == null) return false;
        return this.getId().equals(other.getId());
    }

    @Override
    public int hashCode(){
        return Organizer.class.hashCode();
    }
}
