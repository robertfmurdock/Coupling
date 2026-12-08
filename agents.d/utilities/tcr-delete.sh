#!/usr/bin/env bash
# TCR-style delete: remove FILE, run full build, revert + record verdict automatically.
# Usage: CLEANUP_HISTORY_FILE=<history.md> agents.d/utilities/tcr-delete.sh <file> [reason]
set -euo pipefail

if [[ $# -lt 1 ]]; then
    echo "Usage: $0 <file> [reason]" >&2
    exit 1
fi

FILE="$1"
REASON="${2:-}"
DATE="${CLEANUP_DATE:-$(date +%Y-%m-%d)}"
FOCUS="${CLEANUP_FOCUS:-unknown}"
RUN_ID="${CLEANUP_RUN_ID:-}"
HISTORY="${CLEANUP_HISTORY_FILE:?Set CLEANUP_HISTORY_FILE to the weekly cleanup ledger history file}"

if [[ ! -f "$FILE" ]]; then
    echo "File not found: $FILE" >&2
    exit 1
fi

BASENAME="$(basename "$FILE")"

rm "$FILE"

if ./gradlew check -q --console=plain 2>&1 | tail -100; then
    VERDICT="deleted"
    NOTE="${REASON:-cross-module build clean}"
else
    git checkout -- "$FILE"
    VERDICT="verified-in-use"
    NOTE="${REASON:-full build failed after deletion}"
fi

HEADER="## ${DATE}${RUN_ID:+ (run-${RUN_ID})} — ${FOCUS}"
grep -qF "$HEADER" "$HISTORY" || printf "\n%s\n" "$HEADER" >> "$HISTORY"

printf -- "- %s: %s — %s\n" "$BASENAME" "$VERDICT" "$NOTE" >> "$HISTORY"
echo "TCR result: $VERDICT — $NOTE"
