package tn.markethub.rental.internal.service;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.markethub.shared.DepositAuthorizedEvent;
import tn.markethub.shared.PaymentFailedEvent;
import tn.markethub.shared.PaymentKind;
import tn.markethub.shared.PaymentSucceededEvent;

@Component
public class RentalEventsListener {

    private final RentalService rentalService;

    public RentalEventsListener(RentalService rentalService) {
        this.rentalService = rentalService;
    }

    @EventListener
    public void onPaymentSucceeded(PaymentSucceededEvent event) {
        if (event.kind() == PaymentKind.RENT) {
            rentalService.handleRentPaid(event);
        }
    }

    @EventListener
    public void onPaymentFailed(PaymentFailedEvent event) {
        if (event.kind() == PaymentKind.RENT) {
            rentalService.handleRentPaymentFailed(event);
        } else if (event.kind() == PaymentKind.DEPOSIT) {
            rentalService.handleDepositFailed(event);
        }
    }

    @EventListener
    public void onDepositAuthorized(DepositAuthorizedEvent event) {
        rentalService.handleDepositAuthorized(event);
    }
}

