package tn.markethub.catalog.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rental_item")
public class RentalItemEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "daily_price_cents", nullable = false)
    private long dailyPriceCents;

    @Column(name = "deposit_cents", nullable = false)
    private long depositCents;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "image_url")
    private String imageUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RentalItemEntity() {
    }

    public RentalItemEntity(UUID id, UUID ownerId, UUID categoryId, String title, String description,
                            long dailyPriceCents, long depositCents, String status, String imageUrl) {
        this.id = id;
        this.ownerId = ownerId;
        this.categoryId = categoryId;
        this.title = title;
        this.description = description;
        this.dailyPriceCents = dailyPriceCents;
        this.depositCents = depositCents;
        this.status = status;
        this.imageUrl = imageUrl;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public long getDailyPriceCents() {
        return dailyPriceCents;
    }

    public void setDailyPriceCents(long dailyPriceCents) {
        this.dailyPriceCents = dailyPriceCents;
    }

    public long getDepositCents() {
        return depositCents;
    }

    public void setDepositCents(long depositCents) {
        this.depositCents = depositCents;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

