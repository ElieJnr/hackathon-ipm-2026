package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Reponse a la creation d'un utilisateur.
 *
 * <p>Les etapes 1 et 2 du scenario decrit dans le cahier des charges
 * (creation de l'utilisateur, puis generation de la carte virtuelle) sont
 * traitees par un seul appel et dans une seule transaction : un utilisateur
 * ne peut pas exister sans sa carte.</p>
 */
@Schema(description = "Utilisateur cree et carte de transport generee automatiquement")
public record CreateUserResponse(

        UserResponse user,

        @Schema(description = "Carte generee. Absente lorsque l'utilisateur cree est un administrateur.")
        CardResponse card) {
}
