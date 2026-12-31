-- Payment: Stripe sessions, idempotent webhook processing and internal ledger.
CREATE TABLE payment (
    id                       UUID PRIMARY KEY,
    kind                     VARCHAR(20)  NOT NULL,
    order_id                 UUID,
    rental_id                UUID,
    stripe_session_id        VARCHAR(255),
    stripe_payment_intent_id VARCHAR(255),
    status                   VARCHAR(20)  NOT NULL,
    amount_cents             BIGINT       NOT NULL CHECK (amount_cents >= 0),
    currency                 VARCHAR(3)   NOT NULL DEFAULT 'EUR',
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_payment_order ON payment (order_id);
CREATE INDEX idx_payment_rental ON payment (rental_id);
CREATE INDEX idx_payment_session ON payment (stripe_session_id);
CREATE INDEX idx_payment_intent ON payment (stripe_payment_intent_id);

CREATE TABLE processed_stripe_event (
    event_id     VARCHAR(255) PRIMARY KEY,
    type         VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE ledger_entry (
    id           UUID PRIMARY KEY,
    payment_id   UUID         NOT NULL REFERENCES payment (id),
    account      VARCHAR(100) NOT NULL,
    amount_cents BIGINT       NOT NULL,
    reason       VARCHAR(100) NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_ledger_payment ON ledger_entry (payment_id);
CREATE INDEX idx_ledger_account ON ledger_entry (account);

