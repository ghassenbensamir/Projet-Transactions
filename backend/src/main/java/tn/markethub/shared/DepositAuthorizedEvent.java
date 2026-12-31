package tn.markethub.shared;

import java.util.UUID;

public record DepositAuthorizedEvent(
        UUID paymentId,
        UUID rentalId,
        long amountCents
) {
}

