package tn.markethub.contract;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Public API of the contract module. The rental module asks the contract module to seal a
 * newly confirmed rental; it never manipulates PDF or signature data itself.
 */
public interface ContractFacade {

    ContractInfo createForRental(GenerateContractCommand command);

    record GenerateContractCommand(
            UUID rentalId,
            UUID renterId,
            UUID lenderId,
            String itemTitle,
            LocalDate startDate,
            LocalDate endDate,
            long rentCents,
            long depositCents,
            long platformFeeCents,
            long commissionCents
    ) {
    }

    record ContractInfo(
            UUID id,
            UUID rentalId,
            String contractNumber,
            UUID renterId,
            UUID lenderId,
            String sha256Hex,
            String certFingerprint,
            Instant signedAt,
            Instant tsaTime,
            boolean pdfAvailable,
            List<AcceptanceInfo> acceptances
    ) {
    }

    record AcceptanceInfo(UUID userId, Instant acceptedAt, String ipAddress) {
    }

    record VerificationCheck(String name, boolean valid, String detail) {
    }

    record VerificationResult(boolean valid, List<VerificationCheck> checks) {
    }
}

