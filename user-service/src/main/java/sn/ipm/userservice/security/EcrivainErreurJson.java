package sn.ipm.userservice.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDateTime;

/**
 * Ecrit une erreur au format RFC 7807 directement dans la reponse HTTP.
 *
 * <p>Les erreurs levees dans la chaine de filtres Spring Security se produisent
 * avant d'atteindre les controleurs : le {@code @RestControllerAdvice} ne peut
 * donc pas les traiter. Cette classe garantit que les reponses 401 et 403
 * conservent malgre tout exactement le meme format que toutes les autres
 * erreurs de l'API.</p>
 */
@Component
@RequiredArgsConstructor
public class EcrivainErreurJson {

    private final ObjectMapper objectMapper;

    public void ecrire(HttpServletRequest requete,
                       HttpServletResponse reponse,
                       HttpStatus statut,
                       String titre,
                       String detail) throws IOException {

        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(statut, detail);
        probleme.setTitle(titre);
        probleme.setInstance(URI.create(requete.getRequestURI()));
        probleme.setProperty("timestamp", LocalDateTime.now().toString());

        reponse.setStatus(statut.value());
        reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        reponse.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(reponse.getOutputStream(), probleme);
    }
}
