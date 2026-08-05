package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import sn.ipm.userservice.domain.CardStatus;

@Schema(description = "Nouvel etat a appliquer a la carte")
public record UpdateCardStatusRequest(

        @Schema(description = "ACTIVE pour reactiver la carte, BLOCKED en cas de perte, de vol ou de fraude",
                example = "BLOCKED")
        @NotNull(message = "Le statut est obligatoire")
        CardStatus status) {
}
