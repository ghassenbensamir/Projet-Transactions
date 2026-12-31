package tn.markethub.payment.internal.service;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.markethub.shared.OrderCancelledEvent;
import tn.markethub.shared.OrderExpiredEvent;
import tn.markethub.shared.RentalCancelledEvent;

@Component
public class PaymentOrderEventsListener {

    private final PaymentService paymentService;

    public PaymentOrderEventsListener(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @EventListener
    public void onOrderCancelled(OrderCancelledEvent event) {
        paymentService.cancelPendingOrderPayments(event.orderId());
    }

    @EventListener
    public void onOrderExpired(OrderExpiredEvent event) {
        paymentService.cancelPendingOrderPayments(event.orderId());
    }

    @EventListener
    public void onRentalCancelled(RentalCancelledEvent event) {
        paymentService.cancelPendingRentalPayments(event.rentalId());
    }
}
