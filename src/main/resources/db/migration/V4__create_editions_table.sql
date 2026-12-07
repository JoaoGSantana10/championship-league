CREATE TABLE editions (
    id BINARY(16) NOT NULL,
    organizer_id BINARY(16) NOT NULL,
    league_id BINARY(16) NOT NULL,
    start_of_registration DATETIME(6) NOT NULL,
    end_of_registration DATETIME(6) NOT NULL,
    seat_limit INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_editions_organizer
        FOREIGN KEY (organizer_id) REFERENCES organizers(id),
    CONSTRAINT fk_editions_league
        FOREIGN KEY (league_id) REFERENCES leagues(id)
);