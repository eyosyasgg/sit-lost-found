#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
export JAVAFX_LIB="${JAVAFX_LIB:-$PWD/build/javafx17}"
scripts/build.sh prep
options=(--module-path "$JAVAFX_LIB" --add-modules javafx.controls)
classpath='build/prep:lib/*'
if [[ -n "${MONOCLE_JAR:-}" ]]; then
    options+=(
        -Dglass.platform=Monocle
        -Dmonocle.platform=Headless
        -Dprism.order=sw
        --add-exports javafx.graphics/com.sun.glass.ui=ALL-UNNAMED
        --add-exports javafx.graphics/com.sun.javafx.util=ALL-UNNAMED
        --add-exports javafx.graphics/com.sun.javafx.tk=ALL-UNNAMED
        --add-exports javafx.base/com.sun.javafx.logging=ALL-UNNAMED
    )
    classpath="$classpath:$MONOCLE_JAR"
fi
exec "${JAVA:-java}" "${options[@]}" -cp "$classpath" tests.AppShellChecks
