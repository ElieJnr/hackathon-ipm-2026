package sn.ipm.userservice.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sn.ipm.userservice.dto.LoginRequest;
import sn.ipm.userservice.dto.LoginResponse;
import sn.ipm.userservice.dto.UserResponse;
import sn.ipm.userservice.security.JwtPrincipal;
import sn.ipm.userservice.service.AuthService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "1. Authentification", description = "Connexion et consultation du profil")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @SecurityRequirements  // Point d'entree public : aucun jeton n'est requis.
    @Operation(summary = "Se connecter et obtenir un jeton JWT",
            description = """
                    Verifie les identifiants et retourne un jeton JWT valable 24 heures.

                    Le jeton doit ensuite etre place dans l'en-tete `Authorization: Bearer <jeton>`
                    de chaque appel. Il est accepte a l'identique par le Transport Service et le
                    Payment Service, qui verifient sa signature sans appeler ce service.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Authentification reussie"),
            @ApiResponse(responseCode = "400", description = "Champs manquants ou invalides", content = @io.swagger.v3.oas.annotations.media.Content),
            @ApiResponse(responseCode = "401", description = "Identifiants incorrects", content = @io.swagger.v3.oas.annotations.media.Content),
            @ApiResponse(responseCode = "403", description = "Compte desactive", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public LoginResponse seConnecter(@Valid @RequestBody LoginRequest demande) {
        return authService.authentifier(demande);
    }

    @GetMapping("/me")
    @Operation(summary = "Consulter son propre profil",
            description = "Retourne le profil de l'utilisateur porte par le jeton presente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profil de l'utilisateur connecte"),
            @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expire", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public UserResponse monProfil(@AuthenticationPrincipal JwtPrincipal utilisateurConnecte) {
        return authService.profil(utilisateurConnecte);
    }
}
