package tn.markethub.shared;

import java.util.UUID;

public record OrderExpiredEvent(UUID orderId) {
}

