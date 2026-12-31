package tn.markethub.catalog.internal.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.catalog.internal.service.CatalogModels.ShopView;
import tn.markethub.catalog.internal.service.CatalogService;
import tn.markethub.shared.AuthPrincipal;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/seller/shops")
@PreAuthorize("hasRole('SELLER')")
public class SellerShopController {

    private final CatalogService catalogService;

    public SellerShopController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<ShopView> myShops(@AuthenticationPrincipal AuthPrincipal principal) {
        return catalogService.myShops(principal.userId());
    }

    @PostMapping
    public ResponseEntity<ShopView> create(@AuthenticationPrincipal AuthPrincipal principal,
                                           @Valid @RequestBody ShopRequest request) {
        ShopView shop = catalogService.createShop(principal.userId(), request.name(), request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(shop);
    }

    @PutMapping("/{id}")
    public ShopView update(@AuthenticationPrincipal AuthPrincipal principal,
                           @PathVariable UUID id,
                           @Valid @RequestBody ShopRequest request) {
        return catalogService.updateShop(principal.userId(), id, request.name(), request.description());
    }

    public record ShopRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String description) {
    }
}

