package tn.markethub.rental.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RentalRepository extends JpaRepository<RentalEntity, UUID> {

    List<RentalEntity> findByRenterIdOrderByCreatedAtDesc(UUID renterId);

    List<RentalEntity> findByLenderIdOrderByCreatedAtDesc(UUID lenderId);

    List<RentalEntity> findByStatusAndCreatedAtBefore(RentalStatus status, Instant before);

    @Query("""
            SELECT r FROM RentalEntity r
            WHERE r.itemId = :itemId
              AND r.status IN :statuses
              AND r.startDate <= :to
              AND r.endDate >= :from
            ORDER BY r.startDate ASC
            """)
    List<RentalEntity> findOverlapping(@Param("itemId") UUID itemId,
                                       @Param("from") LocalDate from,
                                       @Param("to") LocalDate to,
                                       @Param("statuses") Collection<RentalStatus> statuses);
}

