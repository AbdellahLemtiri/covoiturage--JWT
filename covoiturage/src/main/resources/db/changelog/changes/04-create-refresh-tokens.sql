CREATE TABLE refresh_tokens
(
    id             BIGSERIAL PRIMARY KEY,
    token          VARCHAR(255)             NOT NULL UNIQUE,
    expiry_date    TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked        BOOLEAN                  NOT NULL DEFAULT FALSE,
    utilisateur_id BIGINT                   NOT NULL REFERENCES utilisateurs (id) ON DELETE CASCADE
);
