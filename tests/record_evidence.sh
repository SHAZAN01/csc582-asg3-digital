#!/bin/sh
# Runs the tests on one version and saves the output, together with the command,
# java version and exit code, to a file.
#
#   tests/record_evidence.sh src/main/java           evidence/refactored.txt
#   tests/record_evidence.sh reference/baseline      evidence/baseline.txt
#   tests/record_evidence.sh reference/upstream-after evidence/upstream.txt
set -u
cd "$(dirname "$0")/.." || exit 2
IMPL=$1
OUTFILE=$2
mkdir -p "$(dirname "$OUTFILE")"
TMP=$(mktemp)
./tests/run_tests.sh "$IMPL" > "$TMP" 2>&1
STATUS=$?
{
    echo "# Test run, CSC 582 Asg 3, Digital track (Add/Sub)"
    echo "command:        tests/run_tests.sh $IMPL"
    echo "recorded (UTC): $(date -u '+%Y-%m-%d %H:%M:%S')"
    echo "git HEAD:       $(git rev-parse HEAD 2>/dev/null || echo n/a)$(git diff --quiet 2>/dev/null || echo ' (+ uncommitted changes)')"
    echo "os:             $(uname -srm)"
    echo "javac:          $(javac -version 2>&1 | grep -v '^Picked up')"
    echo "java:           $(java -version 2>&1 | grep -v '^Picked up' | head -1)"
    echo
    grep -v '^Picked up' "$TMP"
    echo
    echo "exit status: $STATUS"
} > "$OUTFILE"
rm -f "$TMP"
cat "$OUTFILE"
exit $STATUS
