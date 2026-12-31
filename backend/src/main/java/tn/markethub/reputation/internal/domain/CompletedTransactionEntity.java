package tn.markethub.reputation.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "completed_transaction")
public class CompletedTransactionEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "kind", nullable = false, length = 20)
    private String kind;

    @Column(name = "reference_id", nullable = false)
    private UUID referenceId;

    @Column(name = "actor_a_id", nullable = false)
    private UUID actorAId;

    @Column(name = "actor_b_id", nullable = false)
    private UUID actorBId;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "rental_item_id")
    private UUID rentalItemId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CompletedTransactionEntity() {
    }

    public CompletedTransactionEntity(UUID id, String kind, UUID referenceId, UUID actorAId,
                                      UUID actorBId, UUID productId, UUID rentalItemId) {
        this.id = id;
        this.kind = kind;
        this.referenceId = referenceId;
        this.actorAId = actorAId;
        this.actorBId = actorBId;
        this.productId = productId;
        this.rentalItemId = rentalItemId;
    }

    public UUID getId() {
        return id;
    }

    public String getKind() {
        return kind;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public UUID getActorAId() {
        return actorAId;
    }

    public UUID getActorBId() {
        return actorBId;
    }

    public UUID getProductId() {
        return productId;
    }

    public UUID getRentalItemId() {
        return rentalItemId;
    }
}

