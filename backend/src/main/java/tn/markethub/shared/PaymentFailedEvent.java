package tn.markethub.shared;

import java.util.UUID;

public record PaymentFailedEvent(
        UUID paymentId,
        PaymentKind kind,
        UUID referenceId,
        PaymentFailureReason reason
) {
}

