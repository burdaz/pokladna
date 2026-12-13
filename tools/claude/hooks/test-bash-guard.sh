#!/usr/bin/env bash
# Testy PreToolUse hooku bash-guard (docs/23 kap. 7). Bez Gradle, bez jq, bez sítě.
# Použití: tools/claude/hooks/test-bash-guard.sh [-v]
# Hook se testuje systémovým /usr/bin/python3 (Xcode CLT, 3.9) – stejně jako v ostrém nasazení.
set -euo pipefail
exec /usr/bin/python3 -I -S "$(cd "$(dirname "$0")" && pwd)/test-bash-guard.py" "$@"
