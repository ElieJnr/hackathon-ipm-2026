package sn.ipm.userservice.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import sn.ipm.userservice.domain.Role;
import sn.ipm.userservice.domain.User;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Emission et verification des jetons JWT.
 *
 * <p>Algorithme HS256 avec un secret symetrique partage par les trois
 * microservices. Ce choix est volontaire : chaque service verifie la
 * signature localement, sans appel reseau au User Service. Il n'existe donc
 * aucune dependance a l'execution entre les services pour l'authentification.</p>
 */
@Service
public class JwtService {

    private final SecretKey cle;
    private final String issuer;
    private final int dureeEnHeures;

    public JwtService(JwtProperties proprietes) {
        this.cle = Keys.hmacShaKeyFor(proprietes.secret().getBytes(StandardCharsets.UTF_8));
        this.issuer = proprietes.issuer();
        this.dureeEnHeures = proprietes.expirationHours();
    }

    /**
     * Produit un jeton pour l'utilisateur donne.
     *
     * <p>Structure figee avec les groupes 2 et 3 :</p>
     * <pre>
     *   sub   : identifiant de l'utilisateur
     *   email : adresse electronique
     *   role  : ADMIN ou PASSENGER
     *   iss   : ipm-2026
     *   exp   : date d'expiration
     * </pre>
     */
    public String genererToken(User utilisateur) {
        Instant maintenant = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(utilisateur.getId()))
                .claim("email", utilisateur.getEmail())
                .claim("role", utilisateur.getRole().name())
                .issuer(issuer)
                .issuedAt(Date.from(maintenant))
                .expiration(Date.from(maintenant.plus(dureeEnHeures, ChronoUnit.HOURS)))
                // L'algorithme est impose explicitement : les trois services
                // doivent produire et accepter exactement le meme format.
                .signWith(cle, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Verifie la signature, l'emetteur et la date d'expiration du jeton, puis
     * en extrait l'utilisateur.
     *
     * @throws JwtException si le jeton est invalide, expire ou mal signe
     */
    public JwtPrincipal lireToken(String token) {
        Jws<Claims> jeton = Jwts.parser()
                .verifyWith(cle)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token);

        Claims claims = jeton.getPayload();
        return new JwtPrincipal(
                Long.valueOf(claims.getSubject()),
                claims.get("email", String.class),
                Role.valueOf(claims.get("role", String.class)));
    }

    public long dureeEnSecondes() {
        return dureeEnHeures * 3600L;
    }
}
