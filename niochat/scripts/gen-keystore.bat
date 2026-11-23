@echo off
REM Owner: Member 5, Keystore Generation | Lecture topic: Public Key Cryptography & PKCS12 Keystores
setlocal

set SCRIPT_DIR=%~dp0
set ROOT_DIR=%SCRIPT_DIR%..
set CERTS_DIR=%ROOT_DIR%\certs

if not exist "%CERTS_DIR%" mkdir "%CERTS_DIR%"
cd /d "%CERTS_DIR%"

set SERVER_KS=server.p12
set CLIENT_TS=client-truststore.p12
set CERT_FILE=server-cert.pem
set PASS=changeit
set ALIAS=niochat

if exist "%SERVER_KS%" del "%SERVER_KS%"
if exist "%CLIENT_TS%" del "%CLIENT_TS%"
if exist "%CERT_FILE%" del "%CERT_FILE%"

echo [MEMBER 5] Generating RSA 2048 keypair in %SERVER_KS%...
keytool -genkeypair ^
    -alias %ALIAS% ^
    -keyalg RSA ^
    -keysize 2048 ^
    -validity 365 ^
    -keystore %SERVER_KS% ^
    -storetype PKCS12 ^
    -storepass %PASS% ^
    -keypass %PASS% ^
    -dname "CN=localhost, OU=NIO-Chat, O=Assignment02, L=Colombo, C=LK" ^
    -ext "SAN=dns:localhost,ip:127.0.0.1"

echo [MEMBER 5] Exporting public certificate...
keytool -exportcert ^
    -alias %ALIAS% ^
    -keystore %SERVER_KS% ^
    -storetype PKCS12 ^
    -storepass %PASS% ^
    -file %CERT_FILE% ^
    -rfc

echo [MEMBER 5] Importing certificate into client truststore %CLIENT_TS%...
keytool -importcert ^
    -noprompt ^
    -alias %ALIAS% ^
    -keystore %CLIENT_TS% ^
    -storetype PKCS12 ^
    -storepass %PASS% ^
    -file %CERT_FILE%

if exist "%CERT_FILE%" del "%CERT_FILE%"
echo [MEMBER 5] Keystore and Truststore successfully generated in %CERTS_DIR%
