package sn.ipm.userservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.ipm.userservice.domain.Card;
import sn.ipm.userservice.domain.CardStatus;
import sn.ipm.userservice.domain.CardTransaction;
import sn.ipm.userservice.domain.Role;
import sn.ipm.userservice.domain.TransactionType;
import sn.ipm.userservice.domain.User;
import sn.ipm.userservice.dto.CardResponse;
import sn.ipm.userservice.dto.PageResponse;
import sn.ipm.userservice.dto.TransactionResponse;
import sn.ipm.userservice.dto.WalletOperationRequest;
import sn.ipm.userservice.dto.WalletOperationResponse;
import sn.ipm.userservice.exception.ApiException;
import sn.ipm.userservice.repository.CardRepository;
import sn.ipm.userservice.repository.CardTransactionRepository;
import sn.ipm.userservice.security.JwtPrincipal;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Year;
import java.util.List;

/**
 * Cartes de transport et portefeuille electronique.
 *
 * <p>Ce service porte le solde des cartes, qui est la donnee la plus sensible
 * de la plateforme : c'est ici que se joue la coherence entre les trois
 * microservices.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CardService {

    private static final String PREFIXE_CARTE = "IPM";
    private static final int TENTATIVES_MAX_GENERATION = 5;

    /**
     * Generateur cryptographique : un numero de carte previsible permettrait de
     * fabriquer le QR code d'un autre passager.
     */
    private final SecureRandom aleatoire = new SecureRandom();

    private final CardRepository cartes;
    private final CardTransactionRepository mouvements;

    // -----------------------------------------------------------------
    // Creation
    // -----------------------------------------------------------------

    /**
     * Genere la carte virtuelle d'un utilisateur, avec un solde initial nul.
     * Appele automatiquement a la creation d'un passager.
     */
    @Transactional
    public Card genererPour(User proprietaire) {
        Card carte = Card.builder()
                .cardNumber(genererNumeroUnique())
                .user(proprietaire)
                .balance(BigDecimal.ZERO)
                .status(CardStatus.ACTIVE)
                .build();

        carte = cartes.save(carte);
        log.info("Carte {} generee pour l'utilisateur {}", carte.getCardNumber(), proprietaire.getId());
        return carte;
    }

    // -----------------------------------------------------------------
    // Consultation
    // -----------------------------------------------------------------

    public List<CardResponse> cartesDe(Long idUtilisateur) {
        return cartes.findByUserIdOrderByCreatedAtDesc(idUtilisateur).stream()
                .map(CardResponse::depuis)
                .toList();
    }

    public CardResponse consulter(String numeroCarte, JwtPrincipal demandeur) {
        Card carte = chercher(numeroCarte);
        verifierAcces(carte, demandeur);
        return CardResponse.depuis(carte);
    }

    public PageResponse<TransactionResponse> historique(String numeroCarte,
                                                        JwtPrincipal demandeur,
                                                        Pageable pagination) {
        Card carte = chercher(numeroCarte);
        verifierAcces(carte, demandeur);

        Page<CardTransaction> page = mouvements.findByCardIdOrderByCreatedAtDesc(carte.getId(), pagination);
        return PageResponse.depuis(page, TransactionResponse::depuis);
    }

    // -----------------------------------------------------------------
    // Portefeuille : credit et debit
    // -----------------------------------------------------------------

    /**
     * Approvisionne une carte. Appele par le Payment Service a l'issue d'une
     * recharge Wave.
     */
    @Transactional
    public WalletOperationResponse crediter(String numeroCarte, WalletOperationRequest demande) {

        CardTransaction dejaTraite = rechercherOperationDejaTraitee(numeroCarte, demande);
        if (dejaTraite != null) {
            return WalletOperationResponse.depuis(dejaTraite, true);
        }

        Card carte = chercherPourMiseAJour(numeroCarte);

        if (!carte.estActive()) {
            throw ApiException.conflit(
                    "La carte %s est bloquee : elle ne peut pas etre rechargee.".formatted(numeroCarte));
        }

        carte.setBalance(carte.getBalance().add(demande.amount()));

        CardTransaction mouvement = enregistrer(carte, TransactionType.CREDIT, demande,
                "Recharge du portefeuille");

        log.info("Carte {} creditee de {} - nouveau solde {} (reference {})",
                numeroCarte, demande.amount(), carte.getBalance(), demande.reference());

        return WalletOperationResponse.depuis(mouvement, false);
    }

    /**
     * Debite une carte. Appele par le Payment Service lorsque le Transport
     * Service valide un passager.
     *
     * <p>C'est l'operation la plus sensible de la plateforme : elle verifie
     * l'etat de la carte, la suffisance du solde, et se protege contre les
     * appels concurrents comme contre les rejeux.</p>
     */
    @Transactional
    public WalletOperationResponse debiter(String numeroCarte, WalletOperationRequest demande) {

        CardTransaction dejaTraite = rechercherOperationDejaTraitee(numeroCarte, demande);
        if (dejaTraite != null) {
            return WalletOperationResponse.depuis(dejaTraite, true);
        }

        Card carte = chercherPourMiseAJour(numeroCarte);

        if (!carte.estActive()) {
            throw ApiException.conflit(
                    "La carte %s est bloquee : le trajet ne peut pas etre paye.".formatted(numeroCarte));
        }

        if (!carte.soldeSuffisantPour(demande.amount())) {
            log.info("Debit refuse sur la carte {} : solde {} insuffisant pour {}",
                    numeroCarte, carte.getBalance(), demande.amount());
            throw ApiException.soldeInsuffisant(
                    "Solde insuffisant : la carte %s dispose de %s FCFA, le trajet coute %s FCFA."
                            .formatted(numeroCarte, carte.getBalance(), demande.amount()));
        }

        carte.setBalance(carte.getBalance().subtract(demande.amount()));

        CardTransaction mouvement = enregistrer(carte, TransactionType.DEBIT, demande,
                "Paiement d'un trajet");

        log.info("Carte {} debitee de {} - nouveau solde {} (reference {})",
                numeroCarte, demande.amount(), carte.getBalance(), demande.reference());

        return WalletOperationResponse.depuis(mouvement, false);
    }

    @Transactional
    public CardResponse changerStatut(String numeroCarte, CardStatus nouveauStatut) {
        Card carte = chercher(numeroCarte);

        if (carte.getStatus() == nouveauStatut) {
            throw ApiException.conflit(
                    "La carte %s est deja dans l'etat %s.".formatted(numeroCarte, nouveauStatut));
        }

        carte.setStatus(nouveauStatut);
        log.info("Carte {} passee a l'etat {}", numeroCarte, nouveauStatut);
        return CardResponse.depuis(carte);
    }

    // -----------------------------------------------------------------
    // Methodes internes
    // -----------------------------------------------------------------

    /**
     * Detecte le rejeu d'une operation deja appliquee.
     *
     * <p>Un reseau instable peut conduire le Payment Service a repeter le meme
     * appel. La reference etant unique en base, la seconde tentative renvoie
     * simplement le resultat de la premiere au lieu de debiter deux fois.</p>
     */
    private CardTransaction rechercherOperationDejaTraitee(String numeroCarte,
                                                           WalletOperationRequest demande) {
        return mouvements.findByReference(demande.reference())
                .map(existant -> {
                    if (!existant.getCard().getCardNumber().equals(numeroCarte)) {
                        throw ApiException.conflit(
                                "La reference %s a deja ete utilisee pour une autre carte."
                                        .formatted(demande.reference()));
                    }
                    log.info("Operation {} deja traitee : aucun nouveau mouvement applique",
                            demande.reference());
                    return existant;
                })
                .orElse(null);
    }

    private CardTransaction enregistrer(Card carte,
                                        TransactionType type,
                                        WalletOperationRequest demande,
                                        String libelleParDefaut) {

        String libelle = (demande.label() == null || demande.label().isBlank())
                ? libelleParDefaut
                : demande.label().trim();

        return mouvements.save(CardTransaction.builder()
                .card(carte)
                .type(type)
                .amount(demande.amount())
                .balanceAfter(carte.getBalance())
                .reference(demande.reference().trim())
                .label(libelle)
                .build());
    }

    private Card chercher(String numeroCarte) {
        return cartes.findByCardNumber(numeroCarte)
                .orElseThrow(() -> ApiException.introuvable(
                        "Aucune carte ne porte le numero %s.".formatted(numeroCarte)));
    }

    private Card chercherPourMiseAJour(String numeroCarte) {
        return cartes.findByCardNumberForUpdate(numeroCarte)
                .orElseThrow(() -> ApiException.introuvable(
                        "Aucune carte ne porte le numero %s.".formatted(numeroCarte)));
    }

    /**
     * Un passager n'accede qu'a ses propres cartes ; un administrateur accede
     * a toutes.
     */
    private void verifierAcces(Card carte, JwtPrincipal demandeur) {
        if (demandeur.role() == Role.ADMIN) {
            return;
        }
        if (!carte.getUser().getId().equals(demandeur.userId())) {
            throw ApiException.interdit("Cette carte ne vous appartient pas.");
        }
    }

    /**
     * Produit un numero de la forme IPM + annee + 8 chiffres, en verifiant son
     * unicite. La contrainte d'unicite en base reste le garde-fou final.
     */
    private String genererNumeroUnique() {
        for (int tentative = 0; tentative < TENTATIVES_MAX_GENERATION; tentative++) {
            String numero = PREFIXE_CARTE + Year.now().getValue()
                    + "%08d".formatted(aleatoire.nextInt(100_000_000));
            if (!cartes.existsByCardNumber(numero)) {
                return numero;
            }
        }
        throw new IllegalStateException(
                "Impossible de generer un numero de carte unique apres plusieurs tentatives.");
    }
}
