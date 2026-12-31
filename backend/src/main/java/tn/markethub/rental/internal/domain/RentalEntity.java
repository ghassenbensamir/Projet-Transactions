package tn.markethub.rental.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "rental")
public class RentalEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "renter_id", nullable = false)
    private UUID renterId;

    @Column(name = "lender_id", nullable = false)
    private UUID lenderId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private RentalStatus status;

    @Column(name = "rent_cents", nullable = false)
    private long rentCents;

    @Column(name = "deposit_cents", nullable = false)
    private long depositCents;

    @Column(name = "platform_fee_cents", nullable = false)
    private long platformFeeCents;

    @Column(name = "commission_cents", nullable = false)
    private long commissionCents;

    @Enumerated(EnumType.STRING)
    @Column(name = "deposit_status", nullable = false, length = 20)
    private DepositStatus depositStatus;

    @Column(name = "rent_payment_id")
    private UUID rentPaymentId;

    @Column(name = "deposit_payment_id")
    private UUID depositPaymentId;

    @Column(name = "deposit_checkout_url", length = 1000)
    private String depositCheckoutUrl;

    @Column(name = "contract_id")
    private UUID contractId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RentalEntity() {
    }

    public RentalEntity(UUID id, UUID itemId, UUID renterId, UUID lenderId,
                        LocalDate startDate, LocalDate endDate, RentalStatus status,
                        long rentCents, long depositCents, long platformFeeCents, long commissionCents,
                        DepositStatus depositStatus) {
        this.id = id;
        this.itemId = itemId;
        this.renterId = renterId;
        this.lenderId = lenderId;
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = status;
        this.rentCents = rentCents;
        this.depositCents = depositCents;
        this.platformFeeCents = platformFeeCents;
        this.commissionCents = commissionCents;
        this.depositStatus = depositStatus;
    }

    public UUID getId() {
        return id;
    }

    public UUID getItemId() {
        return itemId;
    }

    public UUID getRenterId() {
        return renterId;
    }

    public UUID getLenderId() {
        return lenderId;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public RentalStatus getStatus() {
        return status;
    }

    public void setStatus(RentalStatus status) {
        this.status = status;
    }

    public long getRentCents() {
        return rentCents;
    }

    public long getDepositCents() {
        return depositCents;
    }

    public long getPlatformFeeCents() {
        return platformFeeCents;
    }

    public long getCommissionCents() {
        return commissionCents;
    }

    public DepositStatus getDepositStatus() {
        return depositStatus;
    }

    public void setDepositStatus(DepositStatus depositStatus) {
        this.depositStatus = depositStatus;
    }

    public UUID getRentPaymentId() {
        return rentPaymentId;
    }

    public void setRentPaymentId(UUID rentPaymentId) {
        this.rentPaymentId = rentPaymentId;
    }

    public UUID getDepositPaymentId() {
        return depositPaymentId;
    }

    public void setDepositPaymentId(UUID depositPaymentId) {
        this.depositPaymentId = depositPaymentId;
    }

    public String getDepositCheckoutUrl() {
        return depositCheckoutUrl;
    }

    public void setDepositCheckoutUrl(String depositCheckoutUrl) {
        this.depositCheckoutUrl = depositCheckoutUrl;
    }

    public UUID getContractId() {
        return contractId;
    }

    public void setContractId(UUID contractId) {
        this.contractId = contractId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
