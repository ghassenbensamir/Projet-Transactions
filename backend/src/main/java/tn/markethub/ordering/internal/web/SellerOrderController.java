package tn.markethub.ordering.internal.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.ordering.internal.service.OrderModels.OrderView;
import tn.markethub.ordering.internal.service.OrderService;
import tn.markethub.shared.AuthPrincipal;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/seller/orders")
@PreAuthorize("hasRole('SELLER')")
public class SellerOrderController {

    private final OrderService orderService;

    public SellerOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<OrderView> orders(@AuthenticationPrincipal AuthPrincipal principal) {
        return orderService.sellerOrders(principal.userId());
    }

    @PatchMapping("/{id}/ship")
    public OrderView ship(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return orderService.ship(principal.userId(), id);
    }
}
