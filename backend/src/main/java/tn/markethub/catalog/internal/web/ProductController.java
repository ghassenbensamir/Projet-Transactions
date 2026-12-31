package tn.markethub.catalog.internal.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.catalog.internal.service.CatalogModels.CategoryView;
import tn.markethub.catalog.internal.service.CatalogModels.PageResponse;
import tn.markethub.catalog.internal.service.CatalogModels.ProductView;
import tn.markethub.catalog.internal.service.CatalogService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ProductController {

    private final CatalogService catalogService;

    public ProductController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/products")
    public PageResponse<ProductView> search(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String category,
            @RequestParam(required = false) Long minPrice,
            @RequestParam(required = false) Long maxPrice,
            @RequestParam(required = false) UUID shopId,
            @RequestParam(defaultValue = "0") int page) {
        return catalogService.searchProducts(q, category, minPrice, maxPrice, shopId, page);
    }

    @GetMapping("/products/{id}")
    public ProductView get(@PathVariable UUID id) {
        return catalogService.productView(id);
    }

    @GetMapping("/categories")
    public List<CategoryView> categories() {
        return catalogService.categories();
    }
}

