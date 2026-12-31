package tn.markethub.catalog.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface RentalItemRepository extends JpaRepository<RentalItemEntity, UUID>,
        JpaSpecificationExecutor<RentalItemEntity> {

    List<RentalItemEntity> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
}
