package tn.markethub.shared;

import java.util.UUID;

public record OrderCompletedEvent(
        UUID orderId,
        UUID buyerId,
        UUID sellerId,
        UUID productId
) {
}

