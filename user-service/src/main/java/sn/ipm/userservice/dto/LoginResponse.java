package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Jeton d'acces et profil de l'utilisateur connecte")
public record LoginResponse(

        @Schema(description = "Jeton JWT a placer dans l'en-tete Authorization",
                example = "eyJhbGciOiJIUzI1NiJ9...")
        String token,

        @Schema(description = "Type de jeton", example = "Bearer")
        String type,

        @Schema(description = "Duree de validite du jeton, en secondes", example = "86400")
        long expiresIn,

        UserResponse user) {

    public static LoginResponse of(String token, long expiresIn, UserResponse user) {
        return new LoginResponse(token, "Bearer", expiresIn, user);
    }
}
