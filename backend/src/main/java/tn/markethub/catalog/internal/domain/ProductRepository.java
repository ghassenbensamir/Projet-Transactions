package tn.markethub.catalog.internal.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<ProductEntity, UUID> {

    List<ProductEntity> findByShopIdInOrderByCreatedAtDesc(List<UUID> shopIds);

    @Query(value = """
            SELECT p.* FROM product p
            LEFT JOIN category c ON c.id = p.category_id
            WHERE (CAST(:q AS text) = '' OR p.search_vector @@ plainto_tsquery('french', CAST(:q AS text)))
              AND (CAST(:category AS text) = '' OR c.slug = CAST(:category AS text))
              AND (CAST(:minPrice AS bigint) IS NULL OR p.price_cents >= CAST(:minPrice AS bigint))
              AND (CAST(:maxPrice AS bigint) IS NULL OR p.price_cents <= CAST(:maxPrice AS bigint))
              AND (CAST(:shopId AS uuid) IS NULL OR p.shop_id = CAST(:shopId AS uuid))
            ORDER BY p.created_at DESC
            """,
            countQuery = """
            SELECT count(*) FROM product p
            LEFT JOIN category c ON c.id = p.category_id
            WHERE (CAST(:q AS text) = '' OR p.search_vector @@ plainto_tsquery('french', CAST(:q AS text)))
              AND (CAST(:category AS text) = '' OR c.slug = CAST(:category AS text))
              AND (CAST(:minPrice AS bigint) IS NULL OR p.price_cents >= CAST(:minPrice AS bigint))
              AND (CAST(:maxPrice AS bigint) IS NULL OR p.price_cents <= CAST(:maxPrice AS bigint))
              AND (CAST(:shopId AS uuid) IS NULL OR p.shop_id = CAST(:shopId AS uuid))
            """,
            nativeQuery = true)
    Page<ProductEntity> search(@Param("q") String q,
                               @Param("category") String category,
                               @Param("minPrice") Long minPrice,
                               @Param("maxPrice") Long maxPrice,
                               @Param("shopId") UUID shopId,
                               Pageable pageable);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE product SET stock = stock - :qty, version = version + 1, updated_at = now()
            WHERE id = :id AND stock >= :qty
            """, nativeQuery = true)
    int decrementStock(@Param("id") UUID id, @Param("qty") int qty);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE product SET stock = stock + :qty, version = version + 1, updated_at = now()
            WHERE id = :id
            """, nativeQuery = true)
    int incrementStock(@Param("id") UUID id, @Param("qty") int qty);
}
