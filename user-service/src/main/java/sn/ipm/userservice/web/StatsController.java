package sn.ipm.userservice.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sn.ipm.userservice.dto.StatsResponse;
import sn.ipm.userservice.service.StatsService;

/**
 * Tableau de bord statistique (fonctionnalite bonus du cahier des charges).
 */
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "4. Tableau de bord", description = "Indicateurs statistiques (bonus)")
public class StatsController {

    private final StatsService statsService;

    @GetMapping
    @Operation(summary = "Consulter les indicateurs de la plateforme",
            description = """
                    Nombre d'utilisateurs et de cartes, encours total du portefeuille, montants
                    recharges et debites. Ces valeurs alimentent le tableau de bord du frontend.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Indicateurs calcules"),
            @ApiResponse(responseCode = "403", description = "Reserve aux administrateurs", content = @Content)
    })
    public StatsResponse indicateurs() {
        return statsService.calculer();
    }
}
