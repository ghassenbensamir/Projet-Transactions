package tn.markethub.payment.internal.service;

import java.time.Instant;
import java.util.UUID;

public final class PaymentModels {

    private PaymentModels() {
    }

    public record PaymentView(
            UUID id,
            String kind,
            UUID referenceId,
            String status,
            long amountCents,
            String currency,
            String stripeSessionId,
            String stripePaymentIntentId,
            Instant createdAt
    ) {
    }
}

