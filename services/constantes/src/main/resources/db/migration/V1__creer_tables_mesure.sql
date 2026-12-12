-- Tables du service Constantes (phase 2 section 4).
-- Aucun patient ici : seul le capteur est connu (l'orchestrateur fait le lien).

CREATE TABLE mesure (
    id                     UUID PRIMARY KEY,
    capteur_id             VARCHAR(64)      NOT NULL,
    horodatage_emission    TIMESTAMP WITH TIME ZONE NOT NULL,
    horodatage_reception   TIMESTAMP WITH TIME ZONE NOT NULL,
    frequence_cardiaque    INTEGER          NOT NULL,
    saturation             INTEGER          NOT NULL,
    temperature            DOUBLE PRECISION NOT NULL,
    tension_systolique     INTEGER          NOT NULL,
    frequence_respiratoire INTEGER          NOT NULL
);

CREATE INDEX idx_mesure_capteur_emission ON mesure (capteur_id, horodatage_emission);

CREATE TABLE capteur_statut (
    capteur_id         VARCHAR(64) PRIMARY KEY,
    derniere_mesure_le TIMESTAMP WITH TIME ZONE NOT NULL
);
