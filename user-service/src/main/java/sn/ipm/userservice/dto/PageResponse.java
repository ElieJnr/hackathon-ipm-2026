package sn.ipm.userservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Enveloppe de pagination stable.
 *
 * <p>Le format {@code Page} de Spring Data expose une vingtaine de champs
 * internes et son serialisation change d'une version a l'autre. Ce record
 * n'expose que ce dont les autres groupes ont besoin, et ne bougera pas.</p>
 */
@Schema(description = "Resultat pagine")
public record PageResponse<T>(

        List<T> content,

        @Schema(description = "Numero de la page, la premiere portant le numero 0", example = "0")
        int page,

        @Schema(description = "Nombre d'elements par page", example = "20")
        int size,

        @Schema(description = "Nombre total d'elements", example = "42")
        long totalElements,

        @Schema(description = "Nombre total de pages", example = "3")
        int totalPages) {

    public static <E, D> PageResponse<D> depuis(Page<E> page, Function<E, D> conversion) {
        return new PageResponse<>(
                page.getContent().stream().map(conversion).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
