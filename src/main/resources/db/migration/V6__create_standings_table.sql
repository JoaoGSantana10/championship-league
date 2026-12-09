CREATE TABLE standings (
    id BINARY(16) NOT NULL,
    registration_id BINARY(16) NOT NULL,
    points_deduction INT NOT NULL,
    points INT NOT NULL,
    wins INT NOT NULL,
    draws INT NOT NULL,
    losses INT NOT NULL,
    matches INT NOT NULL,
    goals_for INT NOT NULL,
    goals_against INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_standings_registration
        FOREIGN KEY (registration_id) REFERENCES registrations(id),
    CONSTRAINT uq_standings_registration
        UNIQUE (registration_id)
);