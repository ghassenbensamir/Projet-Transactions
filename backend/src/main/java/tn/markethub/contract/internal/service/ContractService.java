package tn.markethub.contract.internal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.contract.ContractFacade;
import tn.markethub.contract.internal.domain.ContractAcceptanceEntity;
import tn.markethub.contract.internal.domain.ContractAcceptanceRepository;
import tn.markethub.contract.internal.domain.ContractEntity;
import tn.markethub.contract.internal.domain.ContractRepository;
import tn.markethub.contract.internal.pki.PkiService;
import tn.markethub.contract.internal.pki.SigningMaterial;
import tn.markethub.identity.UserDirectory;
import tn.markethub.identity.UserInfo;
import tn.markethub.shared.ApiException;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class ContractService implements ContractFacade {

    private static final Logger log = LoggerFactory.getLogger(ContractService.class);
    private static final DateTimeFormatter SIGNED_AT_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private final ContractRepository contractRepository;
    private final ContractAcceptanceRepository acceptanceRepository;
    private final UserDirectory userDirectory;
    private final PkiService pkiService;
    private final Clock clock;
    private final Path contractsDir;

    public ContractService(ContractRepository contractRepository,
                           ContractAcceptanceRepository acceptanceRepository,
                           UserDirectory userDirectory,
                           PkiService pkiService,
                           Clock clock,
                           @Value("${app.contracts.dir:./data/contracts}") String contractsDir) {
        this.contractRepository = contractRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.userDirectory = userDirectory;
        this.pkiService = pkiService;
        this.clock = clock;
        this.contractsDir = Path.of(contractsDir).toAbsolutePath().normalize();
    }

    @Override
    @Transactional
    public ContractInfo createForRental(GenerateContractCommand command) {
        return contractRepository.findByRentalId(command.rentalId())
                .map(this::toInfo)
                .orElseGet(() -> doCreate(command));
    }

    private ContractInfo doCreate(GenerateContractCommand command) {
        UserInfo renter = userDirectory.get(command.renterId());
        UserInfo lender = userDirectory.get(command.lenderId());
        Instant signedAt = Instant.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        UUID contractId = UUID.randomUUID();
        String contractNumber = "MH-" + Year.now(clock) + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        byte[] pdf;
        try {
            pdf = ContractPdfGenerator.generate(new ContractPdfGenerator.ContractPdfData(
                    contractNumber,
                    renter.fullName(), renter.email(),
                    lender.fullName(), lender.email(),
                    command.itemTitle(),
                    command.startDate(), command.endDate(),
                    command.rentCents(), command.depositCents(),
                    command.platformFeeCents(), command.commissionCents(),
                    SIGNED_AT_FORMAT.format(signedAt)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to generate the contract PDF", ex);
        }
        String sha256Hex = hex(sha256(pdf));
        SigningMaterial material = pkiService.material();
        byte[] hashBytes = sha256(pdf);
        String signatureB64;
        String tsaTokenB64;
        try {
            Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(material.signingKey());
            signer.update(hashBytes);
            signatureB64 = Base64.getEncoder().encodeToString(signer.sign());

            String tsaPayload = sha256Hex + "|" + signedAt;
            Signature tsa = Signature.getInstance("SHA256withRSA");
            tsa.initSign(material.tsaKey());
            tsa.update(tsaPayload.getBytes(StandardCharsets.UTF_8));
            tsaTokenB64 = Base64.getEncoder().encodeToString(tsa.sign());
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to sign the contract", ex);
        }
        String fingerprint = fingerprint(material.signingCert());
        String pdfFileName = contractId + ".pdf";
        try {
            Files.createDirectories(contractsDir);
            Files.write(contractsDir.resolve(pdfFileName), pdf);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to store the contract PDF", ex);
        }
        ContractEntity entity = new ContractEntity(
                contractId, command.rentalId(), contractNumber, command.renterId(), command.lenderId(),
                pdfFileName, sha256Hex, signatureB64, fingerprint, signedAt, tsaTokenB64, signedAt);
        ContractEntity saved = contractRepository.save(entity);
        log.info("Generated and signed contract {} for rental {}", contractNumber, command.rentalId());
        return toInfo(saved);
    }

    @Transactional(readOnly = true)
    public ContractInfo get(UUID contractId, UUID userId, boolean admin) {
        ContractEntity contract = requireAccessible(contractId, userId, admin);
        return toInfo(contract);
    }

    @Transactional(readOnly = true)
    public byte[] pdf(UUID contractId, UUID userId, boolean admin) {
        ContractEntity contract = requireAccessible(contractId, userId, admin);
        return readPdf(contract);
    }

    @Transactional(readOnly = true)
    public VerificationResult verify(UUID contractId, UUID userId, boolean admin) {
        ContractEntity contract = requireAccessible(contractId, userId, admin);
        SigningMaterial material = pkiService.material();
        List<VerificationCheck> checks = new ArrayList<>();

        byte[] pdf = null;
        try {
            pdf = readPdf(contract);
        } catch (Exception ex) {
            log.warn("Contract PDF missing for {}: {}", contractId, ex.getMessage());
        }
        boolean hashValid = false;
        String hashDetail;
        if (pdf == null) {
            hashDetail = "PDF file is missing";
        } else {
            String recomputed = hex(sha256(pdf));
            hashValid = recomputed.equalsIgnoreCase(contract.getSha256Hex());
            hashDetail = hashValid ? "SHA-256 of the PDF matches the signed hash"
                    : "SHA-256 of the PDF does not match the signed hash (document altered)";
        }
        checks.add(new VerificationCheck("hash", hashValid, hashDetail));

        boolean signatureValid;
        String signatureDetail;
        try {
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(material.signingCert().getPublicKey());
            verifier.update(HexFormat.of().parseHex(contract.getSha256Hex()));
            signatureValid = verifier.verify(Base64.getDecoder().decode(contract.getSignatureB64()));
            signatureDetail = signatureValid ? "RSA signature of the hash is valid"
                    : "RSA signature of the hash is invalid";
        } catch (Exception ex) {
            signatureValid = false;
            signatureDetail = "RSA signature verification failed: " + ex.getMessage();
        }
        checks.add(new VerificationCheck("signature", signatureValid, signatureDetail));

        boolean timestampValid;
        String timestampDetail;
        try {
            String payload = contract.getSha256Hex() + "|" + contract.getTsaTime();
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(material.tsaCert().getPublicKey());
            verifier.update(payload.getBytes(StandardCharsets.UTF_8));
            boolean tokenOk = verifier.verify(Base64.getDecoder().decode(contract.getTsaTokenB64()));
            boolean timesConsistent = contract.getTsaTime().equals(contract.getSignedAt());
            timestampValid = tokenOk && timesConsistent;
            timestampDetail = timestampValid ? "TSA token is valid and the timestamp is consistent"
                    : "TSA token or timestamp is invalid";
        } catch (Exception ex) {
            timestampValid = false;
            timestampDetail = "Timestamp verification failed: " + ex.getMessage();
        }
        checks.add(new VerificationCheck("timestamp", timestampValid, timestampDetail));

        boolean certificateValid;
        String certificateDetail;
        try {
            boolean signerValidity = withinValidity(material.signingCert(), contract.getSignedAt());
            boolean signerChain = verifyChain(material.signingChain());
            boolean fingerprintOk = fingerprint(material.signingCert())
                    .equalsIgnoreCase(contract.getCertFingerprint());
            boolean tsaValidity = withinValidity(material.tsaCert(), contract.getTsaTime());
            boolean tsaChain = verifyChain(material.tsaChain());
            certificateValid = signerValidity && signerChain && fingerprintOk && tsaValidity && tsaChain;
            if (!certificateValid) {
                certificateDetail = "Certificate control failed (signerValidity=" + signerValidity
                        + ", signerChain=" + signerChain + ", fingerprint=" + fingerprintOk
                        + ", tsaValidity=" + tsaValidity + ", tsaChain=" + tsaChain + ")";
            } else {
                certificateDetail = "Signer and TSA certificates are valid and chained to the test CA";
            }
        } catch (Exception ex) {
            certificateValid = false;
            certificateDetail = "Certificate verification failed: " + ex.getMessage();
        }
        checks.add(new VerificationCheck("certificate", certificateValid, certificateDetail));

        boolean overall = hashValid && signatureValid && timestampValid && certificateValid;
        return new VerificationResult(overall, checks);
    }

    @Transactional
    public AcceptanceInfo accept(UUID contractId, UUID userId, String ipAddress) {
        ContractEntity contract = requireAccessible(contractId, userId, false);
        return acceptanceRepository.findByContractIdAndUserId(contractId, userId)
                .map(this::toAcceptance)
                .orElseGet(() -> {
                    ContractAcceptanceEntity acceptance = new ContractAcceptanceEntity(
                            UUID.randomUUID(), contractId, userId, Instant.now(clock), ipAddress);
                    return toAcceptance(acceptanceRepository.save(acceptance));
                });
    }

    private ContractEntity requireAccessible(UUID contractId, UUID userId, boolean admin) {
        ContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> ApiException.notFound("Contract not found"));
        if (!admin && !contract.getRenterId().equals(userId) && !contract.getLenderId().equals(userId)) {
            throw ApiException.forbidden("This contract belongs to other parties");
        }
        return contract;
    }

    private byte[] readPdf(ContractEntity contract) {
        try {
            Path file = contractsDir.resolve(contract.getPdfPath());
            return Files.readAllBytes(file);
        } catch (Exception ex) {
            throw ApiException.notFound("Contract PDF not found");
        }
    }

    private ContractInfo toInfo(ContractEntity c) {
        boolean pdfAvailable = Files.exists(contractsDir.resolve(c.getPdfPath()));
        List<AcceptanceInfo> acceptances = acceptanceRepository.findByContractId(c.getId()).stream()
                .map(this::toAcceptance)
                .toList();
        return new ContractInfo(c.getId(), c.getRentalId(), c.getContractNumber(), c.getRenterId(),
                c.getLenderId(), c.getSha256Hex(), c.getCertFingerprint(), c.getSignedAt(),
                c.getTsaTime(), pdfAvailable, acceptances);
    }

    private AcceptanceInfo toAcceptance(ContractAcceptanceEntity a) {
        return new AcceptanceInfo(a.getUserId(), a.getAcceptedAt(), a.getIpAddress());
    }

    private static boolean withinValidity(X509Certificate certificate, Instant instant) {
        try {
            certificate.checkValidity(java.util.Date.from(instant));
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean verifyChain(List<X509Certificate> chain) {
        if (chain == null || chain.isEmpty()) {
            return false;
        }
        try {
            for (int i = 0; i < chain.size() - 1; i++) {
                chain.get(i).verify(chain.get(i + 1).getPublicKey());
            }
            X509Certificate root = chain.get(chain.size() - 1);
            root.verify(root.getPublicKey());
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }

    private static String fingerprint(X509Certificate certificate) {
        try {
            return hex(sha256(certificate.getEncoded()));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute certificate fingerprint", ex);
        }
    }
}
