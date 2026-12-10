# Design

Track: Digital. Files: `Add.java` and `Sub.java` in `de.neemann.digital.core.arithmetic`, baseline `a4789afc`.

Diagrams are in `diagrams/` (UMLet `.uxf` source + PNG):

- `baseline-class-hierarchy`: the classes as I found them
- `class-hierarchy`: my design
- `object-links`: the objects involved in one call (test TC13, 5 - 7 on a 4-bit Sub), with the messages numbered

## The problem

`Sub extends Add` and overrides `readInputs()`:

    value = a.getValue() - b.getValue() - cIn.getValue();

So Sub reads three protected fields of Add (`a`, `b`, `cIn`) and writes a fourth one (`value`). It depends on how Add
stores its data, not on what Add does. If Add renames a field or changes how it reads its inputs, Sub breaks or quietly
gets out of sync, because Sub replaces the whole method instead of only the part that is different (the minus signs).
Also, `protected` in Java includes package access, so any other class in the arithmetic package could write `value` too.

## What has to stay the same

Everything the tests check (the "contract" in `manifest.json`, results in `evidence/baseline.txt`):

- sum/carry for Add and difference/borrow for Sub at widths 1, 4, 8 and 16, with c_i = 0 and 1
- the behavior at 31 bits and up exactly as it is now, including the wrong carry (TC09). I'm not fixing that here.
- the pin names a, b, c_i, s, c_o, the element names, the attributes, and the public `(ElementAttributes)` constructor,
  which the element factory calls through reflection
- Sub still has to be an Add. Upstream's own SubTest does `Add node = new Sub(...)`.

## Options I considered

**A. Template method.** Add.readInputs() calls a protected `calc(a, b, c)` and Sub overrides calc. This is the smallest
change. But Sub still works by overriding a method of Add, and nothing stops a subclass from overriding readInputs()
again later.

**B. Strategy.** Add keeps a small `Operation` object that only does the arithmetic, and Sub passes subtraction in
through a protected constructor. Sub doesn't override anything, and the operation only gets three numbers, so it can't
touch Add's state. It costs one extra nested interface. It needs lambdas, which is fine since Digital targets Java 8.

**C. Abstract base class** with Add and Sub as siblings. This breaks `Add node = new Sub(...)` and needs a third file.

**D. A boolean `subtract` flag in Add.** Small, but then Add has to know about subtraction, and every new operation is
another if.

I'm going with B. The goal is to get Sub off Add's representation, and with B the only things Sub knows about Add are
a constructor and an interface. A also hides the fields, but it keeps the override relationship that caused the
problem in the first place.

## Classes

- **Add** keeps all of its current jobs: the element description, owning the two output values, watching the three
  inputs, checking bit widths, and the read/write cycle the Model calls. All its fields become private. The only new
  thing is a final `Operation` field that is set in the constructor.
- **Add.Operation** (new, nested, protected) has one method, `long calc(long a, long b, long carryIn)`. It returns the
  full result. Add still takes the carry out of that result with its mask, the same as now.
- **Add.ADDITION** and **Sub.SUBTRACTION** are two lambdas. They have no state, so one instance of each is shared by
  every component.
- **Sub** ends up with only its DESCRIPTION and a constructor that calls `super(attributes, SUBTRACTION)`.

I'm keeping the inheritance because Sub really is a kind of Add here (same pins, same attributes, same carry logic), and
the factory and the tests rely on it. What changes is what Sub gives Add: a value passed to the constructor instead of
writes to Add's fields.

## Objects (one call)

TC13 computes 5 - 7 - 0 on a 4-bit Sub:

1. The test sets a, b and ci. Each of them notifies sub (sub is registered as their observer), and sub asks the model to
   schedule it.
2. `model.doStep()` calls `sub.readInputs()`. That is Add's code, and it calls `operation.calc(5, 7, 0)`, which is
   SUBTRACTION, and gets -2.
3. The model then calls `sub.writeOutputs()`. sum gets -2, which ObservableValue masks to 4 bits = 14, and cOut gets
   `(-2 & 16) != 0`, which is 1 (the borrow).

Ownership: Add creates `sum` and `cOut` and is the only one that writes them. The inputs belong to whoever built the
circuit; Add only keeps references to them and observes them. The Operation is shared and has no state, so Add only
uses it. Nothing points back from Operation to Add, and Sub depends on Add and Operation, never the other way around.

## Plan

Small commits, all 14 tests run after each one:

0. Formatting only (Astyle).
1. Add Operation, ADDITION and the protected constructor; Add.readInputs() calls the operation. Sub stays the same.
2. Sub passes SUBTRACTION and its readInputs() override is deleted.
3. Make a, b, cIn and value private. If anything else still used them it won't compile.
4. Cleanup: javadoc and a comment on the int shift.

Any step can be undone with `git revert`.

## Open question from v1, and what I did

**Nested or its own file:** I nested it, as a protected interface in Add. The assignment limits me to the two files, and
Operation only makes sense together with Add's carry rule (the carry is bit `bits` of the result). Sub sees it as an
inherited member type, so it doesn't even need an import. If other components want it later, moving it to its own file
is easy.

**Something I missed in v1:** the new constructor can be given null. Then the NullPointerException would only show up
later, in the middle of a simulation step. I added `Objects.requireNonNull(operation, "operation")` so it fails right
away, when the component is created.

## As built

The final diff (`implementation.patch`) only touches Add.java and Sub.java and matches the class diagram.

- Add: the nested interface, ADDITION, the operation field, the protected constructor, four fields changed from
  protected to private, and readInputs() calls the operation.
- Sub: the override and the NodeException import are gone, SUBTRACTION is added, and the constructor passes it to super.

I also grepped the full Digital tree at a4789afc. Sub is the only subclass of Add, and the only other code that uses
them (AddTest, SubTest) goes through the public API.

## Versions

- v1 (2cc65f1022): written before any production code changed.
- v2: after step 4. Resolved the open question and added the null check. I updated the note on the class diagram. The
  object diagram didn't need any changes, because the call path came out the way I had drawn it.
