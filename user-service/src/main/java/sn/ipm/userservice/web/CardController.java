package sn.ipm.userservice.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sn.ipm.userservice.dto.CardResponse;
import sn.ipm.userservice.dto.PageResponse;
import sn.ipm.userservice.dto.TransactionResponse;
import sn.ipm.userservice.dto.UpdateCardStatusRequest;
import sn.ipm.userservice.dto.WalletOperationRequest;
import sn.ipm.userservice.dto.WalletOperationResponse;
import sn.ipm.userservice.security.JwtPrincipal;
import sn.ipm.userservice.service.CardService;

import java.util.List;

/**
 * Cartes de transport et portefeuille electronique.
 *
 * <p>Les operations de credit et de debit constituent le <strong>contrat
 * d'integration</strong> avec le Payment Service.</p>
 */
@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
@Tag(name = "3. Cartes et portefeuille",
        description = "Consultation des cartes, solde, historique, credit et debit")
public class CardController {

    private final CardService cardService;

    @GetMapping("/me")
    @Operation(summary = "Consulter ses propres cartes",
            description = "Retourne les cartes de l'utilisateur connecte, avec leur solde.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cartes de l'utilisateur connecte"),
            @ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content)
    })
    public List<CardResponse> mesCartes(@AuthenticationPrincipal JwtPrincipal utilisateurConnecte) {
        return cardService.cartesDe(utilisateurConnecte.userId());
    }

    @GetMapping("/{cardNumber}")
    @Operation(summary = "Consulter une carte et son solde",
            description = """
                    Un passager ne peut consulter que ses propres cartes ; un administrateur
                    accede a toutes les cartes.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Carte trouvee"),
            @ApiResponse(responseCode = "403", description = "Cette carte appartient a un autre utilisateur", content = @Content),
            @ApiResponse(responseCode = "404", description = "Numero de carte inconnu", content = @Content)
    })
    public CardResponse consulter(@PathVariable String cardNumber,
                                  @AuthenticationPrincipal JwtPrincipal utilisateurConnecte) {
        return cardService.consulter(cardNumber, utilisateurConnecte);
    }

    @GetMapping("/{cardNumber}/transactions")
    @Operation(summary = "Consulter l'historique d'une carte",
            description = "Recharges et debits, du plus recent au plus ancien.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historique pagine"),
            @ApiResponse(responseCode = "403", description = "Cette carte appartient a un autre utilisateur", content = @Content),
            @ApiResponse(responseCode = "404", description = "Numero de carte inconnu", content = @Content)
    })
    public PageResponse<TransactionResponse> historique(
            @PathVariable String cardNumber,
            @AuthenticationPrincipal JwtPrincipal utilisateurConnecte,
            @ParameterObject @PageableDefault(size = 20) Pageable pagination) {
        return cardService.historique(cardNumber, utilisateurConnecte, pagination);
    }

    // -----------------------------------------------------------------
    // Contrat d'integration avec le Payment Service
    // -----------------------------------------------------------------

    @PostMapping("/{cardNumber}/credit")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Crediter une carte (recharge)",
            description = """
                    **Appele par le Payment Service** a l'issue d'une recharge Wave.

                    L'operation est idempotente : si la meme `reference` est envoyee deux fois,
                    le second appel retourne le resultat du premier avec `alreadyProcessed: true`
                    et le solde n'est credite qu'une seule fois.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Carte creditee, nouveau solde retourne"),
            @ApiResponse(responseCode = "400", description = "Montant ou reference invalide", content = @Content),
            @ApiResponse(responseCode = "403", description = "Reserve aux comptes de service", content = @Content),
            @ApiResponse(responseCode = "404", description = "Numero de carte inconnu", content = @Content),
            @ApiResponse(responseCode = "409", description = "Carte bloquee, ou reference deja utilisee pour une autre carte", content = @Content)
    })
    public WalletOperationResponse crediter(@PathVariable String cardNumber,
                                            @Valid @RequestBody WalletOperationRequest demande) {
        return cardService.crediter(cardNumber, demande);
    }

    @PostMapping("/{cardNumber}/debit")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Debiter une carte (paiement d'un trajet)",
            description = """
                    **Appele par le Payment Service** lorsque le Transport Service valide un
                    passager (etapes 6 a 8 du scenario de la plateforme).

                    Le service verifie successivement l'existence de la carte, son etat, puis la
                    suffisance du solde. Un verrou est pose sur la ligne le temps de l'operation :
                    deux validations simultanees sur la meme carte sont traitees l'une apres
                    l'autre, jamais en parallele.

                    Comme le credit, l'operation est idempotente sur la `reference`, qui doit
                    porter le numero de trajet.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Carte debitee, nouveau solde retourne"),
            @ApiResponse(responseCode = "400", description = "Montant ou reference invalide", content = @Content),
            @ApiResponse(responseCode = "402", description = "Solde insuffisant : le trajet doit etre refuse", content = @Content),
            @ApiResponse(responseCode = "403", description = "Reserve aux comptes de service", content = @Content),
            @ApiResponse(responseCode = "404", description = "Numero de carte inconnu", content = @Content),
            @ApiResponse(responseCode = "409", description = "Carte bloquee, ou reference deja utilisee pour une autre carte", content = @Content)
    })
    public WalletOperationResponse debiter(@PathVariable String cardNumber,
                                           @Valid @RequestBody WalletOperationRequest demande) {
        return cardService.debiter(cardNumber, demande);
    }

    @PatchMapping("/{cardNumber}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Bloquer ou debloquer une carte",
            description = "Une carte bloquee refuse tout debit comme toute recharge.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statut modifie"),
            @ApiResponse(responseCode = "404", description = "Numero de carte inconnu", content = @Content),
            @ApiResponse(responseCode = "409", description = "La carte est deja dans cet etat", content = @Content)
    })
    public CardResponse changerStatut(@PathVariable String cardNumber,
                                      @Valid @RequestBody UpdateCardStatusRequest demande) {
        return cardService.changerStatut(cardNumber, demande.status());
    }
}
