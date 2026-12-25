package com.github.joaogsantana10.championshipleague.domain;

import com.github.joaogsantana10.championshipleague.domain.exception.InvalidDataException;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "teams")
public class Team {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    private final static int MAX_NAME_LENGTH = 255;

    public Team(String name){
        this.name = validatedName(name);
    }

    public void setName(String name) {
        this.name = validatedName(name);
    }

    private String validatedName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("Team name cannot be null or blank");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new InvalidDataException("Team name cannot exceed " + MAX_NAME_LENGTH + " characters");
        }
        return name;
    }

    @Override
    public boolean equals(Object o){
        if(this == o) return true;
        if(!(o instanceof Team other)) return false;
        if(this.getId() == null || other.getId() == null) return false;
        return this.getId().equals(other.getId());
    }

    @Override
    public int hashCode(){
        return Team.class.hashCode();
    }
}
