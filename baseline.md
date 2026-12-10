# Baseline

- Project: Digital (https://github.com/hneemann/Digital), GPL-3.0
- Baseline commit: `a4789afc8c7b94a713e70ac88808907b1607a2d4`
- Upstream change I compare against: `31cd0d1b4b6cc5009f681dea692c17ed9303464a` ("refactored the add-sub dependency")
- Files: `src/main/java/de/neemann/digital/core/arithmetic/Add.java` and `Sub.java`

I copied both files into the repo unchanged in the first commit (eb7ecc875b). They match the SHA-256 values in the
starter package's SOURCE-MAP.json, and they match `git show a4789afc:<path>` from a clone of the real repository.
There is also an untouched copy in `reference/baseline/`, so the baseline can be re-tested at any time.

## Order of the work

- eb7ecc875b: import the baseline and the test harness
- d88afdcf22: add the tests (no production code touched)
- 4e02d157a9: record `evidence/baseline.txt` (14/14 pass) and `evidence/mutation.txt`
- 2cc65f1022: design v1 and the diagrams
- 35406bc7b5: first change to production code (formatting only), then steps 1-4

## What the baseline does

Add gives s = (a + b + c_i) mod 2^bits, and c_o is the carry. Sub gives s = (a - b - c_i) mod 2^bits, and c_o is the
borrow. This is correct for every width up to 31.

While writing the tests I found a bug. The carry mask is computed as `1 << bits`, which is an int shift, and Java only
uses the low 5 bits of the shift count for an int. So:

| bits | mask actually used | c_o |
|---|---|---|
| 1-30 | 2^bits | correct |
| 31 | `1 << 31` is negative as an int, so it sign-extends to bits 31-63 | correct, but only by luck |
| 32 | 1 (`1 << 32 == 1 << 0`) | bit 0 of the result, wrong (0 + 1 + 0 gives c_o = 1) |
| 33 | 2 | bit 1, wrong |
| 48 | `1 << 16` | bit 16, wrong |
| 63 | same as 31 | wrong in general |
| 64 | 1, and ObservableValue's own mask `(1L << 64) - 1` is 0, so every value reads as 0 | wrong |

The GUI only offers up to 16 bits, but the Bits attribute has no maximum, so a circuit file can ask for more. I left
this behavior exactly as it is (TC09). See limitations.md.

Also: right after Model.init, with no inputs set, all outputs are 0, and wrong input widths throw BitsException.

## Reproduce

    ./tests/run_tests.sh reference/baseline   # the pinned original files
    ./tests/run_tests.sh                      # my version

You need a JDK (8 or newer) and python3. Both commands should end with "14 cases, 14 passed".

## Rollback

    git apply -R implementation.patch

This puts Add.java and Sub.java back exactly the way they were (I checked them byte for byte). The other way is to
revert the five production commits, newest first:

    git revert 11ff3f1463 a02bf02dbc 37487dfcc6 e9a540ee1b 35406bc7b5
