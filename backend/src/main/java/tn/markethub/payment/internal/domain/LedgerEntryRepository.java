package tn.markethub.payment.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntryEntity, UUID> {

    List<LedgerEntryEntity> findByPaymentId(UUID paymentId);

    @Query("SELECT COALESCE(SUM(l.amountCents), 0) FROM LedgerEntryEntity l WHERE l.paymentId = :paymentId AND l.account = :account")
    long sumByPaymentAndAccount(@Param("paymentId") UUID paymentId, @Param("account") String account);
}
