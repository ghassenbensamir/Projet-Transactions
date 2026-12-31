package tn.markethub.shared;

import java.util.List;
import java.util.UUID;

public record OrderPaidEvent(
        UUID orderId,
        UUID paymentId,
        long totalCents,
        long commissionCents,
        List<SellerShare> sellerShares
) {
}

