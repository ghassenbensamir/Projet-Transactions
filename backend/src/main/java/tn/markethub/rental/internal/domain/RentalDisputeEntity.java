package tn.markethub.rental.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rental_dispute")
public class RentalDisputeEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "rental_id", nullable = false)
    private UUID rentalId;

    @Column(name = "opened_by", nullable = false)
    private UUID openedBy;

    @Column(name = "reason", columnDefinition = "text")
    private String reason;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "resolution", length = 20)
    private String resolution;

    @Column(name = "capture_cents")
    private Long captureCents;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RentalDisputeEntity() {
    }

    public RentalDisputeEntity(UUID id, UUID rentalId, UUID openedBy, String reason) {
        this.id = id;
        this.rentalId = rentalId;
        this.openedBy = openedBy;
        this.reason = reason;
        this.status = "OPEN";
    }

    public UUID getId() {
        return id;
    }

    public UUID getRentalId() {
        return rentalId;
    }

    public UUID getOpenedBy() {
        return openedBy;
    }

    public String getReason() {
        return reason;
    }

    public String getStatus() {
        return status;
    }

    public String getResolution() {
        return resolution;
    }

    public Long getCaptureCents() {
        return captureCents;
    }

    public UUID getResolvedBy() {
        return resolvedBy;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void resolve(String resolution, Long captureCents, UUID resolvedBy, Instant resolvedAt) {
        this.resolution = resolution;
        this.captureCents = captureCents;
        this.resolvedBy = resolvedBy;
        this.resolvedAt = resolvedAt;
        this.status = "RESOLVED";
    }
}

