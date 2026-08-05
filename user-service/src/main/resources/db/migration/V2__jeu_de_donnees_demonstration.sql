-- =====================================================================
-- Hackathon Academique IPM 2026 - Groupe 1 - User Service
-- V2 : jeu de donnees de demonstration
-- =====================================================================
-- Ces donnees permettent de demarrer la demonstration immediatement,
-- sans avoir a creer manuellement un compte administrateur.
--
-- Comptes disponibles (mots de passe hachés en BCrypt) :
--   admin@ipm.sn         / Admin123!   -> role ADMIN
--   payment-service@ipm.sn / Service123! -> compte de service utilise par le
--                                         Payment Service pour appeler les
--                                         operations de credit et de debit
--   moussa.diop@ipm.sn   / Passer123!  -> passager, carte approvisionnee
--   awa.ndiaye@ipm.sn    / Passer123!  -> passager, carte approvisionnee
--   ibrahima.fall@ipm.sn / Passer123!  -> passager, CARTE BLOQUEE (sert a
--                                         demontrer le refus de debit)
-- =====================================================================

-- ---------------------------------------------------------------------
-- Utilisateurs
-- ---------------------------------------------------------------------
INSERT INTO user_service.users (first_name, last_name, email, phone, password, role, active) VALUES
    ('Awa',      'Sow',    'admin@ipm.sn',         '+221770000001', '$2a$10$HLBUquh2XcGs.XGYIpdVeOt3qki1WkOn9vlzqFx..g5MB2cm.sWHu', 'ADMIN',     TRUE),
    -- Compte technique du Payment Service. Il ne correspond a aucune personne :
    -- il permet au microservice de paiement de s'authentifier pour appeler les
    -- operations de credit et de debit, sans reutiliser le compte d'un humain.
    ('Payment',  'Service', 'payment-service@ipm.sn', NULL,        '$2a$10$CIZeqg8TmNNNB8PoxOlPteyP4tpRFwtXiNItHbTfBcTI1PCxyIJe2', 'ADMIN',     TRUE),
    ('Moussa',   'Diop',   'moussa.diop@ipm.sn',   '+221770000002', '$2a$10$0RunFHi3rsNvpyOX3b4bd.xIzANB8ciY.wj24/ydtZNu1b72fMNRy', 'PASSENGER', TRUE),
    ('Awa',      'Ndiaye', 'awa.ndiaye@ipm.sn',    '+221770000003', '$2a$10$0RunFHi3rsNvpyOX3b4bd.xIzANB8ciY.wj24/ydtZNu1b72fMNRy', 'PASSENGER', TRUE),
    ('Ibrahima', 'Fall',   'ibrahima.fall@ipm.sn', '+221770000004', '$2a$10$0RunFHi3rsNvpyOX3b4bd.xIzANB8ciY.wj24/ydtZNu1b72fMNRy', 'PASSENGER', TRUE);

-- ---------------------------------------------------------------------
-- Cartes de transport
-- ---------------------------------------------------------------------
-- L'administrateur ne dispose pas de carte : il administre la plateforme,
-- il ne voyage pas.
-- ---------------------------------------------------------------------
INSERT INTO user_service.cards (card_number, user_id, balance, status)
SELECT 'IPM202600000001', id, 5000.00, 'ACTIVE'  FROM user_service.users WHERE email = 'moussa.diop@ipm.sn';

INSERT INTO user_service.cards (card_number, user_id, balance, status)
SELECT 'IPM202600000002', id, 1500.00, 'ACTIVE'  FROM user_service.users WHERE email = 'awa.ndiaye@ipm.sn';

INSERT INTO user_service.cards (card_number, user_id, balance, status)
SELECT 'IPM202600000003', id,  800.00, 'BLOCKED' FROM user_service.users WHERE email = 'ibrahima.fall@ipm.sn';

-- ---------------------------------------------------------------------
-- Historique des cartes
-- ---------------------------------------------------------------------
INSERT INTO user_service.card_transactions (card_id, type, amount, balance_after, reference, label)
SELECT id, 'CREDIT', 7000.00, 7000.00, 'DEMO-RECHARGE-001', 'Recharge Wave (simulation)'
FROM user_service.cards WHERE card_number = 'IPM202600000001';

INSERT INTO user_service.card_transactions (card_id, type, amount, balance_after, reference, label)
SELECT id, 'DEBIT', 2000.00, 5000.00, 'DEMO-TRAJET-001', 'Trajet ligne 1 - Dakar / Guediawaye'
FROM user_service.cards WHERE card_number = 'IPM202600000001';

INSERT INTO user_service.card_transactions (card_id, type, amount, balance_after, reference, label)
SELECT id, 'CREDIT', 2000.00, 2000.00, 'DEMO-RECHARGE-002', 'Recharge Wave (simulation)'
FROM user_service.cards WHERE card_number = 'IPM202600000002';

INSERT INTO user_service.card_transactions (card_id, type, amount, balance_after, reference, label)
SELECT id, 'DEBIT', 500.00, 1500.00, 'DEMO-TRAJET-002', 'Trajet ligne 2 - Plateau / Parcelles'
FROM user_service.cards WHERE card_number = 'IPM202600000002';

INSERT INTO user_service.card_transactions (card_id, type, amount, balance_after, reference, label)
SELECT id, 'CREDIT', 800.00, 800.00, 'DEMO-RECHARGE-003', 'Recharge Wave (simulation)'
FROM user_service.cards WHERE card_number = 'IPM202600000003';
