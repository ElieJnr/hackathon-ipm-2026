package sn.ipm.userservice.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuration de la securite du microservice.
 *
 * <p>Le service est sans session : aucun etat d'authentification n'est
 * conserve entre deux requetes, tout est porte par le jeton JWT. C'est ce qui
 * permet de demarrer plusieurs instances du service sans partage de session.</p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter filtreJwt;
    private final EcrivainErreurJson ecrivainErreur;

    @Bean
    public SecurityFilterChain chaineDeSecurite(HttpSecurity http) throws Exception {
        http
                // API sans cookie de session : la protection CSRF est sans objet.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(sourceCors()))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(regles -> regles
                        // Seule porte d'entree ouverte : l'authentification.
                        .requestMatchers("/api/auth/login").permitAll()
                        // Documentation des API : ouverte pour la demonstration et
                        // pour permettre aux groupes 2 et 3 de consulter le contrat.
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Sonde utilisee par le healthcheck Docker.
                        .requestMatchers("/actuator/health").permitAll()
                        .anyRequest().authenticated())

                .exceptionHandling(gestion -> gestion
                        .authenticationEntryPoint((requete, reponse, exception) ->
                                ecrivainErreur.ecrire(requete, reponse, HttpStatus.UNAUTHORIZED,
                                        "Authentification requise",
                                        "Cette ressource necessite un jeton JWT valide dans l'en-tete Authorization."))
                        .accessDeniedHandler((requete, reponse, exception) ->
                                ecrivainErreur.ecrire(requete, reponse, HttpStatus.FORBIDDEN,
                                        "Acces refuse",
                                        "Votre role ne vous autorise pas a acceder a cette ressource.")))

                .addFilterBefore(filtreJwt, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * BCrypt : algorithme de hachage lent, concu pour resister aux attaques par
     * force brute. Aucun mot de passe n'est stocke en clair.
     */
    @Bean
    public PasswordEncoder encodeurMotDePasse() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Autorise les appels depuis le frontend Angular et l'API Gateway, qui ne
     * sont pas servis depuis la meme origine que le microservice.
     */
    @Bean
    public CorsConfigurationSource sourceCors() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
