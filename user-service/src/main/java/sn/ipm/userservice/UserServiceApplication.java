package sn.ipm.userservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Hackathon Academique IPM 2026 - Groupe 1.
 *
 * <p>Microservice de gestion des utilisateurs, des cartes de transport et du
 * portefeuille electronique.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class UserServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(UserServiceApplication.class, args);
	}

}
