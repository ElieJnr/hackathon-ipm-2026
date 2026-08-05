package sn.ipm.userservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.ipm.userservice.domain.CardStatus;
import sn.ipm.userservice.domain.Role;
import sn.ipm.userservice.domain.TransactionType;
import sn.ipm.userservice.dto.StatsResponse;
import sn.ipm.userservice.repository.CardRepository;
import sn.ipm.userservice.repository.CardTransactionRepository;
import sn.ipm.userservice.repository.UserRepository;

/**
 * Indicateurs du tableau de bord (fonctionnalite bonus).
 *
 * <p>Les compteurs sont calcules directement en base a chaque appel : le
 * volume de donnees d'une plateforme de demonstration ne justifie ni cache ni
 * table d'agregats.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatsService {

    private final UserRepository utilisateurs;
    private final CardRepository cartes;
    private final CardTransactionRepository mouvements;

    public StatsResponse calculer() {
        return new StatsResponse(
                utilisateurs.count(),
                utilisateurs.countByActiveTrue(),
                utilisateurs.countByRole(Role.ADMIN),
                utilisateurs.countByRole(Role.PASSENGER),

                cartes.count(),
                cartes.countByStatus(CardStatus.ACTIVE),
                cartes.countByStatus(CardStatus.BLOCKED),
                cartes.sumAllBalances(),

                mouvements.sumAmountByType(TransactionType.CREDIT),
                mouvements.sumAmountByType(TransactionType.DEBIT),
                mouvements.countByType(TransactionType.CREDIT),
                mouvements.countByType(TransactionType.DEBIT));
    }
}
