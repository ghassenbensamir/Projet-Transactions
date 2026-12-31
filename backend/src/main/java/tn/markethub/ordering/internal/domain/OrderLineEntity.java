package tn.markethub.ordering.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_line")
public class OrderLineEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "shop_id", nullable = false)
    private UUID shopId;

    @Column(name = "seller_id", nullable = false)
    private UUID sellerId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "unit_price_cents", nullable = false)
    private long unitPriceCents;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "commission_cents", nullable = false)
    private long commissionCents;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected OrderLineEntity() {
    }

    public OrderLineEntity(UUID id, UUID orderId, UUID productId, UUID shopId, UUID sellerId,
                           String title, long unitPriceCents, int quantity, long commissionCents) {
        this.id = id;
        this.orderId = orderId;
        this.productId = productId;
        this.shopId = shopId;
        this.sellerId = sellerId;
        this.title = title;
        this.unitPriceCents = unitPriceCents;
        this.quantity = quantity;
        this.commissionCents = commissionCents;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getProductId() {
        return productId;
    }

    public UUID getShopId() {
        return shopId;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public String getTitle() {
        return title;
    }

    public long getUnitPriceCents() {
        return unitPriceCents;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getCommissionCents() {
        return commissionCents;
    }

    public long lineTotalCents() {
        return unitPriceCents * quantity;
    }
}

