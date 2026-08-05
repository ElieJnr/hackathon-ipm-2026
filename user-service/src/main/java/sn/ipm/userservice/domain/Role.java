package sn.ipm.userservice.domain;

/**
 * Roles de la plateforme.
 *
 * <p>Deux roles suffisent et ils sont connus a l'avance : une table de
 * reference en base n'apporterait aucune souplesse utile. Le nom de la
 * constante est repris tel quel dans le jeton JWT (claim {@code role}),
 * ce qui permet aux Transport et Payment Services de controler les acces
 * sans appeler le User Service.</p>
 */
public enum Role {

    /** Administre la plateforme : cree les utilisateurs, consulte les statistiques. */
    ADMIN,

    /** Voyageur : consulte son profil, sa carte et son historique. */
    PASSENGER
}
