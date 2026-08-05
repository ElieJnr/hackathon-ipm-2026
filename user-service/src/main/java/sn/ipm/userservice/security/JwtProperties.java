package sn.ipm.userservice.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametres du jeton JWT, alimentes par le bloc {@code ipm.jwt} de
 * application.yml.
 *
 * @param secret          secret HMAC partage par les trois microservices
 * @param issuer          emetteur attendu dans le jeton
 * @param expirationHours duree de validite du jeton, en heures
 */
@ConfigurationProperties(prefix = "ipm.jwt")
public record JwtProperties(String secret, String issuer, int expirationHours) {
}
