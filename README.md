# MarketHub — marketplace et location entre particuliers

MarketHub est un monolithe modulaire Spring Boot (Java 21) avec un front Angular 22 + Material,
une base PostgreSQL 16 pilotée par Flyway, des paiements **Stripe Checkout en mode test**,
des contrats de location **signés électroniquement (RSA + horodatage TSA simulé)** et un déploiement
**HTTPS** via docker-compose (nginx + TLS).

## Fonctionnalités

| Domaine | Ce qui est fait |
|---|---|
| Comptes | Inscription acheteur / vendeur / loueur, validation admin des comptes vendeur-loueur, Argon2id, JWT court (15 min) + refresh token en cookie HttpOnly tournant (7 j) |
| Catalogue | Boutiques, produits (CRUD vendeur), objets louables (CRUD loueur), catégories, recherche plein texte français (tsvector + GIN), filtres prix/catégorie, pagination |
| Achat | Panier serveur, acceptation des CGV horodatée, décrément atomique du stock (anti-survente), réservation de stock avec expiration 30 min, machine à états de commande, commission par ligne |
| Paiement | Stripe Checkout hébergé (aucune donnée carte), webhook vérifié (HMAC), idempotence par `event_id`, grand livre interne (commission plateforme / part vendeur), remboursement admin |
| Location | Calendrier de disponibilités, contrainte SQL d'exclusion (anti-chevauchement en base), loyer + **caution en pré-autorisation** (2 sessions distinctes), remise/retour, litige admin (capture partielle ou libération), durée max 7 jours |
| Contrat | PDF généré, haché SHA-256, signé RSA (clé plateforme), jeton TSA, page de **vérification** (4 contrôles) + acceptations des parties (date + IP) |
| Réputation | Avis 1–5 réservés aux transactions terminées, un avis unique par transaction et par auteur, **moyenne bayésienne** configurable |
| Admin | Validation/suspension des comptes, taux de commission et paramètres, litiges, remboursement |

## Démarrage rapide (docker compose)

Prérequis : Docker Desktop, OpenSSL (inclus avec Git Bash), un navigateur.

```bash
git clone <repo> && cd markethub

# 1. Variables d'environnement (à adapter, jamais commitées)
cp .env.example .env
#    - JWT_SECRET : openssl rand -base64 48
#    - STRIPE_SECRET_KEY / STRIPE_WEBHOOK_SECRET : clés de TEST du dashboard Stripe
#    - PKI_SIGNING_PASSWORD / PKI_TSA_PASSWORD : mots de passe des keystores

# 2. PKI de test (signature des contrats)
./infra/pki/generate-pki.sh

# 3. HTTPS local de confiance (optionnel mais recommandé)
#    Voir infra/pki/generate-mkcert.md ; à défaut : ./infra/certs/generate-selfsigned.sh

# 4. Démarrage
docker compose up --build
```

L'application est servie sur **https://localhost** (redirection automatique depuis http).

## Comptes de test

Compte administrateur créé au démarrage depuis `ADMIN_EMAIL` / `ADMIN_PASSWORD`.
Avec le profil `demo` (`SPRING_PROFILES_ACTIVE=demo` dans `.env`), ces comptes sont créés :

| Rôle | Email | Mot de passe |
|---|---|---|
| Acheteur | `buyer@markethub.local` | `Demo1234!` |
| Vendeur | `seller@markethub.local` | `Demo1234!` |
| Loueur | `lender@markethub.local` | `Demo1234!` |

## Cartes de test Stripe

| Carte | Effet |
|---|---|
| `4242 4242 4242 4242` | Paiement accepté |
| `4000 0000 0000 0002` | Paiement refusé (`payment_intent.payment_failed` → stock restitué) |
| `4000 0000 0000 9995` | Fonds insuffisants |
| Expiration / CVC | N'importe quelle date future et n'importe quel CVC à 3 chiffres |

Les montants sont en **EUR** (le dinar tunisien n'est pas supporté par Stripe) et stockés en **centimes** (BIGINT).

## Webhooks Stripe en local

```bash
stripe listen --forward-to https://localhost/api/webhooks/stripe
# puis copier le whsec_... affiché dans STRIPE_WEBHOOK_SECRET du .env et redémarrer le backend
```

Déclencher un paiement refusé ou un succès depuis l'interface ; l'événement apparaît dans les logs
`stripe listen` et le statut de la commande/location est mis à jour par le backend.

## Lancer les tests

```bash
cd backend
mvn test        # unitaires + intégration (Testcontainers PostgreSQL requis : Docker doit tourner)
```

Zones couvertes : machine à états commande/location/paiement (toutes les transitions),
signature de webhook invalide, doublon d'événement, paiement refusé (stock restitué),
deux achats concurrents du dernier article (threads), chevauchement de réservation refusé,
jours adjacents acceptés, contrat valide puis invalide après altération d'un octet,
avis refusé sans transaction terminée, contrôles d'accès 401/403, modularité (`ApplicationModules.verify()`).

## API et documentation

- Swagger UI : <https://localhost/swagger-ui.html> (ou <http://localhost:8080/swagger-ui.html>)
- Spec OpenAPI : `docs/openapi.json` (régénérable via `curl http://localhost:8080/v3/api-docs`)
- Erreurs au format `application/problem+json` (RFC 7807)

## Structure du dépôt

```
backend/    Spring Boot modulaire (shared, identity, catalog, ordering, payment, rental, contract, reputation, admin)
frontend/   Angular 22 + Material (standalone, signals)
infra/      Dockerfiles, nginx (TLS), scripts PKI OpenSSL, mkcert
docs/       DECISIONS.md, dossier de justification (chapitres 1-6), scénario vidéo, spec OpenAPI
docker-compose.yml
```

## Notes de sécurité

- Aucune donnée de carte ne transite par l'application : page de paiement hébergée par Stripe.
- Webhook : corps brut lu en `String`, signature vérifiée avec `Webhook.constructEvent`, `event_id`
  inséré **avant** traitement (doublon ignoré, réponse 200).
- Refresh token : haché SHA-256 en base, rotation à chaque usage, révocation à la déconnexion,
  cookie `HttpOnly; Secure; SameSite=Strict` limité au chemin `/api/auth`.
- Jeton d'accès conservé **en mémoire** côté Angular (jamais dans `localStorage`).
- Contrôles d'accès : `@PreAuthorize` par rôle **et** vérification de propriété (un vendeur ne modifie
  que ses produits, un utilisateur ne lit que ses commandes/locations/contrats).
- HTTPS : TLS 1.2/1.3 uniquement, HSTS, redirection 80 → 443 (nginx).

