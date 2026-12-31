package tn.markethub.ordering.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrderEntity, UUID> {

    List<CustomerOrderEntity> findByBuyerIdOrderByCreatedAtDesc(UUID buyerId);

    List<CustomerOrderEntity> findByStatusAndCreatedAtBefore(OrderStatus status, Instant before);
}

