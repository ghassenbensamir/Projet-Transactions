package tn.markethub.ordering.internal.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderStateMachineTest {

    private final OrderStateMachine machine = new OrderStateMachine();

    private static final Map<OrderStatus, Set<OrderStatus>> LEGAL = Map.of(
            OrderStatus.PENDING_PAYMENT, EnumSet.of(OrderStatus.PAID, OrderStatus.CANCELLED, OrderStatus.PAYMENT_FAILED),
            OrderStatus.PAID, EnumSet.of(OrderStatus.SHIPPED, OrderStatus.REFUNDED),
            OrderStatus.SHIPPED, EnumSet.of(OrderStatus.DELIVERED),
            OrderStatus.DELIVERED, EnumSet.of(OrderStatus.COMPLETED),
            OrderStatus.COMPLETED, EnumSet.noneOf(OrderStatus.class),
            OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class),
            OrderStatus.PAYMENT_FAILED, EnumSet.noneOf(OrderStatus.class),
            OrderStatus.REFUNDED, EnumSet.noneOf(OrderStatus.class)
    );

    @Test
    void allLegalTransitionsAreAccepted() {
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : LEGAL.get(from)) {
                assertTrue(machine.canTransition(from, to), from + " -> " + to);
                assertEquals(to, machine.transition(from, to));
            }
        }
    }

    @Test
    void allIllegalTransitionsAreRejected() {
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                if (!LEGAL.get(from).contains(to)) {
                    assertFalse(machine.canTransition(from, to), from + " -> " + to);
                    assertThrows(IllegalStateException.class, () -> machine.transition(from, to));
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void terminalStatesHaveNoExit(OrderStatus status) {
        if (status == OrderStatus.CANCELLED || status == OrderStatus.PAYMENT_FAILED
                || status == OrderStatus.COMPLETED || status == OrderStatus.REFUNDED) {
            for (OrderStatus to : OrderStatus.values()) {
                assertFalse(machine.canTransition(status, to));
            }
        }
    }
}

