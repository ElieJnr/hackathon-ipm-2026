package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.ipm.userservice.domain.CardTransaction;
import sn.ipm.userservice.domain.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Resultat d'un mouvement sur le portefeuille.
 *
 * <p>Le nouveau solde est renvoye immediatement afin que le Payment Service et
 * le Transport Service n'aient pas a effectuer un second appel pour l'obtenir.</p>
 */
@Schema(description = "Resultat d'une operation de credit ou de debit")
public record WalletOperationResponse(

        String cardNumber,
        TransactionType type,

        @Schema(description = "Montant applique", example = "2000.00")
        BigDecimal amount,

        @Schema(description = "Solde de la carte apres l'operation", example = "3000.00")
        BigDecimal newBalance,

        @Schema(description = "Identifiant du mouvement enregistre", example = "12")
        Long transactionId,

        String reference,

        @Schema(description = "Vaut true si l'operation avait deja ete traitee et n'a donc pas "
                + "ete appliquee une seconde fois")
        boolean alreadyProcessed,

        LocalDateTime executedAt) {

    public static WalletOperationResponse depuis(CardTransaction mouvement, boolean dejaTraite) {
        return new WalletOperationResponse(
                mouvement.getCard().getCardNumber(),
                mouvement.getType(),
                mouvement.getAmount(),
                mouvement.getBalanceAfter(),
                mouvement.getId(),
                mouvement.getReference(),
                dejaTraite,
                mouvement.getCreatedAt());
    }
}
