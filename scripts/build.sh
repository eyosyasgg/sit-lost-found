#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."

mode=${1:-production}
if [[ $# -gt 1 || "$mode" != production && "$mode" != prep && "$mode" != preview ]]; then
    echo "Usage: $0 [production|prep|preview]" >&2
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
    sources=("$scratch"/model/*.java core/app/AppPorts.java core/app/AppShell.java tests/*.java)
elif [[ "$mode" == preview ]]; then
    # use local handoffs until the team merges
    cp -r core "$scratch/"
    git archive 336cc6e core/model/User.java core/accounts | tar -x -C "$scratch"
    git archive 53aaad2 core/model/Staff.java core/staff | tar -x -C "$scratch"
    git archive 0319722 core/model/LostItem.java core/model/FoundItem.java core/reportui | tar -x -C "$scratch"
    for file in AccountService AccountView RegisterRequest SignInRequest; do
        cp "handoffs/Eman/core/accounts/$file.java" "$scratch/core/accounts/"
    done
    cp handoffs/Sarda/core/model/Item.java "$scratch/core/model/"
    mkdir -p "$scratch/core/reports"
    cp handoffs/Sarda/core/reports/{FeedView,ReportRepository}.java "$scratch/core/reports/"
    sources=("$scratch"/core/*/*.java)
else
    for file in accounts/AccountView reports/FeedView reportui/ReportForm model/Staff; do
        if [[ ! -f "core/$file.java" ]]; then
            echo "Missing core/$file.java. Use prep or preview until the feature branches are merged." >&2
            exit 1
        fi
    done
    mapfile -d '' -t sources < <(find core -type f -name '*.java' -print0)
fi

mkdir -p "$scratch/classes"
"${JAVAC:-javac}" --release 17 --module-path "$JAVAFX_LIB" --add-modules javafx.controls \
    -cp "${jdbc[0]}" -d "$scratch/classes" "${sources[@]}"
rm -rf -- "build/$mode"
mv -- "$scratch/classes" "build/$mode"
