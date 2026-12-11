$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$secrets = Join-Path $root 'secrets'
$grpc = Join-Path $secrets 'grpc'
New-Item -ItemType Directory -Force -Path $grpc | Out-Null

$jwtPrivate = Join-Path $secrets 'jwt-private.pem'
$jwtPublic = Join-Path $secrets 'jwt-public.pem'
$grpcCert = Join-Path $grpc 'server.crt'
$grpcKey = Join-Path $grpc 'server.key'

& openssl genpkey -algorithm RSA -out $jwtPrivate -pkeyopt rsa_keygen_bits:2048
if ($LASTEXITCODE -ne 0) { throw 'Failed to generate the JWT private key.' }
& openssl pkey -in $jwtPrivate -pubout -out $jwtPublic
if ($LASTEXITCODE -ne 0) { throw 'Failed to generate the JWT public key.' }
& openssl req -x509 -newkey rsa:2048 -nodes -days 365 `
  -keyout $grpcKey -out $grpcCert -subj '/CN=telemetry-grpc' `
  -addext 'subjectAltName=DNS:telemetry-grpc'
if ($LASTEXITCODE -ne 0) { throw 'Failed to generate the development gRPC certificate.' }

Write-Output 'Development keys created under docker/secrets. They are ignored by git.'
