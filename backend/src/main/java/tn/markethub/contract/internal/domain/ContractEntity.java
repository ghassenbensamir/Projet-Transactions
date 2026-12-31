package tn.markethub.contract.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "contract")
public class ContractEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "rental_id", nullable = false, unique = true)
    private UUID rentalId;

    @Column(name = "contract_number", nullable = false, unique = true, length = 50)
    private String contractNumber;

    @Column(name = "renter_id", nullable = false)
    private UUID renterId;

    @Column(name = "lender_id", nullable = false)
    private UUID lenderId;

    @Column(name = "pdf_path", nullable = false, length = 500)
    private String pdfPath;

    @Column(name = "sha256_hex", nullable = false, length = 64)
    private String sha256Hex;

    @Column(name = "signature_b64", nullable = false, columnDefinition = "text")
    private String signatureB64;

    @Column(name = "cert_fingerprint", nullable = false, length = 128)
    private String certFingerprint;

    @Column(name = "signed_at", nullable = false)
    private Instant signedAt;

    @Column(name = "tsa_token_b64", nullable = false, columnDefinition = "text")
    private String tsaTokenB64;

    @Column(name = "tsa_time", nullable = false)
    private Instant tsaTime;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ContractEntity() {
    }

    public ContractEntity(UUID id, UUID rentalId, String contractNumber, UUID renterId, UUID lenderId,
                          String pdfPath, String sha256Hex, String signatureB64, String certFingerprint,
                          Instant signedAt, String tsaTokenB64, Instant tsaTime) {
        this.id = id;
        this.rentalId = rentalId;
        this.contractNumber = contractNumber;
        this.renterId = renterId;
        this.lenderId = lenderId;
        this.pdfPath = pdfPath;
        this.sha256Hex = sha256Hex;
        this.signatureB64 = signatureB64;
        this.certFingerprint = certFingerprint;
        this.signedAt = signedAt;
        this.tsaTokenB64 = tsaTokenB64;
        this.tsaTime = tsaTime;
    }

    public UUID getId() {
        return id;
    }

    public UUID getRentalId() {
        return rentalId;
    }

    public String getContractNumber() {
        return contractNumber;
    }

    public UUID getRenterId() {
        return renterId;
    }

    public UUID getLenderId() {
        return lenderId;
    }

    public String getPdfPath() {
        return pdfPath;
    }

    public String getSha256Hex() {
        return sha256Hex;
    }

    public String getSignatureB64() {
        return signatureB64;
    }

    public String getCertFingerprint() {
        return certFingerprint;
    }

    public Instant getSignedAt() {
        return signedAt;
    }

    public String getTsaTokenB64() {
        return tsaTokenB64;
    }

    public Instant getTsaTime() {
        return tsaTime;
    }
}

