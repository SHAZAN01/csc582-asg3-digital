# Limitations

## The 32+ bit carry bug is still there

I didn't fix `this.mask = 1 << bits`. The assignment says to pin the baseline behavior at 31 bits and above as found,
and fixing it would change outputs, which a refactoring shouldn't do. So TC09 expects the wrong values (the comment in
the test says so), and `mutation_check.sh` includes the "silent fix" (`1L << bits`) as mutant M2, which TC09 catches.

The real fix should be its own commit: `1L << bits` for widths under 64, separate handling at 64 bits (because
`1L << 64` wraps around too), and TC09 updated in the same commit. Upstream did basically this later, in 6257946a
(January 2018, "Added 64 bit support for Add and Sub component").

At 64 bits ObservableValue also masks every value to 0. That class isn't one of my files.

## No full Maven build

I couldn't reach Maven Central, so I didn't run `mvn package`. The evidence comes from the harness
(`harness/README.md`): the 29 real Digital classes that Add and Sub need, unmodified and hash-checked, plus a stub for
Lang. The stub only changes the wording of error messages.

With Maven installed, this runs upstream's own tests against my two files:

    git clone https://github.com/hneemann/Digital.git && cd Digital
    git checkout a4789afc8c7b94a713e70ac88808907b1607a2d4
    cp <this repo>/src/main/java/de/neemann/digital/core/arithmetic/{Add,Sub}.java src/main/java/de/neemann/digital/core/arithmetic/
    mvn -q test -Dtest=AddTest,SubTest

The test vectors from AddTest and SubTest are already included in TC03 and TC04.

## Gaps in the tests

- Widths 2-3, 5-7, 9-15 and 17-30 aren't tested one by one. They go through the same code as the widths I do test.
- High-Z inputs and the Model's noise mode (random update order) aren't tested. I kept the readInputs/writeOutputs split
  the same, so they shouldn't be affected, but I haven't shown that with a test.
- The null check in the new constructor has no test. The test file also has to compile against the baseline and
  upstream's version, and that constructor doesn't exist there.
- Digital's build runs Checkstyle. I wrote javadoc for the new protected members to follow its rules, but I didn't
  run Checkstyle.

## Formatting

Astyle 3.6.18 breaks the `DESCRIPTION = new ElementTypeDescription(...).addAttribute(...)` chains with every option I
tried (it pulls `.addAttribute` back to column 4). I wrapped those two blocks in Astyle's `*INDENT-OFF*` /
`*INDENT-ON*` comments. Everything else is formatted with Astyle (`./tests/check_format.sh`).

## Diagrams

The .uxf files are the real source (UMLet/UMLetino format). The PNGs are rendered from them by
`scripts/render_uxf.py`, not exported from UMLetino, so they look a bit different from what UMLetino draws.

## Trade-offs

- Every Add/Sub instance has one more field (a reference). The lambdas are shared, so nothing extra is allocated per
  component.
- readInputs() makes one extra interface call. With only two implementations the JIT should be able to inline it. I
  didn't measure this.
- readInputs() and writeOutputs() are still not final, so a subclass could still override them. Making them final would
  change the public API, and I wanted to avoid that.
