# CSC 582 Assignment 3: Digital track (Add / Sub)

Refactoring `Add` and `Sub` in Digital (Helmut Neemann's logic simulator, GPL-3.0), starting from `a4789afc` and
compared with upstream's change `31cd0d1b`. This continues the 4-bit adder from Assignment 1.

The problem: Sub extends Add and used four protected fields of Add directly (a, b, cIn, value).

What I did: Add now gets its arithmetic from a small `Operation` object that is passed to a protected constructor. Sub
passes subtraction and doesn't override anything. The four fields are private. The tests give the same results on the
baseline, on my code and on upstream's code.

## Running it

You need a JDK (8 or newer) and python3.

    ./tests/run_tests.sh                           # my code, should say 14 passed
    ./tests/run_tests.sh reference/baseline        # the original files
    ./tests/run_tests.sh reference/upstream-after  # upstream's version
    ./tests/replay_history.sh                      # runs the tests at every commit
    ./tests/mutation_check.sh                      # checks that the tests catch 3 planted bugs
    ./tests/check_format.sh                        # Astyle check (needs astyle installed)
    python3 tools/validate_bundle.py .

## Files

- `manifest.json`
- `src/main/java/de/neemann/digital/core/arithmetic/`: Add.java and Sub.java (the refactored files)
- `implementation.patch`: the whole change as one diff
- `history.txt`: every commit and its test result
- `tests/java/csc582/characterization/AddSubCharacterization.java`: the 14 test cases
- `evidence/`: baseline.txt, refactored.txt, upstream.txt, mutation.txt
- `diagrams/`: class-hierarchy, object-links and baseline-class-hierarchy (.uxf + .png)
- `design.md`, `baseline.md`, `comparison.md`, `limitations.md`
- `harness/`: the Digital classes the tests compile against (see harness/README.md)
- `reference/`: untouched copies of the baseline and upstream files

## Test cases

| case | what it checks |
|---|---|
| TC01, TC02 | 1-bit add/sub, all inputs |
| TC03, TC04 | 4 bits, all 512 inputs, plus the vectors from upstream's AddTest/SubTest |
| TC05-TC08 | 8 and 16 bits: boundary values, wrap-around, largest values |
| TC09 | 31, 32, 33, 48, 63 and 64 bits, recorded as found (carry bug) |
| TC10 | no inputs set: outputs are 0 |
| TC11 | wrong input widths throw BitsException |
| TC12 | names, pins, attributes, output widths, factory |
| TC13 | Sub used through an Add reference |
| TC14 | an Add and a Sub sharing the same inputs |

License: GPL-3.0 (see LICENSE), the same as Digital.
