package sn.ipm.userservice.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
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
 * Verifie les regles du portefeuille electronique : ce sont celles que le
 * Payment Service et le Transport Service doivent savoir interpreter.
 *
 * <p>Chaque code HTTP teste ici correspond a une decision cote appelant :
 * 402 refuse le trajet pour solde insuffisant, 409 le refuse pour carte
 * bloquee, 404 signale un numero de carte inconnu.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("Regles du portefeuille electronique")
class PortefeuilleApiTest {

    /** Carte active de Moussa Diop, creditee de 5000 FCFA par le jeu de donnees. */
    private static final String CARTE_ACTIVE = "IPM202600000001";

    /** Carte bloquee d'Ibrahima Fall, creditee de 800 FCFA. */
    private static final String CARTE_BLOQUEE = "IPM202600000003";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String jetonAdmin;

    @BeforeEach
    void seConnecterEnAdministrateur() throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "admin@ipm.sn", "password": "Admin123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        jetonAdmin = objectMapper.readTree(reponse).path("token").asText();
    }

    @Test
    @DisplayName("Un debit superieur au solde est refuse (402) et le solde reste inchange")
    void soldeInsuffisant() throws Exception {
        mockMvc.perform(operation(CARTE_ACTIVE, "debit", 999_999, "TEST-TRIP-SOLDE"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.title").value("Solde insuffisant"));

        // Le solde d'origine est intact : aucun mouvement partiel n'a ete applique.
        mockMvc.perform(get("/api/cards/{numero}", CARTE_ACTIVE)
                        .header("Authorization", "Bearer " + jetonAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(5000.00));
    }

    @Test
    @DisplayName("Un debit sur une carte bloquee est refuse (409)")
    void carteBloquee() throws Exception {
        mockMvc.perform(operation(CARTE_BLOQUEE, "debit", 100, "TEST-TRIP-BLOQUEE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflit"));
    }

    @Test
    @DisplayName("Une recharge sur une carte bloquee est refusee (409)")
    void rechargeCarteBloquee() throws Exception {
        mockMvc.perform(operation(CARTE_BLOQUEE, "credit", 100, "TEST-WAVE-BLOQUEE"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Un numero de carte inconnu renvoie 404")
    void carteInconnue() throws Exception {
        mockMvc.perform(operation("IPM000000000000", "debit", 100, "TEST-TRIP-INCONNUE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Ressource introuvable"));
    }

    @Test
    @DisplayName("Rejouer un debit avec la meme reference ne debite pas une seconde fois")
    void idempotenceDuDebit() throws Exception {
        mockMvc.perform(operation(CARTE_ACTIVE, "debit", 1000, "TEST-TRIP-IDEMPOTENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newBalance").value(4000.00))
                .andExpect(jsonPath("$.alreadyProcessed").value(false));

        // Second appel identique : le Payment Service a rejoue sa requete.
        mockMvc.perform(operation(CARTE_ACTIVE, "debit", 1000, "TEST-TRIP-IDEMPOTENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newBalance").value(4000.00))
                .andExpect(jsonPath("$.alreadyProcessed").value(true));

        mockMvc.perform(get("/api/cards/{numero}", CARTE_ACTIVE)
                        .header("Authorization", "Bearer " + jetonAdmin))
                .andExpect(jsonPath("$.balance").value(4000.00));
    }

    @Test
    @DisplayName("Reutiliser une reference sur une autre carte est refuse (409)")
    void referenceReutiliseeSurUneAutreCarte() throws Exception {
        mockMvc.perform(operation(CARTE_ACTIVE, "debit", 100, "TEST-TRIP-PARTAGEE"))
                .andExpect(status().isOk());

        mockMvc.perform(operation("IPM202600000002", "debit", 100, "TEST-TRIP-PARTAGEE"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Un montant nul ou negatif est rejete par la validation (400)")
    void montantInvalide() throws Exception {
        mockMvc.perform(operation(CARTE_ACTIVE, "debit", 0, "TEST-TRIP-ZERO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    @DisplayName("Une reference absente est rejetee par la validation (400)")
    void referenceObligatoire() throws Exception {
        mockMvc.perform(post("/api/cards/{numero}/debit", CARTE_ACTIVE)
                        .header("Authorization", "Bearer " + jetonAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 500}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.reference").exists());
    }

    @Test
    @DisplayName("Bloquer puis debloquer une carte")
    void blocageEtDeblocage() throws Exception {
        mockMvc.perform(changerStatut(CARTE_ACTIVE, "BLOCKED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));

        // La carte etant bloquee, le trajet est desormais refuse.
        mockMvc.perform(operation(CARTE_ACTIVE, "debit", 100, "TEST-TRIP-APRES-BLOCAGE"))
                .andExpect(status().isConflict());

        mockMvc.perform(changerStatut(CARTE_ACTIVE, "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    // -----------------------------------------------------------------

    private org.springframework.test.web.servlet.RequestBuilder operation(String numeroCarte,
                                                                          String sens,
                                                                          int montant,
                                                                          String reference) {
        return post("/api/cards/{numero}/" + sens, numeroCarte)
                .header("Authorization", "Bearer " + jetonAdmin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"amount": %d, "reference": "%s"}
                        """.formatted(montant, reference));
    }

    private org.springframework.test.web.servlet.RequestBuilder changerStatut(String numeroCarte,
                                                                              String statut) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .patch("/api/cards/{numero}/status", numeroCarte)
                .header("Authorization", "Bearer " + jetonAdmin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status": "%s"}
                        """.formatted(statut));
    }
}
