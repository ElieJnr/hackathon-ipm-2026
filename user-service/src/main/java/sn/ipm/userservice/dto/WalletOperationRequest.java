package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Demande de mouvement sur le portefeuille : recharge (credit) ou paiement
 * d'un trajet (debit).
 *
 * <p>Un seul format pour les deux operations : elles portent exactement les
 * memes informations, seul le sens change.</p>
 */
@Schema(description = "Mouvement a appliquer au portefeuille d'une carte")
public record WalletOperationRequest(

        @Schema(description = "Montant de l'operation en francs CFA", example = "2000.00")
        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "0.01", message = "Le montant doit etre strictement positif")
        @Digits(integer = 10, fraction = 2, message = "Le montant admet au maximum deux decimales")
        BigDecimal amount,

        @Schema(description = """
                Reference unique de l'operation cote appelant : numero de recharge pour le
                Payment Service, numero de trajet pour le Transport Service.
                Rejouer un appel avec la meme reference ne produit pas de second mouvement.""",
                example = "TRIP-2026-000042")
        @NotBlank(message = "La reference de l'operation est obligatoire")
        @Size(max = 80, message = "La reference ne peut pas depasser 80 caracteres")
        String reference,

        @Schema(description = "Libelle affiche dans l'historique de la carte",
                example = "Trajet ligne 1 - Dakar / Guediawaye")
        @Size(max = 160, message = "Le libelle ne peut pas depasser 160 caracteres")
        String label) {
}
