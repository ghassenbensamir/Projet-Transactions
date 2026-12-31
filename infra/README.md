# Infrastructure MarketHub

## Contenu

- `backend.Dockerfile` — image Spring Boot multi-étapes (build Maven → JRE 21).
- `frontend.Dockerfile` — image Angular (build Node → nginx qui sert le SPA et proxifie `/api`).
- `nginx/nginx.conf` — reverse proxy : TLS 1.2/1.3, HSTS, redirection 80 → 443, proxy `/api` → backend.
- `pki/generate-pki.sh` — PKI de test OpenSSL (CA, clé de signature, TSA, keystores PKCS12).
- `certs/` — certificats HTTPS locaux (mkcert), ignorés par Git.

## Démarrage complet

```bash
cp .env.example .env            # renseigner JWT_SECRET, clés Stripe test, mots de passe PKI
./infra/pki/generate-pki.sh     # crée infra/pki/signing.p12 et infra/pki/tsa.p12
# (optionnel, recommandé) certificat navigateur de confiance :
mkcert -install && mkcert -cert-file infra/certs/localhost.pem -key-file infra/certs/localhost-key.pem localhost
docker compose up --build
```

L'application est servie sur https://localhost (redirection automatique depuis http://localhost).

