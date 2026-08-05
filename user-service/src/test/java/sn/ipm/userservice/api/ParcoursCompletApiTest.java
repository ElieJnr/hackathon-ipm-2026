package sn.ipm.userservice.api;

import com.fasterxml.jackson.databind.JsonNode;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Deroule le scenario complet decrit dans le cahier des charges, de la creation
 * de l'utilisateur jusqu'a l'enregistrement du trajet.
 *
 * <p>Les etapes 5, 6 et 9 (validation du passager, appel au Payment Service,
 * enregistrement du trajet) appartiennent aux groupes 2 et 3 : ce test verifie
 * la part qui incombe au User Service, c'est-a-dire la carte, le solde, le
 * debit et l'historique.</p>
 *
 * <p>La classe est annotee {@code @Transactional} : chaque test est annule a la
 * fin, la base de test retrouve donc toujours son etat initial et les tests
 * peuvent etre rejoues indefiniment.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("Parcours complet de la plateforme")
class ParcoursCompletApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Creation de l'utilisateur, carte virtuelle, recharge, debit, puis historique")
    void parcoursDeBoutEnBout() throws Exception {

        // --- Etape 0 : l'administrateur se connecte -----------------------
        String jetonAdmin = seConnecter("admin@ipm.sn", "Admin123!");
        assertThat(jetonAdmin).isNotBlank();

        // --- Etapes 1 et 2 : creation de l'utilisateur et de sa carte -----
        String reponseCreation = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + jetonAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Fatou",
                                  "lastName": "Sarr",
                                  "email": "fatou.sarr.test@ipm.sn",
                                  "phone": "+221771234567",
                                  "password": "Passer123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value("fatou.sarr.test@ipm.sn"))
                .andExpect(jsonPath("$.user.role").value("PASSENGER"))
                // La carte est generee automatiquement, avec un solde nul.
                .andExpect(jsonPath("$.card.cardNumber").isNotEmpty())
                .andExpect(jsonPath("$.card.balance").value(0))
                .andExpect(jsonPath("$.card.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        String numeroCarte = lire(reponseCreation).path("card").path("cardNumber").asText();

        // --- Etape 3 : recharge du portefeuille via le Payment Service ----
        mockMvc.perform(post("/api/cards/{numero}/credit", numeroCarte)
                        .header("Authorization", "Bearer " + jetonAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 5000,
                                  "reference": "TEST-WAVE-0001",
                                  "label": "Recharge Wave (simulation)"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("CREDIT"))
                .andExpect(jsonPath("$.newBalance").value(5000.00))
                .andExpect(jsonPath("$.alreadyProcessed").value(false));

        // --- Etapes 7 et 8 : verification du solde puis debit du trajet ---
        mockMvc.perform(post("/api/cards/{numero}/debit", numeroCarte)
                        .header("Authorization", "Bearer " + jetonAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 2000,
                                  "reference": "TEST-TRIP-0001",
                                  "label": "Trajet ligne 1 - Dakar / Guediawaye"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("DEBIT"))
                .andExpect(jsonPath("$.newBalance").value(3000.00));

        // --- Etape 9 : le mouvement est trace dans l'historique -----------
        mockMvc.perform(get("/api/cards/{numero}/transactions", numeroCarte)
                        .header("Authorization", "Bearer " + jetonAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].type").value("DEBIT"))
                .andExpect(jsonPath("$.content[0].balanceAfter").value(3000.00))
                .andExpect(jsonPath("$.content[1].type").value("CREDIT"));

        // --- Le passager retrouve sa carte et son solde -------------------
        String jetonPassager = seConnecter("fatou.sarr.test@ipm.sn", "Passer123!");

        mockMvc.perform(get("/api/cards/me")
                        .header("Authorization", "Bearer " + jetonPassager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cardNumber").value(numeroCarte))
                .andExpect(jsonPath("$[0].balance").value(3000.00));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + jetonPassager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("fatou.sarr.test@ipm.sn"));
    }

    // -----------------------------------------------------------------
    // Utilitaires
    // -----------------------------------------------------------------

    private String seConnecter(String email, String motDePasse) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, motDePasse)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return lire(reponse).path("token").asText();
    }

    private JsonNode lire(String json) throws Exception {
        return objectMapper.readTree(json);
    }
}
