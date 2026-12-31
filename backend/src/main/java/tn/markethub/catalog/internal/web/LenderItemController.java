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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.catalog.internal.service.CatalogModels.RentalItemView;
import tn.markethub.catalog.internal.service.CatalogService;
import tn.markethub.shared.AuthPrincipal;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/lender/items")
@PreAuthorize("hasRole('LENDER')")
public class LenderItemController {

    private final CatalogService catalogService;

    public LenderItemController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<RentalItemView> myItems(@AuthenticationPrincipal AuthPrincipal principal) {
        return catalogService.myRentalItems(principal.userId());
    }

    @PostMapping
    public ResponseEntity<RentalItemView> create(@AuthenticationPrincipal AuthPrincipal principal,
                                                 @Valid @RequestBody RentalItemRequest request) {
        RentalItemView view = catalogService.createRentalItem(
                principal.userId(), request.categoryId(), request.title(), request.description(),
                request.dailyPriceCents(), request.depositCents(), request.imageUrl());
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }

    @PutMapping("/{id}")
    public RentalItemView update(@AuthenticationPrincipal AuthPrincipal principal,
                                 @PathVariable UUID id,
                                 @Valid @RequestBody RentalItemRequest request) {
        return catalogService.updateRentalItem(
                principal.userId(), id, request.categoryId(), request.title(), request.description(),
                request.dailyPriceCents(), request.depositCents(), request.imageUrl(), request.status());
    }

    public record RentalItemRequest(
            UUID categoryId,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 5000) String description,
            @NotNull @Min(0) @Max(1_000_000_000L) Long dailyPriceCents,
            @NotNull @Min(0) @Max(1_000_000_000L) Long depositCents,
            @Size(max = 500) String imageUrl,
            String status) {
    }
}
