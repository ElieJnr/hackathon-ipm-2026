package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Identifiants de connexion")
public record LoginRequest(

        @Schema(example = "admin@ipm.sn")
        @NotBlank(message = "L'adresse electronique est obligatoire")
        @Email(message = "L'adresse electronique n'est pas valide")
        String email,

        @Schema(example = "Admin123!")
        @NotBlank(message = "Le mot de passe est obligatoire")
        String password) {
}
