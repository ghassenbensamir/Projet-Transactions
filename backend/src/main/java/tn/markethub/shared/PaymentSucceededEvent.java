package tn.markethub.shared;

import java.util.UUID;

public record PaymentSucceededEvent(
        UUID paymentId,
        PaymentKind kind,
        UUID referenceId,
        long amountCents,
        String paymentIntentId
) {
}

