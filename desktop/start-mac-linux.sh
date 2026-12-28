#!/usr/bin/env bash
set -e
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
echo "Starting AetherDeckAi Desktop Companion 1.0.0-bata..."
(sleep 1 && (command -v xdg-open >/dev/null && xdg-open http://127.0.0.1:4789 || command -v open >/dev/null && open http://127.0.0.1:4789)) >/dev/null 2>&1 &
exec node "$DIR/server.mjs"
