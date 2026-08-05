package sn.ipm.userservice.domain;

/**
 * Etat d'une carte de transport.
 */
public enum CardStatus {

    /** Carte utilisable : les credits et les debits sont acceptes. */
    ACTIVE,

    /** Carte bloquee (perte, vol, fraude) : tout debit est refuse. */
    BLOCKED
}
