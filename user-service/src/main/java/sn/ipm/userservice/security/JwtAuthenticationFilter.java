package sn.ipm.userservice.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Verifie le jeton JWT presente dans l'en-tete {@code Authorization} et place
 * l'utilisateur authentifie dans le contexte de securite.
 *
 * <p>Une requete sans en-tete traverse le filtre sans etre authentifiee : ce
 * sont les regles de {@link SecurityConfig} qui decident ensuite si l'acces
 * est autorise. En revanche, un jeton present mais invalide interrompt
 * immediatement le traitement avec un message explicite.</p>
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIXE_BEARER = "Bearer ";

    private final JwtService jwtService;
    private final EcrivainErreurJson ecrivainErreur;

    @Override
    protected void doFilterInternal(HttpServletRequest requete,
                                    HttpServletResponse reponse,
                                    FilterChain chaine) throws ServletException, IOException {

        String entete = requete.getHeader(HttpHeaders.AUTHORIZATION);

        if (entete == null || !entete.startsWith(PREFIXE_BEARER)) {
            chaine.doFilter(requete, reponse);
            return;
        }

        String token = entete.substring(PREFIXE_BEARER.length()).trim();

        try {
            JwtPrincipal utilisateur = jwtService.lireToken(token);

            // Le role du jeton devient une autorite Spring Security, ce qui
            // permet d'utiliser @PreAuthorize("hasRole('ADMIN')") sur les
            // methodes des controleurs.
            var authentification = new UsernamePasswordAuthenticationToken(
                    utilisateur,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + utilisateur.role().name())));

            SecurityContextHolder.getContext().setAuthentication(authentification);

        } catch (ExpiredJwtException e) {
            ecrivainErreur.ecrire(requete, reponse, HttpStatus.UNAUTHORIZED,
                    "Jeton expire",
                    "Votre session a expire. Veuillez vous reconnecter pour obtenir un nouveau jeton.");
            return;

        } catch (JwtException | IllegalArgumentException e) {
            ecrivainErreur.ecrire(requete, reponse, HttpStatus.UNAUTHORIZED,
                    "Jeton invalide",
                    "Le jeton fourni est invalide ou sa signature ne correspond pas.");
            return;
        }

        chaine.doFilter(requete, reponse);
    }
}
