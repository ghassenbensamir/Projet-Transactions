package tn.markethub.shared;

import java.util.UUID;

public record PaymentRefundedEvent(
        UUID paymentId,
        PaymentKind kind,
        UUID referenceId,
        long amountCents
) {
}
