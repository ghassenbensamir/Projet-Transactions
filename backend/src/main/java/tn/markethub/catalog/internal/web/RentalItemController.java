package tn.markethub.catalog.internal.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.catalog.internal.service.CatalogModels.PageResponse;
import tn.markethub.catalog.internal.service.CatalogModels.RentalItemView;
import tn.markethub.catalog.internal.service.CatalogService;

import java.util.UUID;

@RestController
@RequestMapping("/api/rental-items")
public class RentalItemController {

    private final CatalogService catalogService;

    public RentalItemController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public PageResponse<RentalItemView> search(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String category,
            @RequestParam(defaultValue = "0") int page) {
        UUID categoryId = catalogService.categoryIdBySlug(category);
        return catalogService.searchRentalItems(q, categoryId, null, "ACTIVE", page);
    }

    @GetMapping("/{id}")
    public RentalItemView get(@PathVariable UUID id) {
        return catalogService.rentalItemView(id);
    }
}

