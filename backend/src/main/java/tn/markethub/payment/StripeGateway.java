package tn.markethub.payment;

import tn.markethub.shared.PaymentKind;

import java.util.Map;
import java.util.UUID;

/**
 * Thin port around the Stripe SDK so outbound calls can be replaced in tests.
 */
public interface StripeGateway {

    CreatedSession createCheckout(CheckoutParams params);

    void refund(String paymentIntentId, long amountCents);

    void cancelPaymentIntent(String paymentIntentId);

    void capturePaymentIntent(String paymentIntentId, long amountCents);

    record CheckoutParams(
            UUID paymentId,
            PaymentKind kind,
            UUID referenceId,
            long amountCents,
            String description,
            boolean manualCapture,
            String successUrl,
            String cancelUrl,
            String idempotencyKey,
            Map<String, String> metadata
    ) {
    }

    record CreatedSession(String sessionId, String checkoutUrl, String paymentIntentId) {
    }
}

