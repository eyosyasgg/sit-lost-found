#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
export JAVAFX_LIB="${JAVAFX_LIB:-$PWD/build/javafx17}"

mode=${1:-production}
if [[ $# -gt 1 ]]; then
    echo "Usage: $0 [production|demo|jdbc|prep|preview]" >&2
    exit 2
fi
args=()
case "$mode" in
    demo|jdbc) args=("--$mode"); mode=production; main=core.app.SitApp ;;
    production|preview) main=core.app.SitApp ;;
    prep) main=tests.FixtureApp ;;
    *) echo "Usage: $0 [production|demo|jdbc|prep|preview]" >&2; exit 2 ;;
esac
scripts/build.sh "$mode"
exec "${JAVA:-java}" --module-path "$JAVAFX_LIB" --add-modules javafx.controls \
    -cp "build/$mode:lib/*" "$main" "${args[@]}"
