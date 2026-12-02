CREATE TABLE utilisateurs
(
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(150) NOT NULL UNIQUE,
    mot_de_passe  VARCHAR(255) NOT NULL,
    role          VARCHAR(30)  NOT NULL,
    conducteur_id BIGINT UNIQUE REFERENCES conducteurs (id),
    passager_id   BIGINT UNIQUE REFERENCES passagers (id)
);
