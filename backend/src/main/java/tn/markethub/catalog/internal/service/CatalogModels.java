package tn.markethub.catalog.internal.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CatalogModels {

    private CatalogModels() {
    }

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
    }

    public record CategoryView(UUID id, String name, String slug) {
    }

    public record ShopView(UUID id, UUID ownerId, String name, String description, String status) {
    }

    public record ProductView(
            UUID id,
            UUID shopId,
            String shopName,
            UUID sellerId,
            UUID categoryId,
            String categoryName,
            String categorySlug,
            String title,
            String description,
            long priceCents,
            int stock,
            String imageUrl,
            Instant createdAt
    ) {
    }

    public record RentalItemView(
            UUID id,
            UUID ownerId,
            UUID categoryId,
            String categoryName,
            String title,
            String description,
            long dailyPriceCents,
            long depositCents,
            String status,
            String imageUrl,
            Instant createdAt
    ) {
    }
}

