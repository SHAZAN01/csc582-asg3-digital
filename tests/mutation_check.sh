#!/bin/sh
# Checks that the tests really catch bugs: makes three broken copies of the baseline
# and runs the tests on each one.
#   M1  Add ignores the carry in       (a + b instead of a + b + cIn)
#   M2  Add "fixes" the carry mask     (1L << bits instead of 1 << bits)
#   M3  Sub swaps its operands         (b - a - cIn instead of a - b - cIn)
# Exit 0 if every mutant made at least one test fail.
set -u
cd "$(dirname "$0")/.." || exit 2
rm -rf build/mutants
survived=0
for m in M1 M2 M3; do
    d=build/mutants/$m
    mkdir -p "$d"
    cp reference/baseline/Add.java reference/baseline/Sub.java "$d/"
    case $m in
        M1) sed 's/a.getValue() + b.getValue() + cIn.getValue()/a.getValue() + b.getValue()/' reference/baseline/Add.java > "$d/Add.java" ;;
        M2) sed 's/this.mask = 1 << bits;/this.mask = 1L << bits;/' reference/baseline/Add.java > "$d/Add.java" ;;
        M3) sed 's/a.getValue() - b.getValue() - cIn.getValue()/b.getValue() - a.getValue() - cIn.getValue()/' reference/baseline/Sub.java > "$d/Sub.java" ;;
    esac
    if ./tests/run_tests.sh "$d" > "$d/result.txt" 2>&1; then
        echo "$m SURVIVED (tests did not notice the fault)"; survived=1
    else
        echo "$m killed by: $(grep '^FAIL' "$d/result.txt" | awk '{print $2}' | tr '\n' ' ')"
    fi
done
exit $survived
