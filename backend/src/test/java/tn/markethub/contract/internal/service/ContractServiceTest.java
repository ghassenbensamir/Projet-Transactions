package tn.markethub.contract.internal.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tn.markethub.contract.ContractFacade.ContractInfo;
import tn.markethub.contract.ContractFacade.GenerateContractCommand;
import tn.markethub.contract.ContractFacade.VerificationResult;
import tn.markethub.contract.internal.domain.ContractAcceptanceRepository;
import tn.markethub.contract.internal.domain.ContractEntity;
import tn.markethub.contract.internal.domain.ContractRepository;
import tn.markethub.contract.internal.pki.PkiService;
import tn.markethub.identity.UserDirectory;
import tn.markethub.identity.UserInfo;
import tn.markethub.identity.UserRole;
import tn.markethub.identity.UserStatus;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContractServiceTest {

    @TempDir
    Path tempDir;

    @Mock
    ContractRepository contractRepository;
    @Mock
    ContractAcceptanceRepository acceptanceRepository;
    @Mock
    UserDirectory userDirectory;

    ContractService service;
    UUID renterId;
    UUID lenderId;
    GenerateContractCommand command;

    @BeforeEach
    void setUp() {
        Path pkiDir = tempDir.resolve("pki");
        PkiService pkiService = new PkiService(
                pkiDir.resolve("signing.p12").toString(), "test-password",
                pkiDir.resolve("tsa.p12").toString(), "test-password", true);
        service = new ContractService(contractRepository, acceptanceRepository, userDirectory,
                pkiService, Clock.systemUTC(), tempDir.resolve("contracts").toString());
        renterId = UUID.randomUUID();
        lenderId = UUID.randomUUID();
        command = new GenerateContractCommand(UUID.randomUUID(), renterId, lenderId, "Appareil photo",
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(2),
                4000, 10000, 200, 400);
        when(userDirectory.get(renterId)).thenReturn(new UserInfo(
                renterId, "renter@test.local", "Renter Name", UserStatus.ACTIVE, Set.of(UserRole.BUYER)));
        when(userDirectory.get(lenderId)).thenReturn(new UserInfo(
                lenderId, "lender@test.local", "Lender Name", UserStatus.ACTIVE, Set.of(UserRole.LENDER)));
        when(contractRepository.findByRentalId(any())).thenReturn(Optional.empty());
        when(contractRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(acceptanceRepository.findByContractId(any())).thenReturn(List.of());
    }

    @Test
    void generatedContractIsValidAndAlteredByteInvalidatesIt() throws Exception {
        ContractInfo info = service.createForRental(command);
        ContractEntity entity = captureSavedEntity();
        when(contractRepository.findById(info.id())).thenReturn(Optional.of(entity));

        VerificationResult valid = service.verify(info.id(), renterId, false);
        assertTrue(valid.valid(), valid.toString());
        assertEquals(4, valid.checks().size());

        Path pdf = tempDir.resolve("contracts").resolve(entity.getPdfPath());
        byte[] original = Files.readAllBytes(pdf);
        byte[] altered = original.clone();
        altered[altered.length / 2] ^= 0x01;
        Files.write(pdf, altered);

        VerificationResult tampered = service.verify(info.id(), renterId, false);
        assertFalse(tampered.valid());
        assertFalse(tampered.checks().stream().filter(c -> c.name().equals("hash")).findFirst()
                .orElseThrow().valid());
        // The signature still verifies the stored hash: only the PDF integrity check fails.
        assertTrue(tampered.checks().stream().filter(c -> c.name().equals("signature")).findFirst()
                .orElseThrow().valid());
    }

    @Test
    void invalidTimestampTokenIsDetected() {
        ContractInfo info = service.createForRental(command);
        ContractEntity entity = captureSavedEntity();
        when(contractRepository.findById(info.id())).thenReturn(Optional.of(entity));
        ReflectionTestUtils.setField(entity, "tsaTokenB64",
                Base64.getEncoder().encodeToString(new byte[]{1, 2, 3, 4}));

        VerificationResult result = service.verify(info.id(), renterId, false);
        assertFalse(result.valid());
        assertFalse(result.checks().stream().filter(c -> c.name().equals("timestamp")).findFirst()
                .orElseThrow().valid());
    }

    @Test
    void otherUsersCannotAccessTheContract() {
        ContractInfo info = service.createForRental(command);
        ContractEntity entity = captureSavedEntity();
        when(contractRepository.findById(info.id())).thenReturn(Optional.of(entity));
        org.junit.jupiter.api.Assertions.assertThrows(
                tn.markethub.shared.ApiException.class,
                () -> service.get(info.id(), UUID.randomUUID(), false));
    }

    private ContractEntity captureSavedEntity() {
        ArgumentCaptor<ContractEntity> captor = ArgumentCaptor.forClass(ContractEntity.class);
        org.mockito.Mockito.verify(contractRepository).save(captor.capture());
        return captor.getValue();
    }
}
