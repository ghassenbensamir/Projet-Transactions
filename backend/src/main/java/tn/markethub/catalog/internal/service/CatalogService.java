package tn.markethub.catalog.internal.service;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.catalog.CatalogFacade;
import tn.markethub.catalog.internal.domain.CategoryEntity;
import tn.markethub.catalog.internal.domain.CategoryRepository;
import tn.markethub.catalog.internal.domain.ProductEntity;
import tn.markethub.catalog.internal.domain.ProductRepository;
import tn.markethub.catalog.internal.domain.RentalItemEntity;
import tn.markethub.catalog.internal.domain.RentalItemRepository;
import tn.markethub.catalog.internal.domain.ShopEntity;
import tn.markethub.catalog.internal.domain.ShopRepository;
import tn.markethub.catalog.internal.service.CatalogModels.CategoryView;
import tn.markethub.catalog.internal.service.CatalogModels.PageResponse;
import tn.markethub.catalog.internal.service.CatalogModels.ProductView;
import tn.markethub.catalog.internal.service.CatalogModels.RentalItemView;
import tn.markethub.catalog.internal.service.CatalogModels.ShopView;
import tn.markethub.shared.ApiException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CatalogService implements CatalogFacade {

    private static final int PAGE_SIZE = 20;

    private final ShopRepository shopRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final RentalItemRepository rentalItemRepository;

    public CatalogService(ShopRepository shopRepository,
                          CategoryRepository categoryRepository,
                          ProductRepository productRepository,
                          RentalItemRepository rentalItemRepository) {
        this.shopRepository = shopRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.rentalItemRepository = rentalItemRepository;
    }

    // ---------------------------------------------------------------- categories

    @Transactional(readOnly = true)
    public List<CategoryView> categories() {
        return categoryRepository.findAll(Sort.by("name")).stream()
                .map(c -> new CategoryView(c.getId(), c.getName(), c.getSlug()))
                .toList();
    }

    @Transactional(readOnly = true)
    public UUID categoryIdBySlug(String slug) {
        if (slug == null || slug.isBlank()) {
            return null;
        }
        return categoryRepository.findBySlug(slug.trim())
                .map(CategoryEntity::getId)
                .orElseThrow(() -> ApiException.notFound("Category not found: " + slug));
    }

    // ---------------------------------------------------------------- shops

    @Transactional
    public ShopView createShop(UUID sellerId, String name, String description) {
        ShopEntity shop = new ShopEntity(UUID.randomUUID(), sellerId, name, description, "ACTIVE");
        return toShopView(shopRepository.save(shop));
    }

    @Transactional(readOnly = true)
    public List<ShopView> myShops(UUID sellerId) {
        return shopRepository.findByOwnerIdOrderByCreatedAtAsc(sellerId).stream()
                .map(this::toShopView)
                .toList();
    }

    @Transactional
    public ShopView updateShop(UUID sellerId, UUID shopId, String name, String description) {
        ShopEntity shop = requireOwnedShop(sellerId, shopId);
        shop.setName(name);
        shop.setDescription(description);
        return toShopView(shop);
    }

    private ShopEntity requireOwnedShop(UUID sellerId, UUID shopId) {
        ShopEntity shop = shopRepository.findById(shopId)
                .orElseThrow(() -> ApiException.notFound("Shop not found"));
        if (!shop.getOwnerId().equals(sellerId)) {
            throw ApiException.forbidden("This shop belongs to another seller");
        }
        return shop;
    }

    // ---------------------------------------------------------------- products

    @Transactional(readOnly = true)
    public PageResponse<ProductView> searchProducts(String q, String category, Long minPrice,
                                                    Long maxPrice, UUID shopId, int page) {
        int safePage = Math.max(page, 0);
        Pageable pageable = PageRequest.of(safePage, PAGE_SIZE);
        Page<ProductEntity> result = productRepository.search(
                q == null ? "" : q.trim(),
                category == null ? "" : category.trim(),
                minPrice,
                maxPrice,
                shopId,
                pageable);
        Map<UUID, ShopEntity> shops = shopRepository.findAllById(
                        result.getContent().stream().map(ProductEntity::getShopId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(ShopEntity::getId, Function.identity()));
        Map<UUID, CategoryEntity> categories = categoryRepository.findAllById(
                        result.getContent().stream().map(ProductEntity::getCategoryId)
                                .filter(Objects::nonNull).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(CategoryEntity::getId, Function.identity()));
        List<ProductView> content = result.getContent().stream()
                .map(p -> toProductView(p, shops.get(p.getShopId()), categories.get(p.getCategoryId())))
                .toList();
        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ProductView productView(UUID productId) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        return toProductViewWithLookups(product);
    }

    @Transactional(readOnly = true)
    public List<ProductView> sellerProducts(UUID sellerId) {
        List<UUID> shopIds = shopRepository.findByOwnerIdOrderByCreatedAtAsc(sellerId).stream()
                .map(ShopEntity::getId).toList();
        if (shopIds.isEmpty()) {
            return List.of();
        }
        return productRepository.findByShopIdInOrderByCreatedAtDesc(shopIds).stream()
                .map(this::toProductViewWithLookups)
                .toList();
    }

    @Transactional
    public ProductView createProduct(UUID sellerId, UUID shopId, UUID categoryId, String title,
                                     String description, long priceCents, int stock, String imageUrl) {
        ShopEntity shop = resolveShopForCreate(sellerId, shopId);
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw ApiException.notFound("Category not found");
        }
        ProductEntity product = new ProductEntity(
                UUID.randomUUID(), shop.getId(), categoryId, title, description, priceCents, stock, imageUrl);
        ProductEntity saved = productRepository.save(product);
        return toProductView(saved, shop, categoryId == null ? null : categoryRepository.findById(categoryId).orElse(null));
    }

    @Transactional
    public ProductView updateProduct(UUID sellerId, UUID productId, UUID shopId, UUID categoryId,
                                     String title, String description, long priceCents, int stock, String imageUrl) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        ShopEntity currentShop = shopRepository.findById(product.getShopId())
                .orElseThrow(() -> ApiException.notFound("Shop not found"));
        if (!currentShop.getOwnerId().equals(sellerId)) {
            throw ApiException.forbidden("This product belongs to another seller");
        }
        ShopEntity targetShop = currentShop;
        if (shopId != null && !shopId.equals(product.getShopId())) {
            targetShop = requireOwnedShop(sellerId, shopId);
            product.setShopId(shopId);
        }
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw ApiException.notFound("Category not found");
        }
        product.setCategoryId(categoryId);
        product.setTitle(title);
        product.setDescription(description);
        product.setPriceCents(priceCents);
        product.setStock(stock);
        product.setImageUrl(imageUrl);
        return toProductView(product, targetShop,
                categoryId == null ? null : categoryRepository.findById(categoryId).orElse(null));
    }

    @Transactional
    public void deleteProduct(UUID sellerId, UUID productId) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        ShopEntity shop = shopRepository.findById(product.getShopId())
                .orElseThrow(() -> ApiException.notFound("Shop not found"));
        if (!shop.getOwnerId().equals(sellerId)) {
            throw ApiException.forbidden("This product belongs to another seller");
        }
        productRepository.delete(product);
        productRepository.flush();
    }

    private ShopEntity resolveShopForCreate(UUID sellerId, UUID shopId) {
        if (shopId != null) {
            return requireOwnedShop(sellerId, shopId);
        }
        List<ShopEntity> shops = shopRepository.findByOwnerIdOrderByCreatedAtAsc(sellerId);
        if (shops.isEmpty()) {
            throw ApiException.badRequest("Create a shop before adding products");
        }
        return shops.get(0);
    }

    private ProductView toProductViewWithLookups(ProductEntity p) {
        ShopEntity shop = shopRepository.findById(p.getShopId()).orElse(null);
        CategoryEntity category = p.getCategoryId() == null ? null
                : categoryRepository.findById(p.getCategoryId()).orElse(null);
        return toProductView(p, shop, category);
    }

    private ProductView toProductView(ProductEntity p, ShopEntity shop, CategoryEntity category) {
        return new ProductView(
                p.getId(),
                p.getShopId(),
                shop == null ? null : shop.getName(),
                shop == null ? null : shop.getOwnerId(),
                p.getCategoryId(),
                category == null ? null : category.getName(),
                category == null ? null : category.getSlug(),
                p.getTitle(),
                p.getDescription(),
                p.getPriceCents(),
                p.getStock(),
                p.getImageUrl(),
                p.getCreatedAt());
    }

    // ---------------------------------------------------------------- rental items

    @Transactional(readOnly = true)
    public PageResponse<RentalItemView> searchRentalItems(String q, UUID categoryId, UUID ownerId,
                                                          String status, int page) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        Specification<RentalItemEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!needle.isEmpty()) {
                String like = "%" + needle + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(cb.coalesce(root.get("description"), "")), like)));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("categoryId"), categoryId));
            }
            if (ownerId != null) {
                predicates.add(cb.equal(root.get("ownerId"), ownerId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<RentalItemEntity> result = rentalItemRepository.findAll(spec, pageable);
        List<RentalItemView> content = result.getContent().stream().map(this::toRentalItemView).toList();
        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public RentalItemView rentalItemView(UUID itemId) {
        return toRentalItemView(getRentalItemEntity(itemId));
    }

    @Transactional(readOnly = true)
    public List<RentalItemView> myRentalItems(UUID ownerId) {
        return rentalItemRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .map(this::toRentalItemView)
                .toList();
    }

    @Transactional
    public RentalItemView createRentalItem(UUID ownerId, UUID categoryId, String title, String description,
                                           long dailyPriceCents, long depositCents, String imageUrl) {
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw ApiException.notFound("Category not found");
        }
        RentalItemEntity item = new RentalItemEntity(
                UUID.randomUUID(), ownerId, categoryId, title, description,
                dailyPriceCents, depositCents, "ACTIVE", imageUrl);
        return toRentalItemView(rentalItemRepository.save(item));
    }

    @Transactional
    public RentalItemView updateRentalItem(UUID ownerId, UUID itemId, UUID categoryId, String title,
                                           String description, long dailyPriceCents, long depositCents,
                                           String imageUrl, String status) {
        RentalItemEntity item = getRentalItemEntity(itemId);
        if (!item.getOwnerId().equals(ownerId)) {
            throw ApiException.forbidden("This rental item belongs to another lender");
        }
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw ApiException.notFound("Category not found");
        }
        if (status != null && !status.equals("ACTIVE") && !status.equals("INACTIVE")) {
            throw ApiException.badRequest("Status must be ACTIVE or INACTIVE");
        }
        item.setCategoryId(categoryId);
        item.setTitle(title);
        item.setDescription(description);
        item.setDailyPriceCents(dailyPriceCents);
        item.setDepositCents(depositCents);
        item.setImageUrl(imageUrl);
        if (status != null) {
            item.setStatus(status);
        }
        return toRentalItemView(item);
    }

    private RentalItemEntity getRentalItemEntity(UUID itemId) {
        return rentalItemRepository.findById(itemId)
                .orElseThrow(() -> ApiException.notFound("Rental item not found"));
    }

    private RentalItemView toRentalItemView(RentalItemEntity item) {
        String categoryName = item.getCategoryId() == null ? null
                : categoryRepository.findById(item.getCategoryId()).map(CategoryEntity::getName).orElse(null);
        return new RentalItemView(
                item.getId(),
                item.getOwnerId(),
                item.getCategoryId(),
                categoryName,
                item.getTitle(),
                item.getDescription(),
                item.getDailyPriceCents(),
                item.getDepositCents(),
                item.getStatus(),
                item.getImageUrl(),
                item.getCreatedAt());
    }

    private ShopView toShopView(ShopEntity shop) {
        return new ShopView(shop.getId(), shop.getOwnerId(), shop.getName(), shop.getDescription(), shop.getStatus());
    }

    // ---------------------------------------------------------------- CatalogFacade

    @Override
    @Transactional(readOnly = true)
    public ProductInfo getProduct(UUID productId) {
        ProductEntity p = productRepository.findById(productId)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        ShopEntity shop = shopRepository.findById(p.getShopId())
                .orElseThrow(() -> ApiException.notFound("Shop not found"));
        return new ProductInfo(p.getId(), p.getShopId(), shop.getOwnerId(), p.getCategoryId(),
                p.getTitle(), p.getDescription(), p.getPriceCents(), p.getStock(), p.getImageUrl());
    }

    @Override
    @Transactional
    public void reserveStock(UUID productId, int quantity) {
        if (quantity <= 0) {
            throw ApiException.badRequest("Quantity must be positive");
        }
        int updated = productRepository.decrementStock(productId, quantity);
        if (updated == 0) {
            if (!productRepository.existsById(productId)) {
                throw ApiException.notFound("Product not found");
            }
            throw ApiException.conflict("Insufficient stock for product " + productId);
        }
    }

    @Override
    @Transactional
    public void restoreStock(UUID productId, int quantity) {
        int updated = productRepository.incrementStock(productId, quantity);
        if (updated == 0) {
            throw ApiException.notFound("Product not found");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public RentalItemInfo getRentalItem(UUID itemId) {
        RentalItemEntity item = getRentalItemEntity(itemId);
        return new RentalItemInfo(item.getId(), item.getOwnerId(), item.getCategoryId(), item.getTitle(),
                item.getDescription(), item.getDailyPriceCents(), item.getDepositCents(),
                item.getImageUrl(), item.getStatus());
    }
}

