package tn.markethub.ordering.internal.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.catalog.CatalogFacade;
import tn.markethub.ordering.internal.domain.CartItemEntity;
import tn.markethub.ordering.internal.domain.CartItemRepository;
import tn.markethub.ordering.internal.service.OrderModels.CartLineView;
import tn.markethub.ordering.internal.service.OrderModels.CartView;
import tn.markethub.shared.ApiException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final CatalogFacade catalogFacade;

    public CartService(CartItemRepository cartItemRepository, CatalogFacade catalogFacade) {
        this.cartItemRepository = cartItemRepository;
        this.catalogFacade = catalogFacade;
    }

    @Transactional(readOnly = true)
    public CartView view(UUID userId) {
        List<CartItemEntity> items = cartItemRepository.findByUserIdOrderByCreatedAtAsc(userId);
        List<CartLineView> lines = new ArrayList<>();
        long total = 0;
        for (CartItemEntity item : items) {
            CatalogFacade.ProductInfo product = catalogFacade.getProduct(item.getProductId());
            long lineTotal = product.priceCents() * item.getQuantity();
            total += lineTotal;
            lines.add(new CartLineView(
                    item.getId(),
                    product.id(),
                    product.shopId(),
                    product.sellerId(),
                    product.title(),
                    product.priceCents(),
                    item.getQuantity(),
                    lineTotal,
                    product.stock(),
                    product.imageUrl()));
        }
        return new CartView(lines, total);
    }

    @Transactional
    public CartView add(UUID userId, UUID productId, int quantity) {
        if (quantity <= 0) {
            throw ApiException.badRequest("Quantity must be positive");
        }
        CatalogFacade.ProductInfo product = catalogFacade.getProduct(productId);
        CartItemEntity existing = cartItemRepository.findByUserIdAndProductId(userId, productId).orElse(null);
        int newQuantity = quantity + (existing == null ? 0 : existing.getQuantity());
        if (newQuantity > product.stock()) {
            throw ApiException.conflict("Only " + product.stock() + " item(s) of '" + product.title() + "' are available");
        }
        if (existing == null) {
            cartItemRepository.save(new CartItemEntity(UUID.randomUUID(), userId, productId, quantity));
        } else {
            existing.setQuantity(newQuantity);
        }
        return view(userId);
    }

    @Transactional
    public CartView update(UUID userId, UUID productId, int quantity) {
        if (quantity <= 0) {
            cartItemRepository.deleteByUserIdAndProductId(userId, productId);
            return view(userId);
        }
        CatalogFacade.ProductInfo product = catalogFacade.getProduct(productId);
        if (quantity > product.stock()) {
            throw ApiException.conflict("Only " + product.stock() + " item(s) of '" + product.title() + "' are available");
        }
        CartItemEntity item = cartItemRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> ApiException.notFound("This product is not in your cart"));
        item.setQuantity(quantity);
        return view(userId);
    }

    @Transactional
    public CartView remove(UUID userId, UUID productId) {
        cartItemRepository.deleteByUserIdAndProductId(userId, productId);
        return view(userId);
    }

    @Transactional
    public void clear(UUID userId) {
        cartItemRepository.deleteByUserId(userId);
    }
}

