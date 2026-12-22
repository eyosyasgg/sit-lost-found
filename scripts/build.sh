#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."

mode=${1:-production}
if [[ $# -gt 1 || "$mode" != production && "$mode" != prep && "$mode" != preview ]]; then
    echo "Usage: $0 [production|prep|preview]" >&2
    exit 2
fi
export JAVAFX_LIB="${JAVAFX_LIB:-$PWD/build/javafx17}"
if [[ ! -f "$JAVAFX_LIB/javafx.controls.jar" && ! -f "$JAVAFX_LIB/javafx-controls.jar" ]]; then
    echo "Set JAVAFX_LIB to the JavaFX 17 SDK lib directory." >&2
    exit 2
fi
shopt -s nullglob
jdbc=(lib/postgresql-*.jar)
if (( ${#jdbc[@]} != 1 )); then
    echo "Expected one PostgreSQL JDBC driver in lib/." >&2
    exit 2
fi

mkdir -p build
scratch=$(mktemp -d "$PWD/build/compile.XXXXXX")
trap 'rm -rf -- "$scratch"' EXIT

sources=(core/*/*.java)
if [[ "$mode" == prep ]]; then
    sources+=(tests/*.java)
fi

mkdir -p "$scratch/classes"
"${JAVAC:-javac}" --release 17 --module-path "$JAVAFX_LIB" --add-modules javafx.controls \
    -cp "${jdbc[0]}" -d "$scratch/classes" "${sources[@]}"
cp core/app/app.css "$scratch/classes/core/app/"
cp core/reportui/demo-items.png "$scratch/classes/core/reportui/"
rm -rf -- "build/$mode"
mv -- "$scratch/classes" "build/$mode"
