package sn.ipm.userservice.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import sn.ipm.userservice.domain.Card;
import sn.ipm.userservice.domain.CardStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CardRepository extends JpaRepository<Card, Long> {

    Optional<Card> findByCardNumber(String cardNumber);

    List<Card> findByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByCardNumber(String cardNumber);

    long countByStatus(CardStatus status);

    /**
     * Charge une carte en posant un verrou d'ecriture sur la ligne
     * (SELECT ... FOR UPDATE).
     *
     * <p>Indispensable pour les operations de credit et de debit : si deux
     * validations concernant la meme carte arrivent simultanement, la seconde
     * attend la fin de la premiere. Sans ce verrou, les deux transactions
     * liraient le meme solde de depart et l'un des deux mouvements serait
     * perdu.</p>
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Card c where c.cardNumber = :cardNumber")
    Optional<Card> findByCardNumberForUpdate(String cardNumber);

    @Query("select coalesce(sum(c.balance), 0) from Card c")
    BigDecimal sumAllBalances();
}
