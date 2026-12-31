package tn.markethub.shared;

import java.util.UUID;

public record RentalPaidEvent(
        UUID rentalId,
        UUID paymentId,
        UUID lenderId,
        long rentCents,
        long platformFeeCents,
        long commissionCents
) {
}

