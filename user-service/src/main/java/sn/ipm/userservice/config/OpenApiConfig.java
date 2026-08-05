package sn.ipm.userservice.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Documentation des API (livrable du cahier des charges).
 *
 * <p>Swagger UI est accessible sur <code>http://localhost:8081/swagger-ui.html</code>
 * et sert egalement de console pour la demonstration devant le jury.</p>
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI documentationUserService() {

        final String schemaJwt = "bearerAuth";

        return new OpenAPI()
                .info(new Info()
                        .title("IPM 2026 - User Service (Groupe 1)")
                        .version("1.0.0")
                        .description("""
                                Microservice de gestion des utilisateurs, des cartes de transport et du
                                portefeuille electronique de la plateforme de transport intelligent.

                                **Detenteur du solde** : ce service est la source de verite unique du solde
                                des cartes. Le Payment Service le fait evoluer via les operations de credit
                                et de debit exposees ci-dessous.

                                **Authentification** : appeler d'abord `POST /api/auth/login`, copier le
                                jeton retourne, puis cliquer sur le bouton **Authorize** en haut a droite.

                                Comptes de demonstration :
                                - `admin@ipm.sn` / `Admin123!` (administrateur)
                                - `moussa.diop@ipm.sn` / `Passer123!` (passager)
                                """)
                        .contact(new Contact()
                                .name("Groupe 1 - Hackathon Academique IPM 2026")))

                .servers(List.of(
                        new Server().url("http://localhost:8081").description("Environnement local")))

                .components(new Components().addSecuritySchemes(schemaJwt,
                        new SecurityScheme()
                                .name(schemaJwt)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Jeton obtenu via POST /api/auth/login")))

                .addSecurityItem(new SecurityRequirement().addList(schemaJwt));
    }
}
