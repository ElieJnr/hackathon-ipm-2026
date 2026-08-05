package sn.ipm.userservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.ipm.userservice.domain.User;
import sn.ipm.userservice.dto.LoginRequest;
import sn.ipm.userservice.dto.LoginResponse;
import sn.ipm.userservice.dto.UserResponse;
import sn.ipm.userservice.exception.ApiException;
import sn.ipm.userservice.repository.UserRepository;
import sn.ipm.userservice.security.JwtPrincipal;
import sn.ipm.userservice.security.JwtService;

/**
 * Authentification des utilisateurs et delivrance des jetons.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository utilisateurs;
    private final PasswordEncoder encodeurMotDePasse;
    private final JwtService jwtService;

    /**
     * Verifie les identifiants et delivre un jeton JWT.
     *
     * <p>Le meme message est renvoye que l'adresse soit inconnue ou que le mot
     * de passe soit faux : distinguer les deux cas permettrait de decouvrir
     * quelles adresses sont enregistrees sur la plateforme.</p>
     */
    public LoginResponse authentifier(LoginRequest demande) {

        User utilisateur = utilisateurs.findByEmail(demande.email().trim().toLowerCase())
                .orElseThrow(() -> ApiException.nonAuthentifie(
                        "Adresse electronique ou mot de passe incorrect."));

        if (!encodeurMotDePasse.matches(demande.password(), utilisateur.getPassword())) {
            log.warn("Echec d'authentification pour l'adresse {}", demande.email());
            throw ApiException.nonAuthentifie("Adresse electronique ou mot de passe incorrect.");
        }

        if (Boolean.FALSE.equals(utilisateur.getActive())) {
            throw ApiException.interdit("Ce compte a ete desactive. Contactez un administrateur.");
        }

        log.info("Authentification reussie pour {} (role {})", utilisateur.getEmail(), utilisateur.getRole());

        return LoginResponse.of(
                jwtService.genererToken(utilisateur),
                jwtService.dureeEnSecondes(),
                UserResponse.depuis(utilisateur));
    }

    /**
     * Profil de l'utilisateur porte par le jeton.
     *
     * <p>Les donnees sont relues en base plutot que reprises du jeton : un
     * profil modifie ou un compte desactive apres l'emission du jeton doit
     * etre visible immediatement.</p>
     */
    public UserResponse profil(JwtPrincipal principal) {
        User utilisateur = utilisateurs.findById(principal.userId())
                .orElseThrow(() -> ApiException.introuvable(
                        "L'utilisateur porte par ce jeton n'existe plus."));
        return UserResponse.depuis(utilisateur);
    }
}
