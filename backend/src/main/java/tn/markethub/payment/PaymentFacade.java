package tn.markethub.payment;

import tn.markethub.shared.PaymentKind;

import java.util.UUID;

/**
 * Public API of the payment module. Ordering and rental request hosted Stripe Checkout sessions
 * through this facade; payment never depends on those modules and communicates back with events.
 */
public interface PaymentFacade {

    CheckoutResult createCheckout(CheckoutCommand command);

    void refund(UUID paymentId, Long amountCents);

    /**
     * Releases the pre-authorization of a deposit (cancels the uncaptured PaymentIntent).
     */
    void releaseDeposit(UUID paymentId);

    /**
     * Captures part or all of an authorized deposit after an accepted dispute.
     */
    void captureDeposit(UUID paymentId, UUID lenderId, long amountCents);

    record CheckoutCommand(
            PaymentKind kind,
            UUID referenceId,
            long amountCents,
            String description,
            boolean manualCapture
    ) {
    }

    record CheckoutResult(UUID paymentId, String checkoutUrl) {
    }
}

