#!/bin/sh
# Compiles and runs the characterization tests. Only needs a JDK (8 or newer).
#
#   tests/run_tests.sh                            # src/main/java (my version)
#   tests/run_tests.sh reference/baseline
#   tests/run_tests.sh reference/upstream-after
#
# The argument is a folder with Add.java and Sub.java in it (directly or under the
# package path). Exit code: 0 all passed, 1 something failed, 2 didn't compile.
set -u
cd "$(dirname "$0")/.." || exit 2
IMPL=${1:-src/main/java}
if [ -f "$IMPL/Add.java" ]; then D="$IMPL"; else D="$IMPL/de/neemann/digital/core/arithmetic"; fi
if [ ! -f "$D/Add.java" ] || [ ! -f "$D/Sub.java" ]; then
    echo "no Add.java/Sub.java under $IMPL" >&2; exit 2
fi
if command -v python3 >/dev/null 2>&1; then python3 -I harness/make_source_map.py --check || exit 2; fi

OUT=build/$(echo "$IMPL" | tr '/' '_')
rm -rf "$OUT"; mkdir -p "$OUT"
REL="--release 8"
javac $REL -version >/dev/null 2>&1 || REL="-source 1.8 -target 1.8"
find harness/digital-a4789afc harness/stub tests/java -name '*.java' > "$OUT/sources.txt"
echo "$D/Add.java" >> "$OUT/sources.txt"; echo "$D/Sub.java" >> "$OUT/sources.txt"
if ! javac $REL -nowarn -encoding UTF-8 -Xlint:none -d "$OUT/classes" @"$OUT/sources.txt" 2> "$OUT/javac.log"; then
    grep -v '^Picked up\|^warning\|^Note:\|^[0-9]* warning' "$OUT/javac.log" >&2
    echo "COMPILE FAILED for $IMPL"; exit 2
fi
echo "implementation under test: $IMPL"
for f in "$D/Add.java" "$D/Sub.java"; do
    if command -v sha256sum >/dev/null 2>&1; then sha256sum "$f"; else shasum -a 256 "$f"; fi
done
java -cp "$OUT/classes" csc582.characterization.AddSubCharacterization
