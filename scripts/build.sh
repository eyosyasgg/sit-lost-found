#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."

mode=${1:-production}
if [[ $# -gt 1 || "$mode" != production && "$mode" != prep ]]; then
    echo "Usage: $0 [production|prep]" >&2
    exit 2
fi
: "${JAVAFX_LIB:?Set JAVAFX_LIB to the JavaFX 17 SDK lib directory}"
if [[ ! -f "$JAVAFX_LIB/javafx.controls.jar" && ! -f "$JAVAFX_LIB/javafx-controls.jar" ]]; then
    echo "JavaFX controls jar was not found in JAVAFX_LIB." >&2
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

sources=()
if [[ "$mode" == prep ]]; then
    mkdir -p "$scratch/model"
    cp core/model/*.java "$scratch/model/"
    git show 9017b7e:core/model/User.java > "$scratch/model/User.java"
    git show 515cda9:core/model/Staff.java > "$scratch/model/Staff.java"
    sources=("$scratch"/model/*.java core/app/*.java tests/*.java)
else
    if [[ ! -f core/app/SitApp.java ]]; then
        echo "The integrated launcher is pending. Run scripts/build.sh prep for the isolated build." >&2
        exit 1
    fi
    mapfile -d '' -t sources < <(find core -type f -name '*.java' -print0)
fi

mkdir -p "$scratch/classes"
"${JAVAC:-javac}" --release 17 --module-path "$JAVAFX_LIB" --add-modules javafx.controls \
    -cp "${jdbc[0]}" -d "$scratch/classes" "${sources[@]}"
rm -rf -- "build/$mode"
mv -- "$scratch/classes" "build/$mode"
