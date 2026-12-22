#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."

mode=${1:-production}
scripts/build.sh "$mode"
mkdir -p build/testing
"${JAVAC:-javac}" --release 17 -cp "build/$mode:lib/*" -d build/testing testing/*.java
for test in StudentTest ReportTest; do
    "${JAVA:-java}" -ea -cp "build/testing:build/$mode" "testing.$test"
done
"${JAVA:-java}" -ea -cp "build/testing:build/$mode" core.reports.PhotoFileTest
"${JAVA:-java}" -ea -cp "build/testing:build/$mode:lib/*" core.app.DemoTest
