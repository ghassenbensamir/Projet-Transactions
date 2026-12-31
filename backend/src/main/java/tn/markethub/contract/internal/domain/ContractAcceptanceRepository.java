package tn.markethub.contract.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContractAcceptanceRepository extends JpaRepository<ContractAcceptanceEntity, UUID> {

    List<ContractAcceptanceEntity> findByContractId(UUID contractId);

    Optional<ContractAcceptanceEntity> findByContractIdAndUserId(UUID contractId, UUID userId);
}

