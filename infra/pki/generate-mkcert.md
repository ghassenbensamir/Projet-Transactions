# HTTPS local avec mkcert (certificats de développement dignes de confiance)

mkcert crée un certificat pour `localhost` reconnu par le navigateur (AC racine locale installée).

## Windows (PowerShell)

```powershell
# 1. Installer mkcert
choco install mkcert        # ou : scoop install mkcert

# 2. Créer et installer l'autorité racine locale
mkcert -install

# 3. Générer les certificats pour localhost dans infra/certs/
cd infra
mkcert -cert-file certs\localhost.pem -key-file certs\localhost-key.pem localhost 127.0.0.1 ::1
```

## Linux / macOS

```bash
brew install mkcert          # macOS
# ou : apt install libnss3-tools && go install filippo.io/mkcert@latest
mkcert -install
mkdir -p infra/certs
mkcert -cert-file infra/certs/localhost.pem -key-file infra/certs/localhost-key.pem localhost 127.0.0.1 ::1
```

Le dossier `infra/certs/` est ignoré par Git. `docker compose up` monte ce dossier dans nginx.
Si les certificats sont absents, nginx sert le site en HTTPS avec un certificat auto-signé
généré par le script `infra/certs/generate-selfsigned.sh` (le navigateur affichera un avertissement).

