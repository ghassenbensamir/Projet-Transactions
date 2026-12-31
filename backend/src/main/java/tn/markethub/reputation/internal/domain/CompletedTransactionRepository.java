package tn.markethub.reputation.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CompletedTransactionRepository extends JpaRepository<CompletedTransactionEntity, UUID> {

    Optional<CompletedTransactionEntity> findByKindAndReferenceId(String kind, UUID referenceId);
}

