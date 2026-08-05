package sn.ipm.userservice.domain;

/**
 * Sens d'un mouvement du portefeuille electronique.
 */
public enum TransactionType {

    /** Approvisionnement de la carte (recharge Wave transmise par le Payment Service). */
    CREDIT,

    /** Retrait sur la carte (validation d'un passager transmise par le Payment Service). */
    DEBIT
}
