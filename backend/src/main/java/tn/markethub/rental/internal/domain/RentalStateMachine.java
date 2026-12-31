package tn.markethub.rental.internal.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Single place where rental status transitions are validated.
 */
public class RentalStateMachine {

    private static final Map<RentalStatus, Set<RentalStatus>> ALLOWED = new EnumMap<>(RentalStatus.class);

    static {
        ALLOWED.put(RentalStatus.PENDING_PAYMENT, EnumSet.of(RentalStatus.CONFIRMED, RentalStatus.CANCELLED));
        ALLOWED.put(RentalStatus.CONFIRMED, EnumSet.of(RentalStatus.ACTIVE, RentalStatus.CANCELLED));
        ALLOWED.put(RentalStatus.ACTIVE, EnumSet.of(RentalStatus.RETURNED));
        ALLOWED.put(RentalStatus.RETURNED, EnumSet.of(RentalStatus.COMPLETED, RentalStatus.DISPUTED));
        ALLOWED.put(RentalStatus.DISPUTED, EnumSet.of(RentalStatus.COMPLETED));
        ALLOWED.put(RentalStatus.COMPLETED, EnumSet.noneOf(RentalStatus.class));
        ALLOWED.put(RentalStatus.CANCELLED, EnumSet.noneOf(RentalStatus.class));
    }

    public boolean canTransition(RentalStatus from, RentalStatus to) {
        return from != null && to != null && ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public RentalStatus transition(RentalStatus from, RentalStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException("Illegal rental transition from " + from + " to " + to);
        }
        return to;
    }
}

