-- MarketHub core schema: identity, categories, terms and platform settings.
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE app_user (
    id            UUID PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(255) NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE user_role (
    user_id UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    role    VARCHAR(20) NOT NULL,
    PRIMARY KEY (user_id, role)
);

CREATE TABLE refresh_token (
    id          UUID PRIMARY KEY,
    user_id     UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash  VARCHAR(128) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ  NOT NULL,
    revoked_at  TIMESTAMPTZ,
    replaced_by UUID,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_refresh_token_user ON refresh_token (user_id);

CREATE TABLE category (
    id         UUID PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    slug       VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE terms_version (
    id           UUID PRIMARY KEY,
    kind         VARCHAR(20)  NOT NULL,
    version      VARCHAR(50)  NOT NULL,
    content      TEXT         NOT NULL,
    published_at TIMESTAMPTZ  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_terms_kind_version UNIQUE (kind, version)
);

CREATE TABLE platform_setting (
    key        VARCHAR(100) PRIMARY KEY,
    value      VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

INSERT INTO category (id, name, slug) VALUES
    ('11111111-1111-1111-1111-111111111101', 'Électronique', 'electronique'),
    ('11111111-1111-1111-1111-111111111102', 'Maison', 'maison'),
    ('11111111-1111-1111-1111-111111111103', 'Mode', 'mode'),
    ('11111111-1111-1111-1111-111111111104', 'Sport', 'sport'),
    ('11111111-1111-1111-1111-111111111105', 'Outils', 'outils'),
    ('11111111-1111-1111-1111-111111111106', 'Livres', 'livres');

INSERT INTO terms_version (id, kind, version, content, published_at) VALUES
    ('22222222-2222-2222-2222-222222222201', 'CGV', '1.0',
     'Conditions générales de vente MarketHub (version 1.0). Le vendeur s''engage à expédier le bien vendu dans les meilleurs délais. La plateforme perçoit une commission sur chaque transaction et agit comme intermédiaire de paiement. Le prix affiché est la somme totale due par l''acheteur. Les données de carte bancaire ne sont jamais stockées par MarketHub : le paiement est traité sur une page hébergée par Stripe.',
     now()),
    ('22222222-2222-2222-2222-222222222202', 'CGU', '1.0',
     'Conditions générales d''utilisation MarketHub (version 1.0). L''utilisateur s''engage à fournir des informations exactes et à utiliser la plateforme conformément à la loi. Les comptes vendeurs et loueurs sont soumis à validation par l''administration. La signature électronique des contrats de location est réalisée par la plateforme et toute modification du document PDF invalide la signature.',
     now());

INSERT INTO platform_setting (key, value) VALUES
    ('order.commission.rate', '0.10'),
    ('rental.commission.rate', '0.10'),
    ('rental.service_fee.rate', '0.05'),
    ('review.bayesian.c', '5'),
    ('review.bayesian.m', '3.5');

