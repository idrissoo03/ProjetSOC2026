CREATE TABLE rendez_vous (
    id uuid PRIMARY KEY,
    medecin_id uuid NOT NULL,
    patient_id uuid NOT NULL,
    debut timestamptz NOT NULL,
    fin timestamptz NOT NULL,
    forme varchar(20) NOT NULL,
    motif text NOT NULL,
    urgence boolean NOT NULL,
    statut varchar(10) NOT NULL,
    cree_le timestamptz NOT NULL
);
CREATE UNIQUE INDEX ux_rdv_creneau ON rendez_vous (medecin_id, debut) WHERE statut = 'PLANIFIE';
