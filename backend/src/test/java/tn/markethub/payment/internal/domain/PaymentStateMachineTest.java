package tn.markethub.payment.internal.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentStateMachineTest {

    private final PaymentStateMachine machine = new PaymentStateMachine();

    @Test
    void paymentAndDepositFlowsAreAccepted() {
        assertTrue(machine.canTransition(PaymentStatus.CREATED, PaymentStatus.PENDING));
        assertTrue(machine.canTransition(PaymentStatus.PENDING, PaymentStatus.SUCCEEDED));
        assertTrue(machine.canTransition(PaymentStatus.SUCCEEDED, PaymentStatus.REFUNDED));
        assertTrue(machine.canTransition(PaymentStatus.PENDING, PaymentStatus.AUTHORIZED));
        assertTrue(machine.canTransition(PaymentStatus.AUTHORIZED, PaymentStatus.CAPTURED));
        assertTrue(machine.canTransition(PaymentStatus.AUTHORIZED, PaymentStatus.RELEASED));
    }

    @Test
    void terminalStatesCannotMove() {
        for (PaymentStatus terminal : new PaymentStatus[]{
                PaymentStatus.FAILED, PaymentStatus.CANCELLED, PaymentStatus.REFUNDED,
                PaymentStatus.CAPTURED, PaymentStatus.RELEASED}) {
            for (PaymentStatus to : PaymentStatus.values()) {
                assertThrows(IllegalStateException.class, () -> machine.transition(terminal, to));
            }
        }
    }
}

