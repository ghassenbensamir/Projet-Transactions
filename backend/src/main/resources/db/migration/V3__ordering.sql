-- Ordering: server-side cart, orders, order lines and stock reservations.
CREATE TABLE cart_item (
    id         UUID PRIMARY KEY,
    user_id    UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    product_id UUID         NOT NULL REFERENCES product (id) ON DELETE CASCADE,
    quantity   INTEGER      NOT NULL CHECK (quantity > 0),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_cart_user_product UNIQUE (user_id, product_id)
);

CREATE TABLE customer_order (
    id                UUID PRIMARY KEY,
    buyer_id          UUID        NOT NULL REFERENCES app_user (id),
    status            VARCHAR(30) NOT NULL,
    total_cents       BIGINT      NOT NULL CHECK (total_cents >= 0),
    commission_cents  BIGINT      NOT NULL CHECK (commission_cents >= 0),
    terms_version_id  UUID        NOT NULL REFERENCES terms_version (id),
    terms_accepted_at TIMESTAMPTZ NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_order_buyer ON customer_order (buyer_id);
CREATE INDEX idx_order_status ON customer_order (status);

CREATE TABLE order_line (
    id               UUID PRIMARY KEY,
    order_id         UUID         NOT NULL REFERENCES customer_order (id) ON DELETE CASCADE,
    product_id       UUID         NOT NULL REFERENCES product (id),
    shop_id          UUID         NOT NULL,
    seller_id        UUID         NOT NULL,
    title            VARCHAR(200) NOT NULL,
    unit_price_cents BIGINT       NOT NULL CHECK (unit_price_cents >= 0),
    quantity         INTEGER      NOT NULL CHECK (quantity > 0),
    commission_cents BIGINT       NOT NULL DEFAULT 0 CHECK (commission_cents >= 0),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_order_line_order ON order_line (order_id);
CREATE INDEX idx_order_line_seller ON order_line (seller_id);

CREATE TABLE stock_reservation (
    id          UUID PRIMARY KEY,
    order_id    UUID        NOT NULL REFERENCES customer_order (id) ON DELETE CASCADE,
    product_id  UUID        NOT NULL,
    quantity    INTEGER     NOT NULL CHECK (quantity > 0),
    expires_at  TIMESTAMPTZ NOT NULL,
    released_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_reservation_order_product UNIQUE (order_id, product_id)
);

CREATE INDEX idx_reservation_expires ON stock_reservation (expires_at);

