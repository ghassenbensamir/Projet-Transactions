package tn.markethub.ordering.internal.service;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.markethub.shared.PaymentFailedEvent;
import tn.markethub.shared.PaymentKind;
import tn.markethub.shared.PaymentRefundedEvent;
import tn.markethub.shared.PaymentSucceededEvent;

/**
 * Bridges payment events (published by the payment module) to order state transitions.
 * Synchronous on purpose: the order and its ledger entries are committed in the same transaction as the webhook.
 */
@Component
public class OrderEventsListener {

    private final OrderService orderService;

    public OrderEventsListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @EventListener
    public void onPaymentSucceeded(PaymentSucceededEvent event) {
        if (event.kind() == PaymentKind.ORDER) {
            orderService.handlePaymentSucceeded(event);
        }
    }

    @EventListener
    public void onPaymentFailed(PaymentFailedEvent event) {
        if (event.kind() == PaymentKind.ORDER) {
            orderService.handlePaymentFailed(event);
        }
    }

    @EventListener
    public void onPaymentRefunded(PaymentRefundedEvent event) {
        orderService.handleRefunded(event);
    }
}

