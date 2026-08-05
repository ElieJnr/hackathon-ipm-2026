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
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sn.ipm.userservice.dto.CreateUserRequest;
import sn.ipm.userservice.dto.CreateUserResponse;
import sn.ipm.userservice.dto.PageResponse;
import sn.ipm.userservice.dto.UpdateUserRequest;
import sn.ipm.userservice.dto.UserResponse;
import sn.ipm.userservice.service.UserService;

import java.net.URI;

/**
 * Administration des utilisateurs.
 *
 * <p>L'ensemble de ces operations est reserve aux administrateurs, conformement
 * au scenario du cahier des charges ou c'est l'administrateur qui cree les
 * utilisateurs. Un passager consulte son propre profil via
 * <code>GET /api/auth/me</code>.</p>
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "2. Utilisateurs", description = "Gestion des utilisateurs et des roles (reserve aux administrateurs)")
public class UserController {

    private final UserService userService;

    @PostMapping
    @Operation(summary = "Creer un utilisateur et sa carte de transport",
            description = """
                    Etapes 1 et 2 du scenario de la plateforme, traitees en un seul appel :
                    l'utilisateur est cree **et** sa carte virtuelle est generee dans la meme
                    transaction, avec un solde initial de 0 FCFA.

                    Aucune carte n'est generee lorsque le role demande est `ADMIN`.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Utilisateur cree, carte generee"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides", content = @Content),
            @ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content),
            @ApiResponse(responseCode = "403", description = "Reserve aux administrateurs", content = @Content),
            @ApiResponse(responseCode = "409", description = "Adresse electronique deja utilisee", content = @Content)
    })
    public ResponseEntity<CreateUserResponse> creer(@Valid @RequestBody CreateUserRequest demande) {
        CreateUserResponse resultat = userService.creer(demande);
        return ResponseEntity
                .created(URI.create("/api/users/" + resultat.user().id()))
                .body(resultat);
    }

    @GetMapping
    @Operation(summary = "Lister les utilisateurs",
            description = "Liste paginee. Parametres : `page` (a partir de 0), `size`, `sort`.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page d'utilisateurs"),
            @ApiResponse(responseCode = "403", description = "Reserve aux administrateurs", content = @Content)
    })
    public PageResponse<UserResponse> lister(
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC)
            Pageable pagination) {
        return userService.lister(pagination);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un utilisateur")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Utilisateur trouve"),
            @ApiResponse(responseCode = "404", description = "Utilisateur inexistant", content = @Content)
    })
    public UserResponse consulter(@PathVariable Long id) {
        return userService.parId(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un utilisateur ou son role",
            description = "L'adresse electronique, qui sert d'identifiant de connexion, n'est pas modifiable.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Utilisateur modifie"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides", content = @Content),
            @ApiResponse(responseCode = "404", description = "Utilisateur inexistant", content = @Content)
    })
    public UserResponse modifier(@PathVariable Long id,
                                 @Valid @RequestBody UpdateUserRequest demande) {
        return userService.modifier(id, demande);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Desactiver un utilisateur",
            description = """
                    Desactivation logique : l'utilisateur ne peut plus se connecter, mais ses
                    cartes et son historique sont conserves. Une suppression physique rendrait
                    incoherentes les donnees deja enregistrees par les Transport et Payment
                    Services.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Utilisateur desactive"),
            @ApiResponse(responseCode = "404", description = "Utilisateur inexistant", content = @Content),
            @ApiResponse(responseCode = "409", description = "Utilisateur deja desactive", content = @Content)
    })
    public ResponseEntity<Void> desactiver(@PathVariable Long id) {
        userService.desactiver(id);
        return ResponseEntity.noContent().build();
    }
}
