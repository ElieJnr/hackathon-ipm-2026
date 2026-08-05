-- =====================================================================
-- Hackathon Academique IPM 2026 - Initialisation du serveur PostgreSQL
-- =====================================================================
-- Ce script est execute UNE SEULE FOIS, au tout premier demarrage du
-- conteneur PostgreSQL (volume vide).
--
-- Choix d'architecture retenu par l'equipe : UNE base de donnees
-- (ipm_transport) et UN SCHEMA PAR MICROSERVICE. Chaque service ne
-- possede et n'accede QU'A son propre schema ; aucun service ne lit ni
-- n'ecrit dans les tables d'un autre. Les echanges passent uniquement
-- par les API REST.
--
-- Les schemas des groupes 2 et 3 sont crees ici pour que leurs services
-- puissent se brancher sans rien modifier a l'infrastructure.
-- =====================================================================

CREATE SCHEMA IF NOT EXISTS user_service;
CREATE SCHEMA IF NOT EXISTS transport_service;
CREATE SCHEMA IF NOT EXISTS payment_service;

COMMENT ON SCHEMA user_service      IS 'Groupe 1 - Utilisateurs, cartes de transport, portefeuille electronique';
COMMENT ON SCHEMA transport_service IS 'Groupe 2 - Bus, chauffeurs, lignes, arrets, trajets';
COMMENT ON SCHEMA payment_service   IS 'Groupe 3 - Recharges, paiements, tarifs';

-- Base dediee aux tests automatises, afin que l'execution des tests
-- ne detruise jamais les donnees de demonstration.
CREATE DATABASE ipm_transport_test OWNER ipm;
