package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Indicateurs du tableau de bord (fonctionnalite bonus du cahier des charges).
 */
@Schema(description = "Indicateurs statistiques de la plateforme")
public record StatsResponse(

        @Schema(example = "12") long totalUsers,
        @Schema(example = "11") long activeUsers,
        @Schema(example = "1")  long administrators,
        @Schema(example = "11") long passengers,

        @Schema(example = "11") long totalCards,
        @Schema(example = "10") long activeCards,
        @Schema(example = "1")  long blockedCards,

        @Schema(description = "Somme des soldes de toutes les cartes, en francs CFA", example = "48500.00")
        BigDecimal totalBalance,

        @Schema(description = "Montant total recharge depuis l'ouverture du service", example = "75000.00")
        BigDecimal totalCredited,

        @Schema(description = "Montant total debite depuis l'ouverture du service", example = "26500.00")
        BigDecimal totalDebited,

        @Schema(description = "Nombre de recharges enregistrees", example = "14")
        long creditCount,

        @Schema(description = "Nombre de trajets payes", example = "31")
        long debitCount) {
}
