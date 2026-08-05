package sn.ipm.userservice;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Verifie que le contexte Spring demarre completement.
 *
 * <p>Ce test valide au passage que les migrations Flyway s'appliquent et que
 * les entites JPA correspondent exactement aux tables SQL : la configuration
 * {@code ddl-auto: validate} fait echouer le demarrage a la moindre
 * divergence entre le modele Java et le schema de la base.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class UserServiceApplicationTests {

	@Test
	@DisplayName("Le contexte demarre et le schema SQL est coherent avec les entites JPA")
	void leContexteDemarre() {
		// L'absence d'exception au demarrage constitue l'assertion.
	}

}
