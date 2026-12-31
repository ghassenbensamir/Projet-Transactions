package tn.markethub.reputation.internal.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ReputationModels {

    private ReputationModels() {
    }

    public record ReviewView(
            UUID id,
            UUID authorId,
            UUID targetUserId,
            UUID orderId,
            UUID rentalId,
            UUID productId,
            UUID rentalItemId,
            int rating,
            String comment,
            Instant createdAt
    ) {
    }

    public record ReviewSummary(
            List<ReviewView> reviews,
            long count,
            double average,
            double bayesianAverage
    ) {
    }
}

