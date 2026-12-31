package tn.markethub.shared;

import java.util.UUID;

public record SellerShare(UUID sellerId, long amountCents) {
}

