-- Données de démonstration (fictives), chargées seulement si db/demo est dans
-- spring.flyway.locations (par défaut ; à retirer avec PATIENTS_FLYWAY_LOCATIONS=classpath:db/migration).
-- Le membre B pourra les remplacer par le jeu de données de seed/.
-- Mot de passe des deux comptes : demo123 (haché BCrypt, coût 10).

INSERT INTO medecin (id, nom, prenom, login, mot_de_passe_hash, telephone, role) VALUES
('11111111-1111-4111-8111-111111111111', 'Ben Salah', 'Amira', 'dr.referent',
 '$2a$10$QwTqjatGVDDZqdmuuYHt3.4ji8/4ew4JZc05us3qjuOTBJ0P5K5Ni', '+21620000101', 'REFERENT'),
('22222222-2222-4222-8222-222222222222', 'Trabelsi', 'Karim', 'dr.garde',
 '$2a$10$EiW9JY4OBxn0wKCtJnhbguMr6IRr3ioP2cJezyQHRWpkVNZ7wpwW.', '+21620000102', 'GARDE');

INSERT INTO patient (id, nom, prenom, date_naissance, telephone, adresse, capteur_id, medecin_id, actif, cree_le) VALUES
('a0000000-0000-4000-8000-000000000001', 'Gharbi',   'Mohamed', '1948-03-14', '+21650000001',
 '12 rue des Jasmins, 2080 Ariana',        'CAPT-001', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000002', 'Jaziri',   'Fatma',   '1955-07-02', '+21650000002',
 '5 avenue des Orangers, 2070 La Marsa',   'CAPT-002', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000003', 'Mansour',  'Hedi',    '1942-11-23', '+21650000003',
 '8 impasse des Oliviers, 2035 Charguia',  'CAPT-003', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000004', 'Haddad',   'Leila',   '1960-01-30', '+21650000004',
 '21 rue du Lac Leman, 1053 Les Berges',   'CAPT-004', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000005', 'Ayari',    'Sami',    '1951-05-09', '+21650000005',
 '3 rue des Roses, 2000 Le Bardo',         'CAPT-005', '11111111-1111-4111-8111-111111111111', TRUE, CURRENT_TIMESTAMP);

INSERT INTO informations_medicales (patient_id, antecedents, allergies, mis_a_jour_le) VALUES
('a0000000-0000-4000-8000-000000000001', 'Hypertension artérielle', 'Aucune connue', CURRENT_TIMESTAMP),
('a0000000-0000-4000-8000-000000000003', 'BPCO ; insuffisance cardiaque', 'Pénicilline', CURRENT_TIMESTAMP);

INSERT INTO traitement (id, patient_id, medicament, dose, frequence, debut, fin) VALUES
('b0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000001', 'Amlodipine', '5 mg', '1 fois par jour', '2025-01-10', NULL),
('b0000000-0000-4000-8000-000000000002', 'a0000000-0000-4000-8000-000000000003', 'Furosémide', '40 mg', '1 fois par jour', '2025-06-01', NULL),
('b0000000-0000-4000-8000-000000000003', 'a0000000-0000-4000-8000-000000000003', 'Salbutamol', '100 µg', 'à la demande', '2024-09-15', NULL);
