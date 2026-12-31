package tn.markethub.shared;

import java.util.UUID;

public record RentalCompletedEvent(
        UUID rentalId,
        UUID renterId,
        UUID lenderId,
        UUID itemId
) {
}

