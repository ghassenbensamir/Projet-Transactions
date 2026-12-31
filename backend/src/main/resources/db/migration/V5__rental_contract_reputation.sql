-- Rental, signed contracts, and reputation.
CREATE TABLE rental (
    id                  UUID PRIMARY KEY,
    item_id             UUID        NOT NULL REFERENCES rental_item (id),
    renter_id           UUID        NOT NULL REFERENCES app_user (id),
    lender_id           UUID        NOT NULL REFERENCES app_user (id),
    start_date          DATE        NOT NULL,
    end_date            DATE        NOT NULL,
    status              VARCHAR(30) NOT NULL,
    rent_cents          BIGINT      NOT NULL CHECK (rent_cents >= 0),
    deposit_cents       BIGINT      NOT NULL CHECK (deposit_cents >= 0),
    platform_fee_cents  BIGINT      NOT NULL CHECK (platform_fee_cents >= 0),
    commission_cents    BIGINT      NOT NULL CHECK (commission_cents >= 0),
    deposit_status      VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    rent_payment_id     UUID,
    deposit_payment_id  UUID,
    deposit_checkout_url VARCHAR(1000),
    contract_id         UUID,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT rental_valid_dates CHECK (start_date <= end_date),
    CONSTRAINT rental_no_overlap EXCLUDE USING gist (
        item_id WITH =,
        daterange(start_date, end_date, '[]') WITH &&
    ) WHERE (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'ACTIVE'))
);

CREATE INDEX idx_rental_renter ON rental (renter_id);
CREATE INDEX idx_rental_lender ON rental (lender_id);
CREATE INDEX idx_rental_item_dates ON rental (item_id, start_date, end_date);

CREATE TABLE rental_dispute (
    id            UUID PRIMARY KEY,
    rental_id     UUID        NOT NULL REFERENCES rental (id) ON DELETE CASCADE,
    opened_by     UUID        NOT NULL REFERENCES app_user (id),
    reason        TEXT,
    status        VARCHAR(20) NOT NULL,
    resolution    VARCHAR(20),
    capture_cents BIGINT,
    resolved_by   UUID,
    resolved_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_dispute_rental ON rental_dispute (rental_id);
CREATE INDEX idx_dispute_status ON rental_dispute (status);

CREATE TABLE contract (
    id               UUID PRIMARY KEY,
    rental_id        UUID         NOT NULL UNIQUE REFERENCES rental (id),
    contract_number  VARCHAR(50)  NOT NULL UNIQUE,
    renter_id        UUID         NOT NULL,
    lender_id        UUID         NOT NULL,
    pdf_path         VARCHAR(500) NOT NULL,
    sha256_hex       VARCHAR(64)  NOT NULL,
    signature_b64    TEXT         NOT NULL,
    cert_fingerprint VARCHAR(128) NOT NULL,
    signed_at        TIMESTAMPTZ  NOT NULL,
    tsa_token_b64    TEXT         NOT NULL,
    tsa_time         TIMESTAMPTZ  NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE contract_acceptance (
    id          UUID PRIMARY KEY,
    contract_id UUID        NOT NULL REFERENCES contract (id) ON DELETE CASCADE,
    user_id     UUID        NOT NULL,
    accepted_at TIMESTAMPTZ NOT NULL,
    ip_address  VARCHAR(64),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_acceptance_contract_user UNIQUE (contract_id, user_id)
);

CREATE TABLE completed_transaction (
    id              UUID PRIMARY KEY,
    kind            VARCHAR(20) NOT NULL,
    reference_id    UUID        NOT NULL,
    actor_a_id      UUID        NOT NULL,
    actor_b_id      UUID        NOT NULL,
    product_id      UUID,
    rental_item_id  UUID,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_completed_transaction UNIQUE (kind, reference_id)
);

CREATE TABLE review (
    id             UUID PRIMARY KEY,
    author_id      UUID         NOT NULL,
    target_user_id UUID         NOT NULL,
    order_id       UUID,
    rental_id      UUID,
    product_id     UUID,
    rental_item_id UUID,
    rating         INTEGER      NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment        TEXT,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX review_unique_author_order ON review (author_id, order_id) WHERE order_id IS NOT NULL;
CREATE UNIQUE INDEX review_unique_author_rental ON review (author_id, rental_id) WHERE rental_id IS NOT NULL;
CREATE INDEX idx_review_target ON review (target_user_id);
CREATE INDEX idx_review_product ON review (product_id);
CREATE INDEX idx_review_rental_item ON review (rental_item_id);
