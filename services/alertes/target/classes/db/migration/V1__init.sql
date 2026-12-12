CREATE TABLE evaluation (
    id uuid PRIMARY KEY,
    patient_id uuid NOT NULL,
    medecin_id uuid NOT NULL,
    horodatage timestamptz NOT NULL,
    details jsonb NOT NULL,
    score_total int NOT NULL,
    niveau varchar(20) NOT NULL,
    aggravation boolean NOT NULL,
    explication text NOT NULL
);
CREATE TABLE alerte (
    id uuid PRIMARY KEY,
    patient_id uuid NOT NULL,
    medecin_id uuid NOT NULL,
    evaluation_id uuid NOT NULL REFERENCES evaluation(id),
    niveau varchar(20) NOT NULL,
    statut varchar(20) NOT NULL,
    cree_le timestamptz NOT NULL,
    decision varchar(30),
    decision_le timestamptz,
    commentaire text,
    palier int NOT NULL DEFAULT 0,
    palier_le timestamptz,
    transmise_garde_le timestamptz
);
CREATE TABLE recommandation (
    id uuid PRIMARY KEY,
    patient_id uuid NOT NULL,
    medecin_id uuid NOT NULL,
    evaluation_id uuid NOT NULL REFERENCES evaluation(id),
    delai_max_heures int NOT NULL,
    forme varchar(20) NOT NULL,
    motif text NOT NULL,
    creneau_propose_debut timestamptz,
    statut varchar(20) NOT NULL,
    decidee_le timestamptz,
    rendez_vous_id uuid
);
CREATE TABLE notification (
    id uuid PRIMARY KEY,
    alerte_id uuid NOT NULL REFERENCES alerte(id),
    destinataire_type varchar(10) NOT NULL,
    telephone varchar(30) NOT NULL,
    type varchar(30) NOT NULL,
    contenu text NOT NULL,
    statut varchar(10) NOT NULL,
    envoye_le timestamptz NOT NULL
);
CREATE TABLE action_automatique (
    id uuid PRIMARY KEY,
    alerte_id uuid NOT NULL REFERENCES alerte(id),
    action varchar(100) NOT NULL,
    reussie boolean NOT NULL,
    detail text,
    date timestamptz NOT NULL
);
