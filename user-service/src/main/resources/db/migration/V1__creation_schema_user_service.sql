-- =====================================================================
-- Hackathon Academique IPM 2026 - Groupe 1 - User Service
-- V1 : creation du schema de donnees
-- =====================================================================
-- Trois tables suffisent a couvrir les fonctionnalites demandees :
--   users              -> gestion des utilisateurs et des roles
--   cards              -> cartes de transport et portefeuille electronique
--   card_transactions  -> historique des cartes (recharges et debits)
--
-- Le role est une colonne contrainte plutot qu'une table de reference
-- associee par une table de jointure : la plateforme ne comporte que
-- deux roles, connus a l'avance et non administrables. Une table
-- 'roles' n'apporterait aucune souplesse utile ici.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Table : users
-- ---------------------------------------------------------------------
CREATE TABLE user_service.users (
    id          BIGSERIAL     PRIMARY KEY,
    first_name  VARCHAR(60)   NOT NULL,
    last_name   VARCHAR(60)   NOT NULL,
    email       VARCHAR(120)  NOT NULL,
    phone       VARCHAR(20),
    password    VARCHAR(100)  NOT NULL,
    role        VARCHAR(20)   NOT NULL DEFAULT 'PASSENGER',
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role  CHECK (role IN ('ADMIN', 'PASSENGER'))
);

COMMENT ON TABLE  user_service.users          IS 'Utilisateurs de la plateforme (administrateurs et passagers)';
COMMENT ON COLUMN user_service.users.password IS 'Mot de passe hache avec BCrypt - jamais stocke en clair';
COMMENT ON COLUMN user_service.users.active   IS 'Desactivation logique : un utilisateur n''est jamais supprime physiquement';

-- ---------------------------------------------------------------------
-- Table : cards
-- ---------------------------------------------------------------------
-- Le solde du portefeuille est porte par la carte. Le User Service est
-- l'unique detenteur de cette valeur sur toute la plateforme : le
-- Payment Service la fait evoluer en appelant les API de credit et de
-- debit, il ne la stocke pas de son cote.
-- ---------------------------------------------------------------------
CREATE TABLE user_service.cards (
    id           BIGSERIAL      PRIMARY KEY,
    card_number  VARCHAR(16)    NOT NULL,
    user_id      BIGINT         NOT NULL,
    balance      NUMERIC(12, 2) NOT NULL DEFAULT 0,
    status       VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_cards_number  UNIQUE (card_number),
    CONSTRAINT fk_cards_user    FOREIGN KEY (user_id) REFERENCES user_service.users (id),
    CONSTRAINT ck_cards_status  CHECK (status IN ('ACTIVE', 'BLOCKED')),
    -- Filet de securite au niveau de la base : un solde ne peut jamais
    -- devenir negatif, meme en cas d'erreur applicative.
    CONSTRAINT ck_cards_balance CHECK (balance >= 0)
);

CREATE INDEX idx_cards_user ON user_service.cards (user_id);

COMMENT ON TABLE  user_service.cards             IS 'Cartes de transport virtuelles et portefeuille electronique associe';
COMMENT ON COLUMN user_service.cards.card_number IS 'Identifiant presente lors de la validation du passager (QR code / NFC)';
COMMENT ON COLUMN user_service.cards.balance     IS 'Solde du portefeuille en francs CFA - source de verite de la plateforme';

-- ---------------------------------------------------------------------
-- Table : card_transactions
-- ---------------------------------------------------------------------
-- Journal des mouvements du portefeuille. La colonne 'reference' porte
-- l'identifiant fourni par le service appelant (numero de recharge du
-- Payment Service, numero de trajet du Transport Service). Son unicite
-- rend les operations idempotentes : rejouer un appel n'entraine jamais
-- un double debit.
-- ---------------------------------------------------------------------
CREATE TABLE user_service.card_transactions (
    id             BIGSERIAL      PRIMARY KEY,
    card_id        BIGINT         NOT NULL,
    type           VARCHAR(20)    NOT NULL,
    amount         NUMERIC(12, 2) NOT NULL,
    balance_after  NUMERIC(12, 2) NOT NULL,
    reference      VARCHAR(80)    NOT NULL,
    label          VARCHAR(160),
    created_at     TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_transactions_reference UNIQUE (reference),
    CONSTRAINT fk_transactions_card      FOREIGN KEY (card_id) REFERENCES user_service.cards (id),
    CONSTRAINT ck_transactions_type      CHECK (type IN ('CREDIT', 'DEBIT')),
    CONSTRAINT ck_transactions_amount    CHECK (amount > 0)
);

CREATE INDEX idx_transactions_card ON user_service.card_transactions (card_id, created_at DESC);

COMMENT ON TABLE  user_service.card_transactions           IS 'Historique des mouvements du portefeuille (recharges et debits)';
COMMENT ON COLUMN user_service.card_transactions.reference IS 'Reference unique fournie par le service appelant - garantit l''idempotence';
