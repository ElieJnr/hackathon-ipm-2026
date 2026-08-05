package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.ipm.userservice.domain.Card;
import sn.ipm.userservice.domain.CardStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Carte de transport et solde du portefeuille associe")
public record CardResponse(

        Long id,

        @Schema(description = "Identifiant presente lors de la validation du passager",
                example = "IPM202600000001")
        String cardNumber,

        @Schema(description = "Solde disponible en francs CFA", example = "5000.00")
        BigDecimal balance,

        CardStatus status,

        @Schema(description = "Identifiant du proprietaire de la carte", example = "2")
        Long ownerId,

        @Schema(description = "Nom complet du proprietaire", example = "Moussa Diop")
        String ownerName,

        LocalDateTime createdAt) {

    public static CardResponse depuis(Card carte) {
        return new CardResponse(
                carte.getId(),
                carte.getCardNumber(),
                carte.getBalance(),
                carte.getStatus(),
                carte.getUser().getId(),
                carte.getUser().fullName(),
                carte.getCreatedAt());
    }
}
