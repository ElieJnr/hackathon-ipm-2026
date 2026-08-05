package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.ipm.userservice.domain.CardTransaction;
import sn.ipm.userservice.domain.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Mouvement figurant dans l'historique d'une carte")
public record TransactionResponse(

        Long id,
        TransactionType type,
        BigDecimal amount,

        @Schema(description = "Solde de la carte apres ce mouvement")
        BigDecimal balanceAfter,

        String reference,
        String label,
        LocalDateTime createdAt) {

    public static TransactionResponse depuis(CardTransaction mouvement) {
        return new TransactionResponse(
                mouvement.getId(),
                mouvement.getType(),
                mouvement.getAmount(),
                mouvement.getBalanceAfter(),
                mouvement.getReference(),
                mouvement.getLabel(),
                mouvement.getCreatedAt());
    }
}
