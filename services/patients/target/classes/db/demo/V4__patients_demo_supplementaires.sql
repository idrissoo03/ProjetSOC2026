-- Cinq patients fictifs de plus : dix au total, un capteur chacun (phase 2 section 14).
-- Ajoutés aussi aux bases déjà créées, sans toucher aux données existantes.

INSERT INTO patient (id, nom, prenom, date_naissance, telephone, adresse, capteur_id, medecin_id, actif, cree_le) VALUES
('a0000000-0000-4000-8000-000000000006', 'Bouazizi', 'Salma',   '1957-09-18', '+21650000006', '2 rue Ibn Khaldoun, 1006 Bab Souika',        'CAPT-006', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000007', 'Chaabane', 'Ridha',   '1946-02-27', '+21650000007', '14 rue de Marseille, 1000 Tunis',            'CAPT-007', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000008', 'Dridi',    'Mounira', '1950-12-05', '+21650000008', '7 avenue Habib Bourguiba, 2016 Carthage',    'CAPT-008', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000009', 'Khelifi',  'Youssef', '1939-06-11', '+21650000009', '30 rue du Jasmin, 2045 L''Aouina',           'CAPT-009', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000010', 'Mejri',   'Zohra',   '1953-04-22', '+21650000010', '9 rue Al Farabi, 2092 El Manar',             'CAPT-010', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP);

-- Fiches manquantes seulement : une fiche déjà saisie par un médecin n'est pas remplacée.
INSERT INTO informations_medicales (patient_id, antecedents, allergies, mis_a_jour_le)
SELECT CAST(v.id AS UUID), v.antecedents, v.allergies, CURRENT_TIMESTAMP
FROM (VALUES
    ('a0000000-0000-4000-8000-000000000002', 'Diabète de type 2', 'Aucune connue'),
    ('a0000000-0000-4000-8000-000000000004', 'Asthme', 'Aspirine'),
    ('a0000000-0000-4000-8000-000000000005', 'Insuffisance cardiaque ; infarctus en 2022', 'Aucune connue'),
    ('a0000000-0000-4000-8000-000000000006', 'Hypothyroïdie', 'Iode'),
    ('a0000000-0000-4000-8000-000000000007', 'BPCO stade III ; ancien fumeur', 'Aucune connue'),
    ('a0000000-0000-4000-8000-000000000008', 'Fibrillation auriculaire ; hypertension artérielle', 'Sulfamides'),
    ('a0000000-0000-4000-8000-000000000009', 'Diabète de type 2 ; insuffisance rénale chronique', 'Pénicilline'),
    ('a0000000-0000-4000-8000-000000000010', 'Ostéoporose ; chute en 2025', 'Latex')
) AS v(id, antecedents, allergies)
WHERE NOT EXISTS (SELECT 1 FROM informations_medicales i WHERE i.patient_id = CAST(v.id AS UUID));

INSERT INTO traitement (id, patient_id, medicament, dose, frequence, debut, fin) VALUES
('b0000000-0000-4000-8000-000000000004', 'a0000000-0000-4000-8000-000000000002', 'Metformine', '850 mg', '2 fois par jour', '2023-03-12', NULL),
('b0000000-0000-4000-8000-000000000005', 'a0000000-0000-4000-8000-000000000004', 'Béclométasone', '250 µg', '2 fois par jour', '2024-11-04', NULL),
('b0000000-0000-4000-8000-000000000006', 'a0000000-0000-4000-8000-000000000005', 'Bisoprolol', '5 mg', '1 fois par jour', '2022-08-20', NULL),
('b0000000-0000-4000-8000-000000000007', 'a0000000-0000-4000-8000-000000000005', 'Ramipril', '5 mg', '1 fois par jour', '2022-08-20', NULL),
('b0000000-0000-4000-8000-000000000008', 'a0000000-0000-4000-8000-000000000006', 'Lévothyroxine', '75 µg', '1 fois par jour', '2021-05-17', NULL),
('b0000000-0000-4000-8000-000000000009', 'a0000000-0000-4000-8000-000000000007', 'Tiotropium', '18 µg', '1 fois par jour', '2023-10-02', NULL),
('b0000000-0000-4000-8000-000000000010', 'a0000000-0000-4000-8000-000000000007', 'Prednisone', '20 mg', '1 fois par jour', '2026-02-01', '2026-02-08'),
('b0000000-0000-4000-8000-000000000011', 'a0000000-0000-4000-8000-000000000008', 'Apixaban', '5 mg', '2 fois par jour', '2024-04-09', NULL),
('b0000000-0000-4000-8000-000000000012', 'a0000000-0000-4000-8000-000000000008', 'Amlodipine', '10 mg', '1 fois par jour', '2023-01-15', NULL),
('b0000000-0000-4000-8000-000000000013', 'a0000000-0000-4000-8000-000000000009', 'Insuline glargine', '18 unités', '1 fois le soir', '2022-12-01', NULL),
('b0000000-0000-4000-8000-000000000014', 'a0000000-0000-4000-8000-000000000010', 'Calcium et vitamine D', '1 comprimé', '1 fois par jour', '2025-07-21', NULL);
