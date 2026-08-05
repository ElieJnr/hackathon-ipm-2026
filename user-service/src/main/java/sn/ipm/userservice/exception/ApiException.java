package sn.ipm.userservice.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Erreur metier destinee a etre transformee en reponse HTTP.
 *
 * <p>Une seule classe couvre tous les cas d'erreur du service. Une hierarchie
 * d'exceptions (une classe par cas) n'apporterait rien ici : le code HTTP et
 * le message suffisent a decrire l'erreur, et les fabriques statiques
 * ci-dessous gardent les appels lisibles.</p>
 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus statut;
    private final String titre;

    public ApiException(HttpStatus statut, String titre, String message) {
        super(message);
        this.statut = statut;
        this.titre = titre;
    }

    /** 404 : la ressource demandee n'existe pas. */
    public static ApiException introuvable(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "Ressource introuvable", message);
    }

    /** 409 : la demande entre en conflit avec l'etat actuel des donnees. */
    public static ApiException conflit(String message) {
        return new ApiException(HttpStatus.CONFLICT, "Conflit", message);
    }

    /** 400 : la demande est incoherente. */
    public static ApiException requeteInvalide(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "Requete invalide", message);
    }

    /** 401 : identifiants refuses. */
    public static ApiException nonAuthentifie(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Authentification refusee", message);
    }

    /** 403 : utilisateur authentifie mais non autorise sur cette ressource. */
    public static ApiException interdit(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "Acces refuse", message);
    }

    /**
     * 402 : solde insuffisant pour honorer le debit.
     *
     * <p>Ce code est celui attendu par le Payment Service et le Transport
     * Service pour refuser une validation de passager.</p>
     */
    public static ApiException soldeInsuffisant(String message) {
        return new ApiException(HttpStatus.PAYMENT_REQUIRED, "Solde insuffisant", message);
    }
}
