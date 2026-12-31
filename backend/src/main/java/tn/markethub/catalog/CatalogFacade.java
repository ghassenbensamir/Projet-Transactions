package tn.markethub.catalog;

import java.util.UUID;

/**
 * Public API of the catalog module used by ordering, rental and admin.
 * Other modules never touch catalog entities or repositories directly.
 */
public interface CatalogFacade {

    ProductInfo getProduct(UUID productId);

    /**
     * Atomically decrements the stock; throws a conflict when the stock is insufficient.
     */
    void reserveStock(UUID productId, int quantity);

    void restoreStock(UUID productId, int quantity);

    RentalItemInfo getRentalItem(UUID itemId);

    record ProductInfo(
            UUID id,
            UUID shopId,
            UUID sellerId,
            UUID categoryId,
            String title,
            String description,
            long priceCents,
            int stock,
            String imageUrl
    ) {
    }

    record RentalItemInfo(
            UUID id,
            UUID ownerId,
            UUID categoryId,
            String title,
            String description,
            long dailyPriceCents,
            long depositCents,
            String imageUrl,
            String status
    ) {
    }
}

