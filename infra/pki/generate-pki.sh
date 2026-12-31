#!/usr/bin/env bash
# Generates the MarketHub test PKI with OpenSSL:
#   1. a self-signed test certification authority ("MarketHub Test CA"),
#   2. a platform signing key + certificate signed by the CA,
#   3. a TSA (timestamping authority) key + certificate signed by the CA,
#   4. two PKCS12 keystores consumed by the backend (infra/pki/signing.p12 and infra/pki/tsa.p12).
#
# Passwords are read from environment variables with defaults suitable for local testing.
# The produced files are git-ignored; never commit them.
set -euo pipefail

PKI_DIR="$(cd "$(dirname "$0")" && pwd)"
DAYS="${PKI_DAYS:-3650}"
CA_PASS="${PKI_CA_PASSWORD:-markethub-ca}"
SIGN_PASS="${PKI_SIGNING_PASSWORD:-markethub-signing}"
TSA_PASS="${PKI_TSA_PASSWORD:-markethub-tsa}"

cd "$PKI_DIR"
mkdir -p out

echo "[1/5] Test certification authority"
openssl req -x509 -newkey rsa:2048 -nodes \
  -keyout out/ca.key -out out/ca.crt -days "$DAYS" \
  -subj "/C=TN/O=MarketHub/CN=MarketHub Test CA"

echo "[2/5] Platform signing key and certificate (signed by the test CA)"
openssl req -newkey rsa:2048 -nodes \
  -keyout out/signing.key -out out/signing.csr \
  -subj "/C=TN/O=MarketHub/CN=MarketHub Signing"
printf "basicConstraints=CA:FALSE\nkeyUsage=digitalSignature,nonRepudiation\n" > out/signing.ext
openssl x509 -req -in out/signing.csr -CA out/ca.crt -CAkey out/ca.key -CAcreateserial \
  -out out/signing.crt -days "$DAYS" -extfile out/signing.ext

echo "[3/5] Timestamping authority key and certificate (signed by the test CA)"
openssl req -newkey rsa:2048 -nodes \
  -keyout out/tsa.key -out out/tsa.csr \
  -subj "/C=TN/O=MarketHub/CN=MarketHub Test TSA"
printf "basicConstraints=CA:FALSE\nkeyUsage=digitalSignature,nonRepudiation\n" > out/tsa.ext
openssl x509 -req -in out/tsa.csr -CA out/ca.crt -CAkey out/ca.key -CAcreateserial \
  -out out/tsa.crt -days "$DAYS" -extfile out/tsa.ext

echo "[4/5] Exporting PKCS12 keystores"
openssl pkcs12 -export -inkey out/signing.key -in out/signing.crt \
  -certfile out/ca.crt -name "markethub-signing" \
  -passout "pass:$SIGN_PASS" -out signing.p12
openssl pkcs12 -export -inkey out/tsa.key -in out/tsa.crt \
  -certfile out/ca.crt -name "markethub-tsa" \
  -passout "pass:$TSA_PASS" -out tsa.p12

echo "[5/5] Certificate fingerprints"
openssl x509 -in out/signing.crt -noout -fingerprint -sha256
openssl x509 -in out/tsa.crt -noout -fingerprint -sha256

echo "Done. Files generated in $PKI_DIR:"
echo "  - signing.p12 (password: \$PKI_SIGNING_PASSWORD)"
echo "  - tsa.p12     (password: \$PKI_TSA_PASSWORD)"
echo "Set PKI_SIGNING_PASSWORD and PKI_TSA_PASSWORD in .env to the same values."

