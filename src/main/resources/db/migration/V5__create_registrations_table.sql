CREATE TABLE registrations (
    id BINARY(16) NOT NULL,
    edition_id BINARY(16) NOT NULL,
    team_id BINARY(16) NOT NULL,
    status VARCHAR(20) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_registrations_edition
        FOREIGN KEY (edition_id) REFERENCES editions(id),
    CONSTRAINT fk_registrations_team
        FOREIGN KEY (team_id) REFERENCES teams(id),
    CONSTRAINT uq_registrations_edition_team
        UNIQUE (edition_id, team_id)
);