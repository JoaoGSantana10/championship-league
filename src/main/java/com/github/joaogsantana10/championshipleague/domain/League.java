package com.github.joaogsantana10.championshipleague.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Table(name = "leagues")
public class League {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    public League(String name){
        this.name = validatedName(name);
    }

    public void setName(String name){
        this.name = validatedName(name);
    }

    private String validatedName(String name){
        if(name == null || name.isBlank()){
            throw new IllegalArgumentException("Name cannot be null or blank");
        }
        return name;
    }

    @Override
    public boolean equals(Object o){
        if(this == o) return true;
        if(!(o instanceof League other)) return false;
        if(this.getId() == null || other.getId() == null) return false;
        return this.getId().equals(other.getId());
    }

    @Override
    public int hashCode(){
        return League.class.hashCode();
    }
}
