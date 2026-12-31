package tn.markethub.payment.internal.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public class PaymentStateMachine {

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED = new EnumMap<>(PaymentStatus.class);

    static {
        ALLOWED.put(PaymentStatus.CREATED,
                EnumSet.of(PaymentStatus.PENDING, PaymentStatus.FAILED, PaymentStatus.CANCELLED));
        ALLOWED.put(PaymentStatus.PENDING,
                EnumSet.of(PaymentStatus.SUCCEEDED, PaymentStatus.FAILED,
                        PaymentStatus.CANCELLED, PaymentStatus.AUTHORIZED));
        ALLOWED.put(PaymentStatus.SUCCEEDED, EnumSet.of(PaymentStatus.REFUNDED));
        ALLOWED.put(PaymentStatus.AUTHORIZED, EnumSet.of(PaymentStatus.CAPTURED, PaymentStatus.RELEASED));
        ALLOWED.put(PaymentStatus.FAILED, EnumSet.noneOf(PaymentStatus.class));
        ALLOWED.put(PaymentStatus.CANCELLED, EnumSet.noneOf(PaymentStatus.class));
        ALLOWED.put(PaymentStatus.REFUNDED, EnumSet.noneOf(PaymentStatus.class));
        ALLOWED.put(PaymentStatus.CAPTURED, EnumSet.noneOf(PaymentStatus.class));
        ALLOWED.put(PaymentStatus.RELEASED, EnumSet.noneOf(PaymentStatus.class));
    }

    public boolean canTransition(PaymentStatus from, PaymentStatus to) {
        return from != null && to != null && ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public PaymentStatus transition(PaymentStatus from, PaymentStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException("Illegal payment transition from " + from + " to " + to);
        }
        return to;
    }
}

