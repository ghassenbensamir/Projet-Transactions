package tn.markethub.ordering.internal.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OrderModels {

    private OrderModels() {
    }

    public record CartLineView(
            UUID id,
            UUID productId,
            UUID shopId,
            UUID sellerId,
            String title,
            long unitPriceCents,
            int quantity,
            long lineTotalCents,
            int availableStock,
            String imageUrl
    ) {
    }

    public record CartView(List<CartLineView> items, long totalCents) {
    }

    public record OrderLineView(
            UUID id,
            UUID productId,
            UUID shopId,
            UUID sellerId,
            String title,
            long unitPriceCents,
            int quantity,
            long lineTotalCents,
            long commissionCents
    ) {
    }

    public record OrderView(
            UUID id,
            UUID buyerId,
            String status,
            long totalCents,
            long commissionCents,
            Instant termsAcceptedAt,
            Instant createdAt,
            List<OrderLineView> lines
    ) {
    }

    public record CreateOrderResult(
            UUID orderId,
            String status,
            long totalCents,
            long commissionCents,
            String checkoutUrl
    ) {
    }
}

