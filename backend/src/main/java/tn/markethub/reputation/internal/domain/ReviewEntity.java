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
@Table(name = "review")
public class ReviewEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(name = "target_user_id", nullable = false)
    private UUID targetUserId;

    @Column(name = "order_id")
    private UUID orderId;

    @Column(name = "rental_id")
    private UUID rentalId;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "rental_item_id")
    private UUID rentalItemId;

    @Column(name = "rating", nullable = false)
    private int rating;

    @Column(name = "comment", columnDefinition = "text")
    private String comment;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ReviewEntity() {
    }

    public ReviewEntity(UUID id, UUID authorId, UUID targetUserId, UUID orderId, UUID rentalId,
                        UUID productId, UUID rentalItemId, int rating, String comment) {
        this.id = id;
        this.authorId = authorId;
        this.targetUserId = targetUserId;
        this.orderId = orderId;
        this.rentalId = rentalId;
        this.productId = productId;
        this.rentalItemId = rentalItemId;
        this.rating = rating;
        this.comment = comment;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAuthorId() {
        return authorId;
    }

    public UUID getTargetUserId() {
        return targetUserId;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getRentalId() {
        return rentalId;
    }

    public UUID getProductId() {
        return productId;
    }

    public UUID getRentalItemId() {
        return rentalItemId;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

