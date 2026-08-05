package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import sn.ipm.userservice.domain.Role;

@Schema(description = "Donnees modifiables d'un utilisateur. L'adresse electronique, qui sert "
        + "d'identifiant de connexion, n'est pas modifiable.")
public record UpdateUserRequest(

        @NotBlank(message = "Le prenom est obligatoire")
        @Size(max = 60, message = "Le prenom ne peut pas depasser 60 caracteres")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 60, message = "Le nom ne peut pas depasser 60 caracteres")
        String lastName,

        @Pattern(regexp = "^$|^\\+?[0-9 ]{6,20}$", message = "Le numero de telephone n'est pas valide")
        String phone,

        @Schema(description = "Nouveau role. Inchange si absent.")
        Role role,

        @Schema(description = "Compte actif ou desactive. Inchange si absent.")
        Boolean active) {
}
