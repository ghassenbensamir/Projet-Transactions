package tn.markethub.rental;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Administration API of the rental module used by the admin module for disputes.
 */
public interface RentalAdminService {

    List<RentalDisputeInfo> listDisputes();

    /**
     * Resolves a dispute. A capture of 0 releases the deposit; a positive amount captures part
     * or all of the authorized deposit for the lender.
     */
    RentalDisputeInfo resolveDispute(UUID disputeId, long captureCents, UUID adminId);

    record RentalDisputeInfo(
            UUID id,
            UUID rentalId,
            UUID openedBy,
            String reason,
            String status,
            String resolution,
            Long captureCents,
            UUID resolvedBy,
            Instant resolvedAt,
            Instant createdAt
    ) {
    }
}

