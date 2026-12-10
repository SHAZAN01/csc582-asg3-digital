#!/bin/sh
# Runs the current tests against src/main/java at every commit, to show that
# every step of the refactoring kept the tests passing.
set -u
cd "$(dirname "$0")/.." || exit 2
ROOT=$(pwd)
WT=$(mktemp -d)
status=0
for c in $(git rev-list --reverse HEAD); do
    rm -rf "$WT/tree" && mkdir -p "$WT/tree"
    git archive "$c" src/main/java | tar -x -C "$WT/tree"
    mkdir -p build/replay && rm -rf "build/replay/$c" && cp -r "$WT/tree/src/main/java" "build/replay/$c"
    result=$(./tests/run_tests.sh "build/replay/$c" 2>&1 | grep -E '^[0-9]+ cases|COMPILE FAILED')
    [ -n "$result" ] || result="no result"
    case $result in *" 0 failed"*) ;; *) status=1 ;; esac
    printf '%s  %-62s  %s\n' "$(git rev-parse --short=10 "$c")" "$(git log -1 --format=%s "$c" | cut -c1-62)" "$result"
done
rm -rf "$WT" build/replay
exit $status
