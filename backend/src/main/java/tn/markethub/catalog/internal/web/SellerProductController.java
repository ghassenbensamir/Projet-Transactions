package tn.markethub.catalog.internal.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.catalog.internal.service.CatalogModels.ProductView;
import tn.markethub.catalog.internal.service.CatalogService;
import tn.markethub.shared.AuthPrincipal;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/seller/products")
@PreAuthorize("hasRole('SELLER')")
public class SellerProductController {

    private final CatalogService catalogService;

    public SellerProductController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<ProductView> myProducts(@AuthenticationPrincipal AuthPrincipal principal) {
        return catalogService.sellerProducts(principal.userId());
    }

    @PostMapping
    public ResponseEntity<ProductView> create(@AuthenticationPrincipal AuthPrincipal principal,
                                              @Valid @RequestBody ProductRequest request) {
        ProductView view = catalogService.createProduct(
                principal.userId(), request.shopId(), request.categoryId(), request.title(),
                request.description(), request.priceCents(), request.stock(), request.imageUrl());
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }

    @PutMapping("/{id}")
    public ProductView update(@AuthenticationPrincipal AuthPrincipal principal,
                              @PathVariable UUID id,
                              @Valid @RequestBody ProductRequest request) {
        return catalogService.updateProduct(
                principal.userId(), id, request.shopId(), request.categoryId(), request.title(),
                request.description(), request.priceCents(), request.stock(), request.imageUrl());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthPrincipal principal,
                                       @PathVariable UUID id) {
        catalogService.deleteProduct(principal.userId(), id);
        return ResponseEntity.noContent().build();
    }

    public record ProductRequest(
            UUID shopId,
            UUID categoryId,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 5000) String description,
            @NotNull @Min(0) @Max(1_000_000_000L) Long priceCents,
            @NotNull @Min(0) @Max(1_000_000) Integer stock,
            @Size(max = 500) String imageUrl) {
    }
}

