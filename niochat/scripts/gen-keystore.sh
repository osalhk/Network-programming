#!/bin/bash
# Owner: Member 5, Keystore Generation | Lecture topic: Public Key Cryptography & PKCS12 Keystores
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
CERTS_DIR="$ROOT_DIR/certs"

mkdir -p "$CERTS_DIR"
cd "$CERTS_DIR"

SERVER_KS="server.p12"
CLIENT_TS="client-truststore.p12"
CERT_FILE="server-cert.pem"
PASS="changeit"
ALIAS="niochat"

echo "[MEMBER 5] Generating RSA 2048 keypair in $SERVER_KS..."
rm -f "$SERVER_KS" "$CLIENT_TS" "$CERT_FILE"

keytool -genkeypair \
    -alias "$ALIAS" \
    -keyalg RSA \
    -keysize 2048 \
    -validity 365 \
    -keystore "$SERVER_KS" \
    -storetype PKCS12 \
    -storepass "$PASS" \
    -keypass "$PASS" \
    -dname "CN=localhost, OU=NIO-Chat, O=Assignment02, L=Colombo, C=LK" \
    -ext "SAN=dns:localhost,ip:127.0.0.1"

echo "[MEMBER 5] Exporting public certificate..."
keytool -exportcert \
    -alias "$ALIAS" \
    -keystore "$SERVER_KS" \
    -storetype PKCS12 \
    -storepass "$PASS" \
    -file "$CERT_FILE" \
    -rfc

echo "[MEMBER 5] Importing certificate into client truststore $CLIENT_TS..."
keytool -importcert \
    -noprompt \
    -alias "$ALIAS" \
    -keystore "$CLIENT_TS" \
    -storetype PKCS12 \
    -storepass "$PASS" \
    -file "$CERT_FILE"

rm -f "$CERT_FILE"
echo "[MEMBER 5] Keystore and Truststore successfully generated in $CERTS_DIR"
