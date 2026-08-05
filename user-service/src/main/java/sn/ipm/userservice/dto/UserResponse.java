package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.ipm.userservice.domain.Role;
import sn.ipm.userservice.domain.User;

import java.time.LocalDateTime;

/**
 * Representation d'un utilisateur exposee par l'API.
 *
 * <p>Le mot de passe n'y figure jamais : c'est la raison d'etre de ce DTO,
 * qui evite d'exposer directement l'entite JPA.</p>
 */
@Schema(description = "Utilisateur de la plateforme")
public record UserResponse(

        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        Role role,
        Boolean active,
        LocalDateTime createdAt) {

    public static UserResponse depuis(User utilisateur) {
        return new UserResponse(
                utilisateur.getId(),
                utilisateur.getFirstName(),
                utilisateur.getLastName(),
                utilisateur.getEmail(),
                utilisateur.getPhone(),
                utilisateur.getRole(),
                utilisateur.getActive(),
                utilisateur.getCreatedAt());
    }
}
