package sn.ipm.userservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Carte de transport virtuelle et portefeuille electronique associe.
 *
 * <p>Le solde porte par cette entite est la <strong>source de verite unique</strong>
 * de la plateforme. Le Payment Service le fait evoluer en appelant les API de
 * credit et de debit du User Service ; il ne le duplique pas de son cote.</p>
 */
@Entity
@Table(name = "cards")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant presente par le passager lors de la validation (QR code ou NFC). */
    @Column(name = "card_number", nullable = false, length = 16, unique = true)
    private String cardNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "balance", nullable = false, precision = 12, scale = 2)
    private BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CardStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void avantCreation() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (balance == null) {
            balance = BigDecimal.ZERO;
        }
        if (status == null) {
            status = CardStatus.ACTIVE;
        }
    }

    public boolean estActive() {
        return status == CardStatus.ACTIVE;
    }

    /** Verifie que la carte peut supporter le montant demande. */
    public boolean soldeSuffisantPour(BigDecimal montant) {
        return balance.compareTo(montant) >= 0;
    }
}
