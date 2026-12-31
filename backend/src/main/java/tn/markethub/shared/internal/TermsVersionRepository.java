package tn.markethub.shared.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TermsVersionRepository extends JpaRepository<TermsVersionEntity, UUID> {

    Optional<TermsVersionEntity> findFirstByKindOrderByPublishedAtDesc(String kind);

    List<TermsVersionEntity> findAllByOrderByPublishedAtDesc();
}

