-- Tables du service Patients (phase 2 section 4).
-- Une seule base (patients_db) ; les autres services recopient les identifiants sans clé étrangère.

CREATE TABLE medecin (
    id                UUID PRIMARY KEY,
    nom               VARCHAR(100) NOT NULL,
    prenom            VARCHAR(100) NOT NULL,
    login             VARCHAR(100) NOT NULL UNIQUE,
    mot_de_passe_hash VARCHAR(100) NOT NULL,           -- BCrypt (phase 2 section 10)
    telephone         VARCHAR(30)  NOT NULL,           -- PAT-10
    role              VARCHAR(20)  NOT NULL CHECK (role IN ('REFERENT', 'GARDE'))  -- PAT-11
);

CREATE TABLE patient (
    id             UUID PRIMARY KEY,
    nom            VARCHAR(100) NOT NULL,
    prenom         VARCHAR(100) NOT NULL,
    date_naissance DATE         NOT NULL,
    telephone      VARCHAR(30)  NOT NULL,
    adresse        VARCHAR(255) NOT NULL,               -- PAT-12 (ambulance)
    capteur_id     VARCHAR(64)  NOT NULL UNIQUE,        -- PAT-01
    medecin_id     UUID         NOT NULL REFERENCES medecin (id),
    actif          BOOLEAN      NOT NULL DEFAULT TRUE,  -- PAT-06 : désactivé, jamais supprimé
    cree_le        TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_patient_medecin ON patient (medecin_id, nom, prenom);

CREATE TABLE traitement (
    id         UUID PRIMARY KEY,
    patient_id UUID         NOT NULL REFERENCES patient (id),
    medicament VARCHAR(100) NOT NULL,
    dose       VARCHAR(100) NOT NULL,
    frequence  VARCHAR(100) NOT NULL,
    debut      DATE         NOT NULL,
    fin        DATE
);

CREATE INDEX idx_traitement_patient ON traitement (patient_id);

CREATE TABLE informations_medicales (
    patient_id    UUID PRIMARY KEY REFERENCES patient (id),
    antecedents   TEXT NOT NULL DEFAULT '',
    allergies     TEXT NOT NULL DEFAULT '',
    mis_a_jour_le TIMESTAMP WITH TIME ZONE NOT NULL
);
