package sn.ipm.userservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.ipm.userservice.domain.Card;
import sn.ipm.userservice.domain.Role;
import sn.ipm.userservice.domain.User;
import sn.ipm.userservice.dto.CardResponse;
import sn.ipm.userservice.dto.CreateUserRequest;
import sn.ipm.userservice.dto.CreateUserResponse;
import sn.ipm.userservice.dto.PageResponse;
import sn.ipm.userservice.dto.UpdateUserRequest;
import sn.ipm.userservice.dto.UserResponse;
import sn.ipm.userservice.exception.ApiException;
import sn.ipm.userservice.repository.UserRepository;

/**
 * Gestion des utilisateurs et de leurs roles.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository utilisateurs;
    private final CardService cardService;
    private final PasswordEncoder encodeurMotDePasse;

    /**
     * Cree un utilisateur et, s'il s'agit d'un passager, sa carte de transport.
     *
     * <p>Les deux operations partagent la meme transaction : si la generation
     * de la carte echoue, l'utilisateur n'est pas cree non plus. Cela evite
     * qu'un passager se retrouve sans moyen de paiement.</p>
     */
    @Transactional
    public CreateUserResponse creer(CreateUserRequest demande) {

        String email = demande.email().trim().toLowerCase();

        if (utilisateurs.existsByEmail(email)) {
            throw ApiException.conflit(
                    "Un utilisateur est deja enregistre avec l'adresse %s.".formatted(email));
        }

        User utilisateur = User.builder()
                .firstName(demande.firstName().trim())
                .lastName(demande.lastName().trim())
                .email(email)
                .phone(demande.phone())
                .password(encodeurMotDePasse.encode(demande.password()))
                .role(demande.role() != null ? demande.role() : Role.PASSENGER)
                .active(Boolean.TRUE)
                .build();

        utilisateur = utilisateurs.save(utilisateur);
        log.info("Utilisateur cree : {} (id {}, role {})",
                utilisateur.getEmail(), utilisateur.getId(), utilisateur.getRole());

        // Un administrateur gere la plateforme, il ne voyage pas : aucune carte
        // ne lui est attribuee.
        if (utilisateur.getRole() == Role.ADMIN) {
            return new CreateUserResponse(UserResponse.depuis(utilisateur), null);
        }

        Card carte = cardService.genererPour(utilisateur);
        return new CreateUserResponse(UserResponse.depuis(utilisateur), CardResponse.depuis(carte));
    }

    public PageResponse<UserResponse> lister(Pageable pagination) {
        Page<User> page = utilisateurs.findAll(pagination);
        return PageResponse.depuis(page, UserResponse::depuis);
    }

    public UserResponse parId(Long id) {
        return UserResponse.depuis(chercher(id));
    }

    @Transactional
    public UserResponse modifier(Long id, UpdateUserRequest demande) {

        User utilisateur = chercher(id);

        utilisateur.setFirstName(demande.firstName().trim());
        utilisateur.setLastName(demande.lastName().trim());
        utilisateur.setPhone(demande.phone());

        // Role et activation ne changent que s'ils sont explicitement fournis.
        if (demande.role() != null) {
            utilisateur.setRole(demande.role());
        }
        if (demande.active() != null) {
            utilisateur.setActive(demande.active());
        }

        log.info("Utilisateur {} modifie", id);
        return UserResponse.depuis(utilisateur);
    }

    /**
     * Desactive un utilisateur.
     *
     * <p>La suppression est logique : les cartes et l'historique des trajets
     * conservent une reference vers l'utilisateur, et le Transport Service
     * comme le Payment Service peuvent avoir enregistre son identifiant. Une
     * suppression physique rendrait ces donnees incoherentes.</p>
     */
    @Transactional
    public void desactiver(Long id) {
        User utilisateur = chercher(id);
        if (Boolean.FALSE.equals(utilisateur.getActive())) {
            throw ApiException.conflit("Cet utilisateur est deja desactive.");
        }
        utilisateur.setActive(Boolean.FALSE);
        log.info("Utilisateur {} desactive", id);
    }

    private User chercher(Long id) {
        return utilisateurs.findById(id)
                .orElseThrow(() -> ApiException.introuvable(
                        "Aucun utilisateur ne porte l'identifiant %d.".formatted(id)));
    }
}
