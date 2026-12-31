package tn.markethub.rental.internal.domain;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RentalStateMachineTest {

    private final RentalStateMachine machine = new RentalStateMachine();

    private static final Map<RentalStatus, Set<RentalStatus>> LEGAL = Map.of(
            RentalStatus.PENDING_PAYMENT, EnumSet.of(RentalStatus.CONFIRMED, RentalStatus.CANCELLED),
            RentalStatus.CONFIRMED, EnumSet.of(RentalStatus.ACTIVE, RentalStatus.CANCELLED),
            RentalStatus.ACTIVE, EnumSet.of(RentalStatus.RETURNED),
            RentalStatus.RETURNED, EnumSet.of(RentalStatus.COMPLETED, RentalStatus.DISPUTED),
            RentalStatus.DISPUTED, EnumSet.of(RentalStatus.COMPLETED),
            RentalStatus.COMPLETED, EnumSet.noneOf(RentalStatus.class),
            RentalStatus.CANCELLED, EnumSet.noneOf(RentalStatus.class)
    );

    @Test
    void validatesAllRentalTransitions() {
        for (RentalStatus from : RentalStatus.values()) {
            for (RentalStatus to : RentalStatus.values()) {
                if (LEGAL.get(from).contains(to)) {
                    assertEquals(to, machine.transition(from, to));
                } else {
                    assertFalse(machine.canTransition(from, to));
                    assertThrows(IllegalStateException.class, () -> machine.transition(from, to));
                }
            }
        }
    }
}

