# Comparison with upstream (a4789afc -> 31cd0d1b)

I only opened the upstream patch after my design (2cc65f1022) and my implementation (11ff3f1463) were committed.

## Test results

All three versions pass all 14 cases, and every case prints the same hash of its outputs. So they behave the same on
everything the tests check, including the wrong carries at 32 bits and up.

- baseline: `./tests/run_tests.sh reference/baseline` -> `evidence/baseline.txt`
- mine: `./tests/run_tests.sh` -> `evidence/refactored.txt`
- upstream: `./tests/run_tests.sh reference/upstream-after` -> `evidence/upstream.txt`

## What upstream did

From upstream-change.patch:

- `Add.java @@ -29,10 +29,10 @@`: a, b, cIn and value go from protected to private
- `Add.java @@ -49,7 +49,19 @@`: readInputs() calls a new `protected long calc(long a, long b, long c)` that returns
  a + b + c
- `Sub.java @@ -1,6 +1,5 @@`: removes the NodeException import
- `Sub.java @@ -31,7 +30,7 @@`: the readInputs() override becomes an override of calc: `return a - b - c;`

So upstream used a template method. Add.readInputs() is the fixed part, and calc is the step that Sub overrides.

My hunks (implementation.patch):

- `Add.java @@ -19,20 +21,41 @@`: the Operation interface, ADDITION, the operation field, and the fields made private
- `Add.java @@ -40,7 +63,20 @@`: the public constructor calls a new protected `Add(ElementAttributes, Operation)`
- `Add.java @@ -49,7 +85,7 @@`: readInputs() calls `operation.calc(...)`
- Sub.java: the import is removed, SUBTRACTION is added, the constructor passes it to super, and the override is gone

## 1. Same: both encapsulate the four fields

Upstream's `Add.java @@ -29,10 +29,10 @@` and my step 3 (a02bf02dbc) make the same change: a, b, cIn and value become
private. In both versions this is only possible after Sub stops using them, and then the compiler proves that nothing
else uses them either.

Effect on coupling: Sub, and everything else in the package (protected includes package access), no longer depends on
how Add stores its inputs. Effect on ownership: Add is now the only class that writes value. Before, Sub wrote it too.

Both versions also drop Sub's NodeException import (the same hunk, `Sub.java @@ -1,6 +1,5 @@`), because Sub no longer
takes part in the read/write cycle.

## 2. Different: a hook method vs. a separate object

Upstream's calc is a method of Add that Sub overrides. Mine is a method of a separate interface (Add.Operation), and
Sub doesn't override anything.

Coupling: upstream's Sub is still tied to Add through overriding. calc has to stay non-final with the same signature,
and a subclass could still override readInputs() again, which is how the original problem happened. My Sub is only tied
to one constructor signature and one interface type. It gives Add a value and that's it.

Cohesion: my Operation only does arithmetic on the three numbers it gets. A lambda that only receives values can't
reach Add's fields. Upstream's override runs inside the Add object, so a later version of calc could read bits, the
outputs, or anything else Add makes visible to subclasses. The downside of mine is size: one more nested type and one
more field, where upstream added a single method.

## 3. Different: when the operation is chosen

Upstream chooses the operation on every readInputs() call, through virtual dispatch. Mine is chosen once in the
constructor and stored in a final field (`Add.java @@ -40,7 +63,20 @@`).

Ownership: in my version, whoever creates the component decides its arithmetic, and it can't change afterwards. The
null check makes a bad value fail when the component is created instead of during a simulation step.

Compatibility: both versions keep `Sub extends Add` (upstream's SubTest relies on it, and my TC04 and TC13 check it),
both keep the public `(ElementAttributes)` constructors that the element factory uses (TC12), and both only add things
that subclasses can see. Upstream adds `protected calc`, and I add a protected constructor and the protected interface.
No existing caller breaks either way.

A side note: upstream changed this again in 6257946a (2018, 64-bit support). They also ended up with a strategy, an
`interface Calc` stored in a field. But it is chosen by `createCalculation(bits)`, which Sub overrides and which Add's
constructor calls. Calling an overridable method from a constructor is risky, because Sub's version runs before Sub's
constructor has finished. Passing the operation into the constructor, like I do, avoids that.

## Also the same: the bug stays

Both versions keep `this.mask = 1 << bits;` (line 44 of reference/upstream-after/Add.java, line 80 of my Add.java).
That's correct for a refactoring. Upstream fixed it later in a separate commit with new tests (6257946a), which is what
I suggest in limitations.md.

## Names

Upstream calls the third parameter `c` and explains it in the javadoc. I called it `carryIn` in the interface and
`borrowIn` in Sub's lambda, because for subtraction it works as a borrow. I also gave the two operations names
(ADDITION, SUBTRACTION); in upstream they are just method bodies.

## AI assistance and upstream code

AI: I used Claude (Anthropic) heavily for this project. It set up the test harness, wrote most of the tests and scripts,
the diagram sources and the refactoring commits, and it drafted these documents. The commits include a
`Co-Authored-By: Claude` line. I went through the design and the results, and I'm responsible for what I submit.

Upstream code: Add.java and Sub.java are Digital's files (GPL-3.0, author tags kept) that I refactored.
`harness/digital-a4789afc/` has 29 unmodified Digital files that are only used to compile and run the tests.
`reference/` has unmodified copies of the baseline and the upstream result, for comparison. I didn't copy any upstream
implementation into my change. I opened the upstream patch only after my implementation commits existed.
