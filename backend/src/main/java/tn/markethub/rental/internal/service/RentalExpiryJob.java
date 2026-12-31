package tn.markethub.rental.internal.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RentalExpiryJob {

    private final RentalService rentalService;

    public RentalExpiryJob(RentalService rentalService) {
        this.rentalService = rentalService;
    }

    @Scheduled(fixedDelayString = "${app.rental.expiry-check-ms:60000}",
            initialDelayString = "${app.rental.expiry-check-initial-delay-ms:60000}")
    public void expireOverdueRentals() {
        rentalService.expireOverdueRentals();
    }
}

