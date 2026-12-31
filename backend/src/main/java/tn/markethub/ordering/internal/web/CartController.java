package tn.markethub.ordering.internal.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.ordering.internal.service.CartService;
import tn.markethub.ordering.internal.service.OrderModels.CartView;
import tn.markethub.shared.AuthPrincipal;

import java.util.UUID;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartView view(@AuthenticationPrincipal AuthPrincipal principal) {
        return cartService.view(principal.userId());
    }

    @PostMapping
    public CartView add(@AuthenticationPrincipal AuthPrincipal principal,
                        @Valid @RequestBody AddToCartRequest request) {
        return cartService.add(principal.userId(), request.productId(), request.quantity());
    }

    @PatchMapping("/{productId}")
    public CartView update(@AuthenticationPrincipal AuthPrincipal principal,
                           @PathVariable UUID productId,
                           @Valid @RequestBody UpdateQuantityRequest request) {
        return cartService.update(principal.userId(), productId, request.quantity());
    }

    @DeleteMapping("/{productId}")
    public CartView remove(@AuthenticationPrincipal AuthPrincipal principal,
                           @PathVariable UUID productId) {
        return cartService.remove(principal.userId(), productId);
    }

    @DeleteMapping
    public ResponseEntity<Void> clear(@AuthenticationPrincipal AuthPrincipal principal) {
        cartService.clear(principal.userId());
        return ResponseEntity.noContent().build();
    }

    public record AddToCartRequest(
            @NotNull UUID productId,
            @NotNull @Min(1) @Max(1000) Integer quantity) {
    }

    public record UpdateQuantityRequest(
            @NotNull @Min(0) @Max(1000) Integer quantity) {
    }
}

