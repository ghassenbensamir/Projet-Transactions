package tn.markethub.shared;

import java.util.UUID;

public record OrderCancelledEvent(UUID orderId) {
}
