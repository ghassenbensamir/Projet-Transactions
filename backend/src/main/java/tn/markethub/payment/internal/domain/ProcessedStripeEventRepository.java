package tn.markethub.payment.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface ProcessedStripeEventRepository extends JpaRepository<ProcessedStripeEventEntity, String> {

    /**
     * Atomic insert that ignores duplicates (ON CONFLICT DO NOTHING), returning 0 when the event was
     * already processed. The row is claimed before any business processing.
     */
    @Modifying
    @Query(value = """
            INSERT INTO processed_stripe_event (event_id, type, processed_at, created_at, updated_at)
            VALUES (:eventId, :type, :processedAt, now(), now())
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("eventId") String eventId,
                       @Param("type") String type,
                       @Param("processedAt") Instant processedAt);
}

