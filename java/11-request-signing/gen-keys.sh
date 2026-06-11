#!/usr/bin/env bash
# BP11 — Generate the ED25519 private key the Restate server uses to sign requests.
set -euo pipefail

DIR="$(cd "$(dirname "$0")/.." && pwd)/.run/identity"
mkdir -p "$DIR"
KEY="$DIR/private.pem"

if [ -f "$KEY" ]; then
  echo "Key already exists: $KEY"
else
  openssl genpkey -algorithm ed25519 -outform pem -out "$KEY"
  echo "Generated $KEY"
fi
echo
echo "Next: ./run-signed.sh   (starts the server with this key and prints its publickeyv1_...)"
