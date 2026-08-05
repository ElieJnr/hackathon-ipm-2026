package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import sn.ipm.userservice.domain.Role;

@Schema(description = "Donnees de creation d'un utilisateur. Une carte de transport virtuelle "
        + "est generee automatiquement pour les passagers.")
public record CreateUserRequest(

        @Schema(example = "Fatou")
        @NotBlank(message = "Le prenom est obligatoire")
        @Size(max = 60, message = "Le prenom ne peut pas depasser 60 caracteres")
        String firstName,

        @Schema(example = "Sarr")
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 60, message = "Le nom ne peut pas depasser 60 caracteres")
        String lastName,

        @Schema(example = "fatou.sarr@ipm.sn")
        @NotBlank(message = "L'adresse electronique est obligatoire")
        @Email(message = "L'adresse electronique n'est pas valide")
        @Size(max = 120, message = "L'adresse electronique ne peut pas depasser 120 caracteres")
        String email,

        @Schema(example = "+221771234567")
        @Pattern(regexp = "^$|^\\+?[0-9 ]{6,20}$", message = "Le numero de telephone n'est pas valide")
        String phone,

        @Schema(example = "Passer123!")
        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(min = 8, max = 72, message = "Le mot de passe doit contenir entre 8 et 72 caracteres")
        String password,

        @Schema(description = "Role attribue. PASSENGER si non precise.", example = "PASSENGER")
        Role role) {
}
