package tn.markethub.payment.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entry")
public class LedgerEntryEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(name = "account", nullable = false, length = 100)
    private String account;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(name = "reason", nullable = false, length = 100)
    private String reason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected LedgerEntryEntity() {
    }

    public LedgerEntryEntity(UUID id, UUID paymentId, String account, long amountCents, String reason) {
        this.id = id;
        this.paymentId = paymentId;
        this.account = account;
        this.amountCents = amountCents;
        this.reason = reason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public String getAccount() {
        return account;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public String getReason() {
        return reason;
    }
}

