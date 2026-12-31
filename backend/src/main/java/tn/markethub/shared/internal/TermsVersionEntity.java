package tn.markethub.shared.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "terms_version")
public class TermsVersionEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "kind", nullable = false)
    private String kind;

    @Column(name = "version", nullable = false)
    private String version;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "published_at", nullable = false)
    private Instant publishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TermsVersionEntity() {
    }

    public UUID getId() {
        return id;
    }

    public String getKind() {
        return kind;
    }

    public String getVersion() {
        return version;
    }

    public String getContent() {
        return content;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}

