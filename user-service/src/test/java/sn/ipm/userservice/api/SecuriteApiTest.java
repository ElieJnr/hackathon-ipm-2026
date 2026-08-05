package sn.ipm.userservice.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifie le controle d'acces : authentification, roles et cloisonnement des
 * donnees entre passagers.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("Securite de l'API")
class SecuriteApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Une requete sans jeton est refusee (401)")
    void sansJeton() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Authentification requise"));
    }

    @Test
    @DisplayName("Un jeton dont la signature est invalide est refuse (401)")
    void jetonInvalide() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.faux.signature"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Jeton invalide"));
    }

    @Test
    @DisplayName("Un mot de passe incorrect est refuse sans reveler si le compte existe (401)")
    void motDePasseIncorrect() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "admin@ipm.sn", "password": "MauvaisMotDePasse"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Adresse electronique ou mot de passe incorrect."));
    }

    @Test
    @DisplayName("Un compte inexistant renvoie exactement le meme message qu'un mot de passe faux")
    void compteInexistant() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "inconnu@ipm.sn", "password": "MauvaisMotDePasse"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Adresse electronique ou mot de passe incorrect."));
    }

    @Test
    @DisplayName("Un passager ne peut pas administrer les utilisateurs (403)")
    void passagerNonAdministrateur() throws Exception {
        String jeton = seConnecter("moussa.diop@ipm.sn", "Passer123!");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + jeton))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acces refuse"));
    }

    @Test
    @DisplayName("Un passager ne peut pas debiter une carte (403)")
    void passagerNePeutPasDebiter() throws Exception {
        String jeton = seConnecter("moussa.diop@ipm.sn", "Passer123!");

        mockMvc.perform(post("/api/cards/{numero}/debit", "IPM202600000001")
                        .header("Authorization", "Bearer " + jeton)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 10, "reference": "TENTATIVE-FRAUDE"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Un passager ne peut pas consulter la carte d'un autre passager (403)")
    void cloisonnementEntrePassagers() throws Exception {
        String jeton = seConnecter("moussa.diop@ipm.sn", "Passer123!");

        // IPM202600000002 appartient a Awa Ndiaye.
        mockMvc.perform(get("/api/cards/{numero}", "IPM202600000002")
                        .header("Authorization", "Bearer " + jeton))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Cette carte ne vous appartient pas."));
    }

    @Test
    @DisplayName("Un administrateur accede a toutes les cartes (200)")
    void administrateurAccedeATout() throws Exception {
        String jeton = seConnecter("admin@ipm.sn", "Admin123!");

        mockMvc.perform(get("/api/cards/{numero}", "IPM202600000002")
                        .header("Authorization", "Bearer " + jeton))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerName").value("Awa Ndiaye"));
    }

    @Test
    @DisplayName("La documentation Swagger reste accessible sans jeton")
    void documentationPublique() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    private String seConnecter(String email, String motDePasse) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, motDePasse)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(reponse).path("token").asText();
    }
}
