#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"
if [[ ! -d "node_modules/electron" ]]; then
  echo "Installing Electron desktop dependencies..."
  npm install --no-audit --no-fund
fi
npx electron .
