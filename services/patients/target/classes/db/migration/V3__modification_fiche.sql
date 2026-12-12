-- PAT-14 : chaque modification de la fiche médicale, avec son auteur, sa date et son résumé ou
-- « aucun changement ». Ajout seulement : jamais de mise à jour ni de suppression (phase 2 section 4).
CREATE TABLE modification_fiche (
    id               UUID PRIMARY KEY,
    patient_id       UUID    NOT NULL REFERENCES patient (id),
    medecin_id       UUID    NOT NULL REFERENCES medecin (id),
    date             TIMESTAMP WITH TIME ZONE NOT NULL,
    resume           TEXT,
    aucun_changement BOOLEAN NOT NULL,
    alerte_id        UUID,                                   -- valeur recopiée d'Alertes (ORC-16)
    CHECK (aucun_changement OR resume IS NOT NULL)
);

CREATE INDEX modification_fiche_patient ON modification_fiche (patient_id, date DESC);
