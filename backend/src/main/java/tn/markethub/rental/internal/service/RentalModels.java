package tn.markethub.rental.internal.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class RentalModels {

    private RentalModels() {
    }

    public record DateRange(LocalDate startDate, LocalDate endDate, String status) {
    }

    public record CreateRentalResult(
            UUID rentalId,
            String status,
            long rentCents,
            long platformFeeCents,
            long commissionCents,
            long depositCents,
            String rentCheckoutUrl,
            String depositCheckoutUrl
    ) {
    }

    public record DepositCheckoutResult(String checkoutUrl) {
    }

    public record RentalView(
            UUID id,
            UUID itemId,
            String itemTitle,
            UUID renterId,
            UUID lenderId,
            String status,
            LocalDate startDate,
            LocalDate endDate,
            long rentCents,
            long depositCents,
            long platformFeeCents,
            long commissionCents,
            String depositStatus,
            UUID contractId,
            UUID rentPaymentId,
            UUID depositPaymentId,
            Instant createdAt
    ) {
    }
}
