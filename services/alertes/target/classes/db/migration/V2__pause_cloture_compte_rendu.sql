-- Pause d'escalade après un appel, clôture et compte rendu (phase 2 sections 3 et 4).
ALTER TABLE alerte ADD COLUMN pause_jusqua timestamptz;
ALTER TABLE alerte ADD COLUMN cloturee_le timestamptz;

-- Un seul compte rendu par alerte ; « aucun changement » ou un résumé des modifications.
CREATE TABLE compte_rendu (
    id uuid PRIMARY KEY,
    alerte_id uuid NOT NULL UNIQUE REFERENCES alerte(id),
    medecin_id uuid NOT NULL,
    date timestamptz NOT NULL,
    aucun_changement boolean NOT NULL,
    resume text,
    CONSTRAINT ck_compte_rendu_contenu CHECK (aucun_changement OR (resume IS NOT NULL AND btrim(resume) <> ''))
);
