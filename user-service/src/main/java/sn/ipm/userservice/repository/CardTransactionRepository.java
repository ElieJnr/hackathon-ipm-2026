package sn.ipm.userservice.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import sn.ipm.userservice.domain.CardTransaction;
import sn.ipm.userservice.domain.TransactionType;

import java.math.BigDecimal;
import java.util.Optional;

public interface CardTransactionRepository extends JpaRepository<CardTransaction, Long> {

    Page<CardTransaction> findByCardIdOrderByCreatedAtDesc(Long cardId, Pageable pageable);

    /** Sert a detecter le rejeu d'une operation deja traitee (idempotence). */
    Optional<CardTransaction> findByReference(String reference);

    long countByType(TransactionType type);

    @Query("select coalesce(sum(t.amount), 0) from CardTransaction t where t.type = :type")
    BigDecimal sumAmountByType(TransactionType type);
}
