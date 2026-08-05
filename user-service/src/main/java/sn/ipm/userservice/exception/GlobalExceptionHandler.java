package sn.ipm.userservice.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Traduction centralisee des exceptions en reponses HTTP.
 *
 * <p>Toutes les erreurs de l'API sortent au format <em>Problem Detail</em>
 * (RFC 7807), qui est le standard pris en charge nativement par Spring Boot 3.
 * Les consommateurs (frontend Angular, Transport Service, Payment Service)
 * n'ont donc qu'un seul format d'erreur a traiter.</p>
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /** Erreurs metier explicitement levees par le service. */
    @ExceptionHandler(ApiException.class)
    public ProblemDetail traiterErreurMetier(ApiException exception, HttpServletRequest requete) {
        return construire(exception.getStatut(), exception.getTitre(), exception.getMessage(), requete);
    }

    /**
     * Echec de la validation Bean Validation sur le corps de la requete.
     * Le detail liste les champs fautifs, ce qui rend l'API utilisable sans
     * avoir a deviner ce qui ne va pas.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail traiterValidation(MethodArgumentNotValidException exception,
                                           HttpServletRequest requete) {

        Map<String, String> champsInvalides = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(erreur -> champsInvalides.putIfAbsent(erreur.getField(), erreur.getDefaultMessage()));

        ProblemDetail probleme = construire(HttpStatus.BAD_REQUEST, "Donnees invalides",
                "Un ou plusieurs champs de la requete sont invalides.", requete);
        probleme.setProperty("errors", champsInvalides);
        return probleme;
    }

    /** Corps de requete absent ou JSON mal forme. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail traiterJsonIllisible(HttpServletRequest requete) {
        return construire(HttpStatus.BAD_REQUEST, "Requete illisible",
                "Le corps de la requete est absent ou son format JSON est invalide.", requete);
    }

    /** Parametre d'URL du mauvais type, par exemple un identifiant non numerique. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail traiterTypeIncorrect(MethodArgumentTypeMismatchException exception,
                                              HttpServletRequest requete) {
        return construire(HttpStatus.BAD_REQUEST, "Parametre invalide",
                "La valeur du parametre '%s' est invalide.".formatted(exception.getName()), requete);
    }

    /**
     * Violation d'une contrainte de la base : unicite d'une adresse
     * electronique ou d'un numero de carte, solde negatif refuse par la
     * contrainte de verification.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail traiterContrainteBase(DataIntegrityViolationException exception,
                                               HttpServletRequest requete) {
        log.warn("Violation d'une contrainte de la base de donnees : {}", exception.getMostSpecificCause().getMessage());
        return construire(HttpStatus.CONFLICT, "Conflit",
                "L'operation viole une contrainte d'integrite des donnees.", requete);
    }

    /**
     * Acces refuse par une regle {@code @PreAuthorize}.
     *
     * <p>Ce cas doit etre traite explicitement : sans ce gestionnaire,
     * l'exception serait capturee par le filet de securite ci-dessous et
     * l'appelant recevrait une 500 au lieu d'une 403.</p>
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail traiterAccesRefuse(HttpServletRequest requete) {
        return construire(HttpStatus.FORBIDDEN, "Acces refuse",
                "Votre role ne vous autorise pas a acceder a cette ressource.", requete);
    }

    /** URL inconnue. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail traiterUrlInconnue(HttpServletRequest requete) {
        return construire(HttpStatus.NOT_FOUND, "Ressource introuvable",
                "Aucune ressource ne correspond a cette adresse.", requete);
    }

    /**
     * Filet de securite : toute exception non prevue devient une 500 dont le
     * detail reste generique. La trace complete part dans les journaux et
     * n'est jamais exposee au client.
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail traiterErreurImprevue(Exception exception, HttpServletRequest requete) {
        log.error("Erreur inattendue sur {} {}", requete.getMethod(), requete.getRequestURI(), exception);
        return construire(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne",
                "Une erreur inattendue est survenue. Contactez l'administrateur du service.", requete);
    }

    private ProblemDetail construire(HttpStatus statut, String titre, String detail,
                                     HttpServletRequest requete) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(statut, detail);
        probleme.setTitle(titre);
        probleme.setInstance(URI.create(requete.getRequestURI()));
        probleme.setProperty("timestamp", LocalDateTime.now().toString());
        return probleme;
    }
}
