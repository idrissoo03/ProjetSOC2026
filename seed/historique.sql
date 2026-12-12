-- Historique fictif de démonstration : 24 h de mesures, une semaine d'alertes traitées, des rendez-vous.
-- Lancé par :  docker compose -f deploy/docker-compose.yml --profile seed run --rm historique
-- Les identifiants sont fixes : un second lancement n'ajoute rien. Rien n'est modifié ni supprimé.
-- Les patients viennent des migrations du service Patients (db/demo).

-- ============================ Mesures : 24 h, une toutes les 5 minutes ============================
\connect constantes_db

WITH base(s, fc, spo2, temp, tas, fr) AS (VALUES
    (1, 72, 97, 36.8, 132, 15), (2, 78, 98, 36.9, 124, 16), (3, 88, 94, 37.1, 112, 19), (4, 68, 98, 36.7, 118, 14),
    (5, 84, 95, 36.6, 108, 18), (6, 64, 98, 36.5, 122, 13), (7, 86, 94, 37.0, 126, 20), (8, 80, 96, 36.7, 142, 16),
    (9, 82, 96, 37.2, 118, 17), (10, 70, 97, 36.6, 128, 15)),
points AS (
    SELECT s, fc, spo2, temp, tas, fr, n,
           now() - interval '24 hours' + n * interval '5 minutes' AS quand,
           sin(n / 20.0 + s) AS lent, random() - 0.5 AS bruit
    FROM base CROSS JOIN generate_series(1, 284) AS n)
INSERT INTO mesure (id, capteur_id, horodatage_emission, horodatage_reception, frequence_cardiaque, saturation,
                    temperature, tension_systolique, frequence_respiratoire)
SELECT ('c1000000-0000-4000-8000-' || lpad((s * 1000 + n)::text, 12, '0'))::uuid,
       'CAPT-' || lpad(s::text, 3, '0'), quand, quand,
       round(fc + lent * 6 + bruit * 5)::int,
       least(99, round(spo2 + lent * 0.8 + bruit * 1.4))::int,
       round((temp + lent * 0.25 + bruit * 0.2)::numeric, 1),
       round(tas + lent * 7 + bruit * 6)::int,
       round(fr + lent * 1.5 + bruit * 2)::int
FROM points
ON CONFLICT DO NOTHING;

-- ============================ Alertes passées, toutes traitées ============================
\connect alertes_db

-- n, patient, il y a (heures), type, décision, délai de décision (min), transmise à la garde, compte rendu
CREATE TEMP TABLE passe(n int, p int, heures int, genre text, decision text, delai int, garde boolean, resume text);
INSERT INTO passe VALUES
 (1, 5, 166, 'cardiaque',   'RENDEZ_VOUS_PLANIFIE',  4, false, 'Bisoprolol réévalué, contrôle à une semaine.'),
 (2, 7, 150, 'respiratoire','RENDEZ_VOUS_PLANIFIE',  9, false, NULL),
 (3, 9, 131, 'infection',   'RENDEZ_VOUS_PLANIFIE', 22, false, 'Infection urinaire probable, antibiotique prescrit.'),
 (4, 3, 118, 'cardiaque',   'AMBULANCE_DEMANDEE',   14, true,  'Hospitalisation de 48 h pour décompensation.'),
 (5, 8,  99, 'cardiaque',   'FAUSSE_ALERTE',         3, false, NULL),
 (6, 7,  83, 'respiratoire','AMBULANCE_DEMANDEE',    7, true,  'Oxygène à domicile prescrit au retour.'),
 (7, 1,  70, 'infection',   'FAUSSE_ALERTE',         6, false, NULL),
 (8, 5,  55, 'cardiaque',   'RENDEZ_VOUS_PLANIFIE', 31, false, NULL),
 (9, 9,  40, 'infection',   'AMBULANCE_DEMANDEE',   12, true,  'Passage aux urgences, retour le soir même.'),
 (10, 3, 29, 'respiratoire','RENDEZ_VOUS_PLANIFIE',  5, false, 'Salbutamol : technique d''inhalation revue.'),
 (11, 4, 20, 'respiratoire','FAUSSE_ALERTE',         2, false, NULL),
 (12, 8,  9, 'cardiaque',   'RENDEZ_VOUS_PLANIFIE', 18, false, NULL);

CREATE TEMP TABLE modele(genre text, niveau text, score int, details jsonb, explication text);
INSERT INTO modele VALUES
 ('cardiaque', 'CRITIQUE', 8,
  '[{"constante":"frequenceCardiaque","valeur":118,"points":2},{"constante":"saturation","valeur":92,"points":2},{"constante":"temperature","valeur":36.8,"points":0},{"constante":"tensionSystolique","valeur":94,"points":2},{"constante":"frequenceRespiratoire","valeur":22,"points":2}]',
  'Score 8 (Critique) : fréquence cardiaque 118 bpm (2 points), saturation 92 % (2 points), tension systolique 94 mmHg (2 points), fréquence respiratoire 22 resp/min (2 points).'),
 ('respiratoire', 'URGENT', 5,
  '[{"constante":"frequenceCardiaque","valeur":104,"points":1},{"constante":"saturation","valeur":93,"points":2},{"constante":"temperature","valeur":37.4,"points":0},{"constante":"tensionSystolique","valeur":121,"points":0},{"constante":"frequenceRespiratoire","valeur":22,"points":2}]',
  'Score 5 (Urgent) : fréquence cardiaque 104 bpm (1 point), saturation 93 % (2 points), fréquence respiratoire 22 resp/min (2 points).'),
 ('infection', 'URGENT', 6,
  '[{"constante":"frequenceCardiaque","valeur":102,"points":1},{"constante":"saturation","valeur":95,"points":1},{"constante":"temperature","valeur":39.3,"points":2},{"constante":"tensionSystolique","valeur":113,"points":0},{"constante":"frequenceRespiratoire","valeur":21,"points":2}]',
  'Score 6 (Urgent) : fréquence cardiaque 102 bpm (1 point), saturation 95 % (1 point), température 39,3 °C (2 points), fréquence respiratoire 21 resp/min (2 points).');

CREATE TEMP VIEW h AS
SELECT passe.*, m.niveau, m.score, m.details, m.explication,
       ('c2000000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid AS evaluation_id,
       ('c3000000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid AS alerte_id,
       ('a0000000-0000-4000-8000-' || lpad(p::text, 12, '0'))::uuid AS patient_id,
       '11111111-1111-4111-8111-111111111111'::uuid AS referent,
       CASE WHEN garde THEN '22222222-2222-4222-8222-222222222222'::uuid
            ELSE '11111111-1111-4111-8111-111111111111'::uuid END AS auteur,
       now() - heures * interval '1 hour' AS creee,
       now() - heures * interval '1 hour' + delai * interval '1 minute' AS decidee
FROM passe JOIN modele m USING (genre);

INSERT INTO evaluation (id, patient_id, medecin_id, horodatage, details, score_total, niveau, aggravation, explication)
SELECT evaluation_id, patient_id, referent, creee, details, score, niveau, false, explication FROM h
ON CONFLICT DO NOTHING;

-- Avec compte rendu : clôturée. Sans : décidée, le compte rendu reste à écrire pour les deux plus récentes.
INSERT INTO alerte (id, patient_id, medecin_id, evaluation_id, niveau, statut, cree_le, decision, decision_le,
                    palier, palier_le, transmise_garde_le, cloturee_le)
SELECT alerte_id, patient_id, referent, evaluation_id, niveau,
       CASE WHEN n >= 11 THEN 'DECIDEE' ELSE 'CLOTUREE' END, creee, decision, decidee,
       CASE WHEN garde THEN 1 ELSE 0 END,
       CASE WHEN garde THEN creee + interval '5 minutes' END,
       CASE WHEN garde THEN creee + interval '5 minutes' END,
       CASE WHEN n < 11 THEN decidee + interval '25 minutes' END
FROM h
ON CONFLICT DO NOTHING;

INSERT INTO compte_rendu (id, alerte_id, medecin_id, date, aucun_changement, resume)
SELECT ('c4000000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid, alerte_id, auteur,
       decidee + interval '25 minutes', resume IS NULL, resume
FROM h WHERE n < 11
ON CONFLICT DO NOTHING;

INSERT INTO notification (id, alerte_id, destinataire_type, telephone, type, contenu, statut, envoye_le)
SELECT ('c5000000-0000-4000-8000-' || lpad((n * 10 + e.rang)::text, 12, '0'))::uuid, alerte_id, e.qui,
       CASE e.qui WHEN 'GARDE' THEN '+21620000102' ELSE '+21620000101' END, e.type, e.contenu, 'ENVOYE', e.quand
FROM h CROSS JOIN LATERAL (VALUES
    (1, 'MEDECIN', 'ALERTE_MEDECIN', 'Alerte critique : un de vos patients nécessite votre attention.', creee, niveau = 'CRITIQUE'),
    (2, 'GARDE', 'TRANSMISSION_GARDE', 'Alerte critique sans décision transmise au médecin de garde.', creee + interval '5 minutes', garde),
    (3, CASE WHEN garde THEN 'GARDE' ELSE 'MEDECIN' END, 'DECISION',
        'Suite choisie : ' || CASE decision WHEN 'AMBULANCE_DEMANDEE' THEN 'ambulance demandée.'
            WHEN 'RENDEZ_VOUS_PLANIFIE' THEN 'rendez-vous planifié.' ELSE 'fausse alerte.' END, decidee, true),
    (4, CASE WHEN garde THEN 'GARDE' ELSE 'MEDECIN' END, 'CLOTURE', 'Alerte clôturée.', decidee + interval '25 minutes', n < 11)
) AS e(rang, qui, type, contenu, quand, utile)
WHERE e.utile
ON CONFLICT DO NOTHING;

-- ============================ Rendez-vous : jours ouvrés autour d'aujourd'hui ============================
\connect rdv_db

-- rang : 1, 2, 3... pour les jours ouvrés à venir ; -1, -2... pour les jours passés.
CREATE TEMP TABLE ouvres AS
SELECT d::date AS jour,
       CASE WHEN d > CURRENT_DATE THEN row_number() OVER (PARTITION BY d > CURRENT_DATE ORDER BY d)
            ELSE -row_number() OVER (PARTITION BY d > CURRENT_DATE ORDER BY d DESC) END AS rang
FROM generate_series(CURRENT_DATE - 14, CURRENT_DATE + 14, interval '1 day') AS d
WHERE extract(isodow FROM d) < 6 AND d::date <> CURRENT_DATE;

WITH r(n, p, rang, heure, forme, motif) AS (VALUES
    (1, 1,  -4, time '09:00', 'PRESENTIEL',       'Contrôle de la tension'),
    (2, 2,  -3, time '10:20', 'TELECONSULTATION', 'Suivi du diabète'),
    (3, 4,  -2, time '14:00', 'PRESENTIEL',       'Bilan respiratoire'),
    (4, 6,  -1, time '11:40', 'TELECONSULTATION', 'Résultats de la prise de sang'),
    (5, 1,   1, time '09:40', 'PRESENTIEL',       'Renouvellement d''ordonnance'),
    (6, 2,   1, time '11:00', 'PRESENTIEL',       'Consultation de suivi'),
    (7, 4,   2, time '08:40', 'TELECONSULTATION', 'Point sur le traitement de l''asthme'),
    (8, 6,   3, time '15:00', 'PRESENTIEL',       'Consultation de suivi'),
    (9, 10,  4, time '10:00', 'PRESENTIEL',       'Suivi après chute'),
    (10, 8,  6, time '14:20', 'TELECONSULTATION', 'Surveillance du traitement anticoagulant'))
INSERT INTO rendez_vous (id, medecin_id, patient_id, debut, fin, forme, motif, urgence, statut, cree_le)
SELECT ('c6000000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid, '11111111-1111-4111-8111-111111111111',
       ('a0000000-0000-4000-8000-' || lpad(p::text, 12, '0'))::uuid,
       (o.jour + heure) AT TIME ZONE 'Africa/Tunis', (o.jour + heure + interval '20 minutes') AT TIME ZONE 'Africa/Tunis',
       forme, motif, false, 'PLANIFIE', now() - interval '10 days'
FROM r JOIN ouvres o ON o.rang = r.rang
ON CONFLICT DO NOTHING;

-- ============================ Historique des fiches médicales ============================
\connect patients_db

INSERT INTO modification_fiche (id, patient_id, medecin_id, date, resume, aucun_changement, alerte_id)
SELECT ('c7000000-0000-4000-8000-' || lpad(v.n::text, 12, '0'))::uuid,
       ('a0000000-0000-4000-8000-' || lpad(v.p::text, 12, '0'))::uuid, v.auteur::uuid,
       now() - v.heures * interval '1 hour', v.resume, false,
       ('c3000000-0000-4000-8000-' || lpad(v.n::text, 12, '0'))::uuid
FROM (VALUES
    (1, 5, '11111111-1111-4111-8111-111111111111', 165, 'Bisoprolol réévalué, contrôle à une semaine.'),
    (3, 9, '11111111-1111-4111-8111-111111111111', 130, 'Infection urinaire probable, antibiotique prescrit.'),
    (4, 3, '22222222-2222-4222-8222-222222222222', 117, 'Hospitalisation de 48 h pour décompensation.'),
    (6, 7, '22222222-2222-4222-8222-222222222222',  82, 'Oxygène à domicile prescrit au retour.'),
    (9, 9, '22222222-2222-4222-8222-222222222222',  39, 'Passage aux urgences, retour le soir même.'),
    (10, 3, '11111111-1111-4111-8111-111111111111', 28, 'Salbutamol : technique d''inhalation revue.')
) AS v(n, p, auteur, heures, resume)
ON CONFLICT DO NOTHING;

\echo 'Historique de démonstration chargé.'
