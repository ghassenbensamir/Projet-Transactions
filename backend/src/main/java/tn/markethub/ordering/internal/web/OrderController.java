package tn.markethub.ordering.internal.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.markethub.ordering.internal.service.OrderModels.CreateOrderResult;
import tn.markethub.ordering.internal.service.OrderModels.OrderView;
import tn.markethub.ordering.internal.service.OrderService;
import tn.markethub.shared.AuthPrincipal;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<CreateOrderResult> create(@AuthenticationPrincipal AuthPrincipal principal,
                                                    @Valid @RequestBody CreateOrderRequest request) {
        CreateOrderResult result = orderService.createOrder(principal.userId(), request.termsAccepted());
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping
    public List<OrderView> myOrders(@AuthenticationPrincipal AuthPrincipal principal) {
        return orderService.myOrders(principal.userId());
    }

    @GetMapping("/{id}")
    public OrderView get(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return orderService.getOrder(principal.userId(), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderView cancel(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return orderService.cancel(principal.userId(), id);
    }

    @PostMapping("/{id}/confirm-receipt")
    public OrderView confirmReceipt(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return orderService.confirmReceipt(principal.userId(), id);
    }

    public record CreateOrderRequest(@NotNull Boolean termsAccepted) {
    }
}

