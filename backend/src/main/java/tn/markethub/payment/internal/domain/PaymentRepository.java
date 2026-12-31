package tn.markethub.payment.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.markethub.shared.PaymentKind;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<PaymentEntity, UUID> {

    Optional<PaymentEntity> findByStripeSessionId(String stripeSessionId);

    Optional<PaymentEntity> findByStripePaymentIntentId(String stripePaymentIntentId);

    Optional<PaymentEntity> findFirstByKindAndOrderIdOrderByCreatedAtDesc(PaymentKind kind, UUID orderId);

    Optional<PaymentEntity> findFirstByKindAndRentalIdOrderByCreatedAtDesc(PaymentKind kind, UUID rentalId);

    List<PaymentEntity> findByKindAndOrderIdAndStatusIn(PaymentKind kind, UUID orderId, Collection<PaymentStatus> statuses);

    List<PaymentEntity> findByKindInAndRentalIdAndStatusIn(Collection<PaymentKind> kinds, UUID rentalId,
                                                           Collection<PaymentStatus> statuses);
}
