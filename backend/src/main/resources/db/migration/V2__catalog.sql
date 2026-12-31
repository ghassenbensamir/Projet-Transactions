-- Catalog: shops, products, rental items and full-text search.
CREATE TABLE shop (
    id          UUID PRIMARY KEY,
    owner_id    UUID         NOT NULL REFERENCES app_user (id),
    name        VARCHAR(200) NOT NULL,
    description TEXT,
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_shop_owner ON shop (owner_id);

CREATE TABLE product (
    id            UUID PRIMARY KEY,
    shop_id       UUID         NOT NULL REFERENCES shop (id) ON DELETE CASCADE,
    category_id   UUID         REFERENCES category (id),
    title         VARCHAR(200) NOT NULL,
    description   TEXT,
    price_cents   BIGINT       NOT NULL CHECK (price_cents >= 0),
    stock         INTEGER      NOT NULL CHECK (stock >= 0),
    version       BIGINT       NOT NULL DEFAULT 0,
    image_url     VARCHAR(500),
    search_vector tsvector GENERATED ALWAYS AS (
        to_tsvector('french', coalesce(title, '') || ' ' || coalesce(description, ''))
    ) STORED,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_product_search ON product USING GIN (search_vector);
CREATE INDEX idx_product_category ON product (category_id);
CREATE INDEX idx_product_shop ON product (shop_id);

CREATE TABLE rental_item (
    id                UUID PRIMARY KEY,
    owner_id          UUID         NOT NULL REFERENCES app_user (id),
    category_id       UUID         REFERENCES category (id),
    title             VARCHAR(200) NOT NULL,
    description       TEXT,
    daily_price_cents BIGINT       NOT NULL CHECK (daily_price_cents >= 0),
    deposit_cents     BIGINT       NOT NULL CHECK (deposit_cents >= 0),
    status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    image_url         VARCHAR(500),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_rental_item_owner ON rental_item (owner_id);
CREATE INDEX idx_rental_item_category ON rental_item (category_id);
