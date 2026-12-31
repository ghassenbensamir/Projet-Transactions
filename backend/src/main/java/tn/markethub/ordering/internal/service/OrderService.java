package tn.markethub.ordering.internal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.catalog.CatalogFacade;
import tn.markethub.ordering.internal.domain.CartItemEntity;
import tn.markethub.ordering.internal.domain.CartItemRepository;
import tn.markethub.ordering.internal.domain.CustomerOrderEntity;
import tn.markethub.ordering.internal.domain.CustomerOrderRepository;
import tn.markethub.ordering.internal.domain.OrderLineEntity;
import tn.markethub.ordering.internal.domain.OrderLineRepository;
import tn.markethub.ordering.internal.domain.OrderStateMachine;
import tn.markethub.ordering.internal.domain.OrderStatus;
import tn.markethub.ordering.internal.domain.StockReservationEntity;
import tn.markethub.ordering.internal.domain.StockReservationRepository;
import tn.markethub.ordering.internal.service.OrderModels.CreateOrderResult;
import tn.markethub.ordering.internal.service.OrderModels.OrderLineView;
import tn.markethub.ordering.internal.service.OrderModels.OrderView;
import tn.markethub.payment.PaymentFacade;
import tn.markethub.shared.ApiException;
import tn.markethub.shared.OrderCancelledEvent;
import tn.markethub.shared.OrderCompletedEvent;
import tn.markethub.shared.OrderExpiredEvent;
import tn.markethub.shared.OrderPaidEvent;
import tn.markethub.shared.PaymentFailedEvent;
import tn.markethub.shared.PaymentFailureReason;
import tn.markethub.shared.PaymentKind;
import tn.markethub.shared.PaymentRefundedEvent;
import tn.markethub.shared.PaymentSucceededEvent;
import tn.markethub.shared.PlatformSettings;
import tn.markethub.shared.SellerShare;
import tn.markethub.shared.TermsService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final CartItemRepository cartItemRepository;
    private final CustomerOrderRepository orderRepository;
    private final OrderLineRepository orderLineRepository;
    private final StockReservationRepository reservationRepository;
    private final CatalogFacade catalogFacade;
    private final PaymentFacade paymentFacade;
    private final TermsService termsService;
    private final PlatformSettings platformSettings;
    private final ApplicationEventPublisher eventPublisher;
    private final OrderStateMachine stateMachine = new OrderStateMachine();
    private final Clock clock;
    private final Duration paymentExpiry;

    public OrderService(CartItemRepository cartItemRepository,
                        CustomerOrderRepository orderRepository,
                        OrderLineRepository orderLineRepository,
                        StockReservationRepository reservationRepository,
                        CatalogFacade catalogFacade,
                        PaymentFacade paymentFacade,
                        TermsService termsService,
                        PlatformSettings platformSettings,
                        ApplicationEventPublisher eventPublisher,
                        Clock clock,
                        @Value("${app.ordering.payment-expiry-minutes:30}") long paymentExpiryMinutes) {
        this.cartItemRepository = cartItemRepository;
        this.orderRepository = orderRepository;
        this.orderLineRepository = orderLineRepository;
        this.reservationRepository = reservationRepository;
        this.catalogFacade = catalogFacade;
        this.paymentFacade = paymentFacade;
        this.termsService = termsService;
        this.platformSettings = platformSettings;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.paymentExpiry = Duration.ofMinutes(paymentExpiryMinutes);
    }

    @Transactional
    public CreateOrderResult createOrder(UUID buyerId, boolean termsAccepted) {
        if (!termsAccepted) {
            throw ApiException.badRequest("The terms of sale must be accepted");
        }
        List<CartItemEntity> cart = cartItemRepository.findByUserIdOrderByCreatedAtAsc(buyerId);
        if (cart.isEmpty()) {
            throw ApiException.badRequest("Cart is empty");
        }
        TermsService.TermsInfo terms = termsService.current("CGV");
        BigDecimal rate = platformSettings.getDecimal(
                PlatformSettings.ORDER_COMMISSION_RATE, new BigDecimal("0.10"));
        Instant now = Instant.now(clock);
        UUID orderId = UUID.randomUUID();
        List<OrderLineEntity> lines = new ArrayList<>();
        List<StockReservationEntity> reservations = new ArrayList<>();
        long total = 0;
        long commission = 0;
        for (CartItemEntity cartItem : cart) {
            CatalogFacade.ProductInfo product = catalogFacade.getProduct(cartItem.getProductId());
            if (product.stock() < cartItem.getQuantity()) {
                throw ApiException.conflict("Insufficient stock for '" + product.title() + "'");
            }
            catalogFacade.reserveStock(product.id(), cartItem.getQuantity());
            long lineTotal = Math.multiplyExact(product.priceCents(), cartItem.getQuantity());
            long lineCommission = percent(lineTotal, rate);
            total = Math.addExact(total, lineTotal);
            commission = Math.addExact(commission, lineCommission);
            lines.add(new OrderLineEntity(
                    UUID.randomUUID(), orderId, product.id(), product.shopId(), product.sellerId(),
                    product.title(), product.priceCents(), cartItem.getQuantity(), lineCommission));
            reservations.add(new StockReservationEntity(
                    UUID.randomUUID(), orderId, product.id(), cartItem.getQuantity(), now.plus(paymentExpiry)));
        }
        CustomerOrderEntity order = new CustomerOrderEntity(
                orderId, buyerId, OrderStatus.PENDING_PAYMENT, total, commission, terms.id(), now);
        orderRepository.save(order);
        orderLineRepository.saveAll(lines);
        reservationRepository.saveAll(reservations);
        cartItemRepository.deleteAll(cart);
        cartItemRepository.flush();
        orderRepository.flush();

        PaymentFacade.CheckoutResult checkout = paymentFacade.createCheckout(
                new PaymentFacade.CheckoutCommand(
                        PaymentKind.ORDER, orderId, total, "MarketHub order " + orderId, false));
        return new CreateOrderResult(orderId, order.getStatus().name(), total, commission, checkout.checkoutUrl());
    }

    @Transactional(readOnly = true)
    public List<OrderView> myOrders(UUID buyerId) {
        return orderRepository.findByBuyerIdOrderByCreatedAtDesc(buyerId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderView getOrder(UUID userId, UUID orderId) {
        CustomerOrderEntity order = requireOrder(orderId);
        if (!order.getBuyerId().equals(userId)) {
            throw ApiException.forbidden("This order belongs to another user");
        }
        return toView(order);
    }

    @Transactional
    public OrderView cancel(UUID buyerId, UUID orderId) {
        CustomerOrderEntity order = requireOrder(orderId);
        if (!order.getBuyerId().equals(buyerId)) {
            throw ApiException.forbidden("This order belongs to another user");
        }
        transition(order, OrderStatus.CANCELLED);
        releaseStock(orderId, true);
        eventPublisher.publishEvent(new OrderCancelledEvent(orderId));
        return toView(order);
    }

    @Transactional
    public OrderView confirmReceipt(UUID buyerId, UUID orderId) {
        CustomerOrderEntity order = requireOrder(orderId);
        if (!order.getBuyerId().equals(buyerId)) {
            throw ApiException.forbidden("This order belongs to another user");
        }
        transition(order, OrderStatus.DELIVERED);
        transition(order, OrderStatus.COMPLETED);
        List<OrderLineEntity> lines = orderLineRepository.findByOrderId(orderId);
        OrderLineEntity first = lines.isEmpty() ? null : lines.get(0);
        eventPublisher.publishEvent(new OrderCompletedEvent(
                orderId, buyerId,
                first == null ? null : first.getSellerId(),
                first == null ? null : first.getProductId()));
        return toView(order);
    }

    @Transactional(readOnly = true)
    public List<OrderView> sellerOrders(UUID sellerId) {
        Map<UUID, CustomerOrderEntity> orders = new LinkedHashMap<>();
        for (OrderLineEntity line : orderLineRepository.findBySellerId(sellerId)) {
            orders.computeIfAbsent(line.getOrderId(), this::requireOrder);
        }
        return orders.values().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(this::toView)
                .toList();
    }

    @Transactional
    public OrderView ship(UUID sellerId, UUID orderId) {
        CustomerOrderEntity order = requireOrder(orderId);
        boolean ownsLine = orderLineRepository.findByOrderId(orderId).stream()
                .anyMatch(l -> l.getSellerId().equals(sellerId));
        if (!ownsLine) {
            throw ApiException.forbidden("This order does not contain any of your products");
        }
        transition(order, OrderStatus.SHIPPED);
        return toView(order);
    }

    @Transactional
    public void handlePaymentSucceeded(PaymentSucceededEvent event) {
        CustomerOrderEntity order = orderRepository.findById(event.referenceId()).orElse(null);
        if (order == null) {
            log.warn("Payment {} succeeded for unknown order {}", event.paymentId(), event.referenceId());
            return;
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            log.warn("Payment {} succeeded but order {} is already {}", event.paymentId(), order.getId(), order.getStatus());
            return;
        }
        transition(order, OrderStatus.PAID);
        closeReservations(order.getId());
        Map<UUID, Long> shares = new LinkedHashMap<>();
        for (OrderLineEntity line : orderLineRepository.findByOrderId(order.getId())) {
            shares.merge(line.getSellerId(), line.lineTotalCents() - line.getCommissionCents(), Long::sum);
        }
        List<SellerShare> sellerShares = shares.entrySet().stream()
                .map(e -> new SellerShare(e.getKey(), e.getValue()))
                .toList();
        eventPublisher.publishEvent(new OrderPaidEvent(
                order.getId(), event.paymentId(), order.getTotalCents(), order.getCommissionCents(), sellerShares));
    }

    @Transactional
    public void handlePaymentFailed(PaymentFailedEvent event) {
        CustomerOrderEntity order = orderRepository.findById(event.referenceId()).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            return;
        }
        OrderStatus target = event.reason() == PaymentFailureReason.FAILED
                ? OrderStatus.PAYMENT_FAILED
                : OrderStatus.CANCELLED;
        transition(order, target);
        releaseStock(order.getId(), true);
    }

    @Transactional
    public void handleRefunded(PaymentRefundedEvent event) {
        if (event.kind() != PaymentKind.ORDER) {
            return;
        }
        CustomerOrderEntity order = orderRepository.findById(event.referenceId()).orElse(null);
        if (order != null && order.getStatus() == OrderStatus.PAID) {
            transition(order, OrderStatus.REFUNDED);
        }
    }

    /**
     * Cancels orders whose payment was not confirmed before the reservation expiry.
     */
    @Transactional
    public int expireOverdueOrders() {
        Instant cutoff = Instant.now(clock).minus(paymentExpiry);
        List<CustomerOrderEntity> overdue =
                orderRepository.findByStatusAndCreatedAtBefore(OrderStatus.PENDING_PAYMENT, cutoff);
        for (CustomerOrderEntity order : overdue) {
            transition(order, OrderStatus.CANCELLED);
            releaseStock(order.getId(), true);
            eventPublisher.publishEvent(new OrderExpiredEvent(order.getId()));
        }
        return overdue.size();
    }

    private void transition(CustomerOrderEntity order, OrderStatus target) {
        order.setStatus(stateMachine.transition(order.getStatus(), target));
    }

    private void releaseStock(UUID orderId, boolean restore) {
        if (restore) {
            for (OrderLineEntity line : orderLineRepository.findByOrderId(orderId)) {
                catalogFacade.restoreStock(line.getProductId(), line.getQuantity());
            }
        }
        Instant now = Instant.now(clock);
        for (StockReservationEntity reservation : reservationRepository.findByOrderId(orderId)) {
            if (reservation.getReleasedAt() == null) {
                reservation.setReleasedAt(now);
            }
        }
    }

    private void closeReservations(UUID orderId) {
        Instant now = Instant.now(clock);
        for (StockReservationEntity reservation : reservationRepository.findByOrderId(orderId)) {
            if (reservation.getReleasedAt() == null) {
                reservation.setReleasedAt(now);
            }
        }
    }

    private CustomerOrderEntity requireOrder(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
    }

    private OrderView toView(CustomerOrderEntity order) {
        List<OrderLineView> lines = orderLineRepository.findByOrderId(order.getId()).stream()
                .map(l -> new OrderLineView(
                        l.getId(), l.getProductId(), l.getShopId(), l.getSellerId(), l.getTitle(),
                        l.getUnitPriceCents(), l.getQuantity(), l.lineTotalCents(), l.getCommissionCents()))
                .toList();
        return new OrderView(
                order.getId(), order.getBuyerId(), order.getStatus().name(),
                order.getTotalCents(), order.getCommissionCents(), order.getTermsAcceptedAt(),
                order.getCreatedAt(), lines);
    }

    private long percent(long amountCents, BigDecimal rate) {
        return BigDecimal.valueOf(amountCents)
                .multiply(rate)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}

