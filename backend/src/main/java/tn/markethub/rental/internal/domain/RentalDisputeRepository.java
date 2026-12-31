package tn.markethub.rental.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RentalDisputeRepository extends JpaRepository<RentalDisputeEntity, UUID> {

    List<RentalDisputeEntity> findByStatusOrderByCreatedAtAsc(String status);

    List<RentalDisputeEntity> findAllByOrderByCreatedAtDesc();
}
