package tn.markethub.reputation.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<ReviewEntity, UUID> {

    List<ReviewEntity> findByTargetUserIdOrderByCreatedAtDesc(UUID targetUserId);

    List<ReviewEntity> findByProductIdOrderByCreatedAtDesc(UUID productId);

    List<ReviewEntity> findByRentalItemIdOrderByCreatedAtDesc(UUID rentalItemId);

    boolean existsByAuthorIdAndOrderId(UUID authorId, UUID orderId);

    boolean existsByAuthorIdAndRentalId(UUID authorId, UUID rentalId);
}

