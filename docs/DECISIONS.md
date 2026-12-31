# Journal des décisions d'implémentation

Chaque entrée suit le format : **décision — option la plus simple retenue quand le plan n'imposait rien — justification courte.**

## Architecture et technique

1. **Spring Boot 3.5.16, Java 21, Maven** — imposé par le plan. Dernière version 3.5.x publiée.
2. **Spring Modulith 1.4.14** — imposé. `ApplicationModules.of(...).verify()` en test (échoue si un module touche l'interne d'un autre).
3. **Frontend Angular 22 + Material 22** — dernière stable au 15/12/2026, composants standalone, signals pour l'état (auth, panier).
4. **Authentification : JWT HS256 (resource server) + refresh en cookie** — le plan impose un access token court et un refresh cookie. Implémentation : `spring-boot-starter-oauth2-resource-server` + `JwtAuthenticationConverter` qui expose un `AuthPrincipal` (userId, email, rôles). Secret symétrique 256 bits minimum, refus au démarrage sinon.
5. **Mots de passe : `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`** — impose Argon2id (chapitre II question 2). BouncyCastle fourni par spring-security-crypto.
6. **Rôles collectés en `Set<UserRole>` (`@ElementCollection`)** — un utilisateur peut cumuler acheteur + loueur (hypothèse §12). Roles sérialisés dans le JWT, recalculés à l'émission : un compte `PENDING` ne garde que BUYER, un compte `SUSPENDED` n'a aucun droit.
7. **PENDING seller/lender garde seulement le rôle BUYER** — validation admin (1.2) sans bloquer l'achat. Un test d'intégration vérifie 403 → approve → 201.
8. **Admin amorcé par `ApplicationRunner`** — simple, idempotent (n'écrase pas un admin existant), variables d'environnement.
9. **Recherche plein texte : colonne `search_vector` générée (`to_tsvector('french', ...)`)** + index GIN, requête native avec `plainto_tsquery` — impose par le plan. LEFT JOIN catégorie pour ne pas exclure les produits sans catégorie.
10. **`LEFT JOIN` plutôt que `JOIN` dans la recherche** — les produits sans catégorie doivent rester visibles (choix le plus simple, noté ici).
11. **Images produits : champ `image_url` (URL), pas d'upload fichier** — le plan liste l'upload dans la zone de sacrifice (§ Si le retard s'installe) ; l'URL est la version minimale qui reste fonctionnelle. Décision assumée et documentée.
12. **Montants en `BIGINT` centimes, `EUR` uniquement** — Stripe ne supporte pas TND ; aucun `double` (chapitre V question 7). Conversion € → centimes faite par le frontend uniquement pour les formulaires.
13. **Commission par ligne, arrondi `HALF_UP`** — `BigDecimal.multiply(rate).setScale(0, HALF_UP)` ; le taux vient de `platform_setting` (`order.commission.rate` = 0.10 par défaut), modifiable par l'admin.
14. **Anti-survente : `UPDATE product SET stock = stock - :qty WHERE id = :id AND stock >= :qty`** + `stock_reservation` avec `expires_at` + tâche planifiée — impose par le plan. 0 ligne modifiée → HTTP 409. Comparaison avec verrou optimiste (`version`) et pessimiste documentée au chapitre III.
15. **Panier serveur (`cart_item`)** — imposé. Quantité limitée au stock disponible à l'ajout (erreur 409) ; la vraie réservation se fait à la commande.
16. **Machine à états commande : `OrderStateMachine` unique, transitions en `EnumMap`** — imposé. `setStatus` n'est jamais appelé directement hors `transition()`. Tests de **toutes** les paires (légales et illégales) générées par double boucle sur l'enum.
17. **Événements Spring synchrones (`@EventListener`)** — la chaîne webhook → paiement → commande → grand livre est transactionnelle et cohérente ; un `@TransactionalEventListener(AFTER_COMMIT)` casserait l'atomicité du scénario de test « webhook dupliqué ». Choix le plus simple et le plus sûr ici.
18. **Décrément atomique du stock et `cart_item` nettoyé dans la même transaction que la commande** — cohérence totale.
19. **`POST /orders` renvoie `checkoutUrl`** — le front redirige (`window.location.href`) vers Stripe Checkout. `success_url`/`cancel_url` pointent vers `/checkout/success|cancel` du front.
20. **Idempotence Stripe : clé `kind-referenceId-paymentId`** — dérivée de l'identifiant métier (commande/location) **et** de la ligne `payment` ; un retry réseau du même checkout réutilise la session, une re-création après expiration crée une nouvelle session.
21. **Webhook : `event_id` inséré via `INSERT ... ON CONFLICT DO NOTHING` AVANT tout traitement** — impose (§7). Retourne 0 si déjà traité → ignoré, réponse 200. Test : même événement envoyé deux fois → grand livre écrit une seule fois.
22. **Webhook : corps brut en `String`, `Webhook.constructEvent(payload, sigHeader, secret)`** — impose. Signature invalide → 400 problem+json. Test dédié.
23. **Caution : `capture_method=manual` dans une session Checkout **séparée** de celle du loyer** — impose (§4). `payment_intent.amount_capturable_updated` → `AUTHORIZED`. Libération = `PaymentIntent.cancel()`, capture partielle = `PaymentIntent.capture(amountToCapture)`. Durée de location plafonnée à 7 jours (limite des pré-autorisations).
24. **Redemande la caution au locataire** — le locataire paie le loyer puis, depuis « Mes locations », le bouton « Payer la caution » appelle `POST /rentals/{id}/deposit-checkout` (récupère l'URL existante ou en crée une nouvelle). Évite la double redirection immédiate et reste idempotent.
25. **`rental_no_overlap` : contrainte `EXCLUDE USING gist` en base** — impose (chapitre VI question 3). `DataIntegrityViolationException` → 409 problem+json. Les états bloquants sont `PENDING_PAYMENT`, `CONFIRMED`, `ACTIVE` (annulée/complétée libère les dates). Test : chevauchement refusé, jours adjacents acceptés.
26. **Disponibilités : `GET /rental-items/{id}/availability?from&to`** renvoie les plages bloquées ; le front les affiche en chips et active le bouton. Alternative « calendrier grisé » décrite au chapitre VI.
27. **Litige : `rental_dispute` + admin `resolve` (CAPTURE montant ou RELEASE)** — impose (3.4). Capture 0 → libération ; capture partielle autorisée jusqu'au montant de la caution.
28. **Contrat : PDF (OpenPDF) → SHA-256 → `Signature.getInstance("SHA256withRSA")` → jeton TSA** — impose (§5). TSA simulée : signature de `sha256Hex|instant` par la clé TSA (expliqué comme tel dans le dossier, chapitre II question 5).
29. **PKI : script OpenSSL `infra/pki/generate-pki.sh`** (CA auto-signée → certificats signing/TSA → PKCS12) — impose. **Fallback développement** : `PkiGenerator` (BouncyCastle) génère les mêmes keystores si `PKI_BOOTSTRAP=true` et que les fichiers manquent — permet de tourner sans OpenSSL sur Windows. Les mots de passe restent dans `.env`.
30. **Vérification du contrat : 4 contrôles détaillés** (hash, signature RSA, jeton TSA, chaîne + validité des certificats) — impose (§5.3). Test : altération d'un octet → contrôle hash invalide, résultat global `valid=false`.
31. **`contract_acceptance` : utilisateur + instant + IP (`X-Forwarded-For` ou remote)** — impose (§5.2). Unique par (contrat, utilisateur).
32. **Avis : `completed_transaction` alimentée par `OrderCompletedEvent` / `RentalCompletedEvent`** — impose (3.7). Un avis nécessite une transaction COMPLETED + auteur participant + une seule fois (index uniques partiels). Moyenne bayésienne `(C·m + Σnotes)/(C+n)`, `C` et `m` dans `platform_setting`. Avis bilatéraux pour la location (les deux acteurs peuvent noter l'autre).
33. **Grand livre interne (`ledger_entry`)** — impose (chapitre V). Lignes signées : `PLATFORM` (commission + frais), `SELLER:<id>` / `LENDER:<id>` (part vendeur/loueur). Remboursement = lignes inversées `REFUND_REVERSAL` + statut `REFUNDED` (un seul remboursement, intégral, MVP).
34. **Refresh token : haché SHA-256 en base, rotation à chaque usage, révocation logout** — impose (§7). Cookie `HttpOnly; Secure(configurable en dev); SameSite=Strict; Path=/api/auth`.
35. **JWT en mémoire côté Angular** — impose (§7). L'intercepteur retente une fois après 401 via `/api/auth/refresh` (cookie), puis vide la session.
36. **CORS/CSRF : même origine via nginx ; CSRF désactivé (API Bearer)** — impose. En dev, proxy Angular `/api` → `localhost:8080` (`proxy.conf.json`) pour éviter tout CORS.
37. **Erreurs : `ProblemDetail` RFC 7807 via `@RestControllerAdvice` + `spring.mvc.problemdetails.enabled`** — impose (§6).
38. **nginx : TLS 1.2/1.3, HSTS, redirection 80→443, `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`** — impose (§7, 4.1). Certificats mkcert montés depuis `infra/certs` (git-ignoré), fallback auto-signé documenté.
39. **`docker compose` : 3 services** (db PostgreSQL 16, backend multi-étapes JRE 21, frontend nginx) — impose (0.3). Volumes pour les données et les contrats.
40. **`docs/openapi.json` versionné** — impose (4.3), régénérable depuis `/v3/api-docs`.

## Simplifications assumées (limites connues)

41. **Pas de Stripe Connect** — impose ; répartition enregistrée dans le grand livre, virements vendeurs simulés (évolution production notée au chapitre V).
42. **Remboursement intégral uniquement** — capture partielle existe pour la caution, le refund partiel des commandes est une évolution.
43. **Pas de KYC, pas de 2FA TOTP, pas de suivi transporteur** — bonus non réalisés ; réponses argumentées préparées au chapitre IV/V si une question les concerne.
44. **Une seule langue d'interface (français)** — hypothèse §12.
45. **Livraison simulée** — changement d'état `PAID → SHIPPED → DELIVERED` par le vendeur puis confirmation client.
46. **Upload d'images remplacé par des URL** — voir décision 11.

