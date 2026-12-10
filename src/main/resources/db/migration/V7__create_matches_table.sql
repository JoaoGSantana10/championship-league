CREATE TABLE matches (
    id BINARY(16) NOT NULL,
    edition_id BINARY(16) NOT NULL,
    home_team_id BINARY(16) NOT NULL,
    away_team_id BINARY(16) NOT NULL,
    match_day INT NOT NULL,
    match_date DATETIME(6) NOT NULL,
    home_score INTEGER,
    away_score INTEGER,
    PRIMARY KEY (id),
    CONSTRAINT fk_matches_edition
        FOREIGN KEY (edition_id) REFERENCES editions (id),
    CONSTRAINT fk_matches_home_team
        FOREIGN KEY (home_team_id) REFERENCES teams (id),
    CONSTRAINT fk_matches_away_team
        FOREIGN KEY (away_team_id) REFERENCES teams (id)
);