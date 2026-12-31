package tn.markethub.ordering.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_order")
public class CustomerOrderEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "buyer_id", nullable = false)
    private UUID buyerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private OrderStatus status;

    @Column(name = "total_cents", nullable = false)
    private long totalCents;

    @Column(name = "commission_cents", nullable = false)
    private long commissionCents;

    @Column(name = "terms_version_id", nullable = false)
    private UUID termsVersionId;

    @Column(name = "terms_accepted_at", nullable = false)
    private Instant termsAcceptedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CustomerOrderEntity() {
    }

    public CustomerOrderEntity(UUID id, UUID buyerId, OrderStatus status, long totalCents,
                               long commissionCents, UUID termsVersionId, Instant termsAcceptedAt) {
        this.id = id;
        this.buyerId = buyerId;
        this.status = status;
        this.totalCents = totalCents;
        this.commissionCents = commissionCents;
        this.termsVersionId = termsVersionId;
        this.termsAcceptedAt = termsAcceptedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBuyerId() {
        return buyerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public long getTotalCents() {
        return totalCents;
    }

    public void setTotalCents(long totalCents) {
        this.totalCents = totalCents;
    }

    public long getCommissionCents() {
        return commissionCents;
    }

    public void setCommissionCents(long commissionCents) {
        this.commissionCents = commissionCents;
    }

    public UUID getTermsVersionId() {
        return termsVersionId;
    }

    public Instant getTermsAcceptedAt() {
        return termsAcceptedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

