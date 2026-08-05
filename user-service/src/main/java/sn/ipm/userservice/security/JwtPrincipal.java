package sn.ipm.userservice.security;

import sn.ipm.userservice.domain.Role;

/**
 * Utilisateur authentifie, reconstitue a partir des seuls claims du jeton.
 *
 * <p>Aucun acces a la base n'est necessaire pour authentifier une requete :
 * c'est ce qui permet aux Transport et Payment Services de valider les memes
 * jetons sans jamais appeler le User Service.</p>
 */
public record JwtPrincipal(Long userId, String email, Role role) {
}
