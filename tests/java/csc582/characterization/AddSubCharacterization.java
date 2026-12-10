/*
 * CSC 582 Asg 3 (Digital track): characterization tests for Add and Sub
 * (Digital by H. Neemann, GPL-3.0).
 *
 * The expected values are what the baseline a4789afc actually does. The tests are
 * in their own package so they only use the public API and can't touch the
 * protected fields I'm removing.
 *
 * I didn't use JUnit so this runs with just a JDK. Each case prints PASS/FAIL, how
 * many checks it did, and an FNV-1a hash of every output it saw, so the results of
 * two versions can be compared line by line.
 */
package csc582.characterization;

import de.neemann.digital.core.BitsException;
import de.neemann.digital.core.Model;
import de.neemann.digital.core.Node;
import de.neemann.digital.core.ObservableValue;
import de.neemann.digital.core.ObservableValues;
import de.neemann.digital.core.arithmetic.Add;
import de.neemann.digital.core.arithmetic.Sub;
import de.neemann.digital.core.element.Element;
import de.neemann.digital.core.element.ElementAttributes;
import de.neemann.digital.core.element.ElementTypeDescription;
import de.neemann.digital.core.element.Key;
import de.neemann.digital.core.element.PinDescription;
import de.neemann.digital.core.element.PinDescriptions;

import java.util.ArrayList;
import java.util.List;

import static de.neemann.digital.core.ObservableValues.ovs;

public final class AddSubCharacterization {

    // ------------------------------------------------------------------ runner

    interface Body {
        void run(Ctx c) throws Exception;
    }

    static final class Ctx {
        int checks;
        long digest = 0xcbf29ce484222325L;
        final List<String> failures = new ArrayList<>();

        void eq(String what, long expected, long actual) {
            checks++;
            mix(actual);
            if (expected != actual && failures.size() < 5)
                failures.add(what + ": expected 0x" + Long.toHexString(expected)
                             + " but was 0x" + Long.toHexString(actual));
            else if (expected != actual)
                failures.add("...");
        }

        void eq(String what, String expected, String actual) {
            checks++;
            for (int i = 0; i < actual.length(); i++)
                mix(actual.charAt(i));
            if (!expected.equals(actual))
                failures.add(what + ": expected <" + expected + "> but was <" + actual + ">");
        }

        void yes(String what, boolean condition) {
            eq(what, 1, condition ? 1 : 0);
        }

        private void mix(long v) {
            for (int i = 0; i < 8; i++) {
                digest ^= (v >>> (8 * i)) & 0xff;
                digest *= 0x100000001b3L;
            }
        }
    }

    private static final List<String> NAMES = new ArrayList<>();
    private static final List<Body> BODIES = new ArrayList<>();

    private static void test(String name, Body body) {
        NAMES.add(name);
        BODIES.add(body);
    }

    public static void main(String[] args) {
        System.out.println("java " + System.getProperty("java.version")
                           + " (" + System.getProperty("java.vendor") + ")");
        int failed = 0;
        int total = 0;
        for (int i = 0; i < BODIES.size(); i++) {
            Ctx c = new Ctx();
            try {
                BODIES.get(i).run(c);
            } catch (Throwable t) {
                c.failures.add("threw " + t);
            }
            boolean ok = c.failures.isEmpty();
            if (!ok)
                failed++;
            total += c.checks;
            System.out.printf("%s  %-44s checks=%-5d digest=%016x%n",
                              ok ? "PASS" : "FAIL", NAMES.get(i), c.checks, c.digest);
            for (String f : c.failures)
                System.out.println("      " + f);
        }
        System.out.printf("%d cases, %d passed, %d failed, %d checks%n",
                          BODIES.size(), BODIES.size() - failed, failed, total);
        System.exit(failed == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ driver

    /** An Add or Sub inside a real Model, driven through its pins. */
    static final class Unit {
        final ObservableValue a;
        final ObservableValue b;
        final ObservableValue cIn;
        final ObservableValue s;
        final ObservableValue cOut;
        final Element element;
        final Model model;

        Unit(boolean subtract, int bits) throws Exception {
            this(subtract, bits, new ObservableValue("a", bits), new ObservableValue("b", bits),
                 new ObservableValue("c", 1), new Model());
        }

        Unit(boolean subtract, int bits, ObservableValue a, ObservableValue b,
             ObservableValue cIn, Model model) throws Exception {
            this.a = a;
            this.b = b;
            this.cIn = cIn;
            this.model = model;
            ElementAttributes attr = new ElementAttributes().setBits(bits);
            element = subtract ? new Sub(attr) : new Add(attr);
            element.setInputs(ovs(a, b, cIn));
            model.add((Node) element);
            ObservableValues out = element.getOutputs();
            s = out.get(0);
            cOut = out.get(1);
        }

        Unit start() throws Exception {
            model.init(false);
            return this;
        }

        void apply(long av, long bv, long cv) throws Exception {
            a.setValue(av);
            b.setValue(bv);
            cIn.setValue(cv);
            model.doStep();
        }
    }

    /** Expected result, only valid where the carry mask works (bits <= 30). */
    static long[] oracle(boolean subtract, int bits, long a, long b, long c) {
        long full = subtract ? a - b - c : a + b + c;
        long s = full & ((1L << bits) - 1);
        long carry = subtract ? (full < 0 ? 1 : 0) : (full >>> bits) & 1;
        return new long[] {s, carry};
    }

    static void checkVector(Ctx c, Unit u, boolean subtract, int bits, long a, long b, long ci)
    throws Exception {
        u.apply(a, b, ci);
        long[] exp = oracle(subtract, bits, a, b, ci);
        String tag = (subtract ? "sub" : "add") + bits + "(" + a + "," + b + "," + ci + ")";
        c.eq(tag + ".s", exp[0], u.s.getValue());
        c.eq(tag + ".c_o", exp[1], u.cOut.getValue());
    }

    static void exhaustive(Ctx c, boolean subtract, int bits) throws Exception {
        Unit u = new Unit(subtract, bits).start();
        long max = (1L << bits) - 1;
        for (long ci = 0; ci <= 1; ci++)
            for (long a = 0; a <= max; a++)
                for (long b = 0; b <= max; b++)
                    checkVector(c, u, subtract, bits, a, b, ci);
    }

    static void boundaries(Ctx c, boolean subtract, int bits) throws Exception {
        Unit u = new Unit(subtract, bits).start();
        long max = (1L << bits) - 1;
        long half = 1L << (bits - 1);
        long[] values = {0, 1, 2, half - 1, half, half + 1, max - 1, max, 0x5555 & max, 0xAAAA & max};
        for (long ci = 0; ci <= 1; ci++)
            for (long a : values)
                for (long b : values)
                    checkVector(c, u, subtract, bits, a, b, ci);
    }

    // ------------------------------------------------------------------ cases

    static {
        // TC01-TC02: 1 bit, every input (full adder / full subtractor truth table)
        test("TC01_add_w1_full_adder_truth_table", c -> exhaustive(c, false, 1));
        test("TC02_sub_w1_full_subtractor_truth_table", c -> exhaustive(c, true, 1));

        // TC03-TC04: 4 bits like the Asg 1 adder, all 512 inputs, plus the vectors
        // from upstream's AddTest and SubTest
        test("TC03_add_w4_exhaustive_and_upstream_vectors", c -> {
            exhaustive(c, false, 4);
            Unit u = new Unit(false, 4).start();
            long[][] v = {{0, 0, 0, 0, 0}, {0, 0, 1, 1, 0}, {2, 3, 0, 5, 0}, {2, 3, 1, 6, 0},
                {7, 7, 0, 14, 0}, {8, 8, 0, 0, 1}, {8, 8, 1, 1, 1}
            };
            for (long[] t : v) {
                u.apply(t[0], t[1], t[2]);
                c.eq("AddTest " + t[0] + "+" + t[1] + "+" + t[2] + " s", t[3], u.s.getValue());
                c.eq("AddTest " + t[0] + "+" + t[1] + "+" + t[2] + " c_o", t[4], u.cOut.getValue());
            }
        });
        test("TC04_sub_w4_exhaustive_and_upstream_vectors", c -> {
            exhaustive(c, true, 4);
            Unit u = new Unit(true, 4).start();
            long[][] v = {{0, 0, 0, 0, 0}, {3, 2, 0, 1, 0}, {2, 3, 0, 15, 1}, {3, 3, 0, 0, 0},
                {3, 3, 1, 15, 1}
            };
            for (long[] t : v) {
                u.apply(t[0], t[1], t[2]);
                c.eq("SubTest " + t[0] + "-" + t[1] + "-" + t[2] + " s", t[3], u.s.getValue());
                c.eq("SubTest " + t[0] + "-" + t[1] + "-" + t[2] + " c_o", t[4], u.cOut.getValue());
            }
        });

        // TC05-TC08: 8 and 16 bits, boundary values, wrap-around, largest values
        test("TC05_add_w8_boundaries_wraparound", c -> {
            boundaries(c, false, 8);
            Unit u = new Unit(false, 8).start();
            u.apply(0xFF, 0x01, 0);
            c.eq("0xFF+1 wraps to 0", 0, u.s.getValue());
            c.eq("0xFF+1 carries", 1, u.cOut.getValue());
            u.apply(0xFF, 0xFF, 1);
            c.eq("largest 0xFF+0xFF+1 s", 0xFF, u.s.getValue());
            c.eq("largest 0xFF+0xFF+1 c_o", 1, u.cOut.getValue());
        });
        test("TC06_sub_w8_boundaries_borrow", c -> {
            boundaries(c, true, 8);
            Unit u = new Unit(true, 8).start();
            u.apply(0x00, 0x01, 0);
            c.eq("0-1 wraps to 0xFF", 0xFF, u.s.getValue());
            c.eq("0-1 borrows", 1, u.cOut.getValue());
            u.apply(0x00, 0xFF, 1);
            c.eq("0-0xFF-1 s", 0x00, u.s.getValue());
            c.eq("0-0xFF-1 borrow", 1, u.cOut.getValue());
        });
        test("TC07_add_w16_boundaries_wraparound", c -> {
            boundaries(c, false, 16);
            Unit u = new Unit(false, 16).start();
            u.apply(0xFFFF, 0xFFFF, 1);
            c.eq("largest 0xFFFF+0xFFFF+1 s", 0xFFFF, u.s.getValue());
            c.eq("largest 0xFFFF+0xFFFF+1 c_o", 1, u.cOut.getValue());
        });
        test("TC08_sub_w16_boundaries_borrow", c -> {
            boundaries(c, true, 16);
            Unit u = new Unit(true, 16).start();
            u.apply(0x8000, 0x0001, 1);
            c.eq("0x8000-1-1 s", 0x7FFE, u.s.getValue());
            c.eq("0x8000-1-1 no borrow", 0, u.cOut.getValue());
        });

        // TC09: 31 bits and up, recorded as found. The carry mask is `1 << bits`, an int
        // shift, and Java only uses the low 5 bits of the shift count: 32 -> 1, 33 -> 2,
        // 48 -> 1<<16, 63 -> 1<<31 (negative, so it sign-extends). At 64 bits
        // ObservableValue masks every value to 0. Some rows below are wrong on purpose,
        // see limitations.md. Row = {bits, sub?, a, b, c_i, s, c_o}
        test("TC09_wide_widths_31_to_64_pinned_as_found", c -> {
            for (long[] r : AddSubCharacterization.WIDE_GOLDEN) {
                Unit u = new Unit(r[1] == 1, (int) r[0]).start();
                u.apply(r[2], r[3], r[4]);
                String tag = (r[1] == 1 ? "sub" : "add") + r[0] + "(0x" + Long.toHexString(r[2])
                + ",0x" + Long.toHexString(r[3]) + "," + r[4] + ")";
                c.eq(tag + ".s", r[5], u.s.getValue());
                c.eq(tag + ".c_o", r[6], u.cOut.getValue());
            }
        });

        // TC10: empty input, nothing set after Model.init -> all outputs 0
        test("TC10_initial_state_empty_input", c -> {
            for (int bits : new int[] {1, 4, 8, 16}) {
                Unit add = new Unit(false, bits).start();
                Unit sub = new Unit(true, bits).start();
                c.eq("add" + bits + " s", 0, add.s.getValue());
                c.eq("add" + bits + " c_o", 0, add.cOut.getValue());
                c.eq("sub" + bits + " s", 0, sub.s.getValue());
                c.eq("sub" + bits + " c_o", 0, sub.cOut.getValue());
            }
        });

        // TC11: wrong input widths -> setInputs throws BitsException
        test("TC11_error_wrong_input_width_rejected", c -> {
            for (boolean subtract : new boolean[] {false, true}) {
                String k = subtract ? "Sub" : "Add";
                c.yes(k + " a has 3 bits", throwsBits(subtract, 4, 3, 4, 1));
                c.yes(k + " b has 5 bits", throwsBits(subtract, 4, 4, 5, 1));
                c.yes(k + " c_i has 2 bits", throwsBits(subtract, 4, 4, 4, 2));
                c.yes(k + " correct widths accepted", !throwsBits(subtract, 4, 4, 4, 1));
            }
        });

        // TC12: names, pins and attributes the simulator and circuit files rely on
        test("TC12_descriptions_pins_and_attributes", c -> {
            checkDescription(c, Add.DESCRIPTION, "Add");
            checkDescription(c, Sub.DESCRIPTION, "Sub");
        });

        // TC13: Sub must still be an Add (upstream's SubTest does `Add node = new Sub(..)`)
        // and still subtract when used through an Add reference
        test("TC13_dispatch_sub_through_add_reference", c -> {
            c.yes("Sub is a subclass of Add", Add.class.isAssignableFrom(Sub.class));
            c.yes("Add is not a Sub", !Sub.class.isAssignableFrom(Add.class));
            Element asElement = Sub.DESCRIPTION.createElement(new ElementAttributes().setBits(4));
            c.yes("factory builds a Sub", asElement instanceof Sub);
            Unit u = new Unit(true, 4).start();
            Object ref = u.element;
            c.yes("Sub reached via Add type", ref instanceof Add);
            u.apply(5, 7, 0);
            c.eq("5-7 through Add reference", 14, u.s.getValue());
            c.eq("5-7 borrow", 1, u.cOut.getValue());
        });

        // TC14: an Add and a Sub share the same inputs in one Model. Each one keeps its own
        // state and outputs and both update on every change.
        test("TC14_aliased_inputs_independent_state", c -> {
            ObservableValue a = new ObservableValue("a", 8);
            ObservableValue b = new ObservableValue("b", 8);
            ObservableValue ci = new ObservableValue("c", 1);
            Model model = new Model();
            Unit add = new Unit(false, 8, a, b, ci, model);
            Unit sub = new Unit(true, 8, a, b, ci, model);
            model.init(false);
            c.yes("outputs are distinct objects", add.s != sub.s && add.cOut != sub.cOut);
            long[][] seq = {{200, 100, 0}, {200, 100, 1}, {100, 200, 0}, {255, 255, 1}, {0, 0, 0}};
            for (long[] t : seq) {
                add.apply(t[0], t[1], t[2]);
                long[] ea = oracle(false, 8, t[0], t[1], t[2]);
                long[] es = oracle(true, 8, t[0], t[1], t[2]);
                String tag = t[0] + "," + t[1] + "," + t[2];
                c.eq("add(" + tag + ").s", ea[0], add.s.getValue());
                c.eq("add(" + tag + ").c_o", ea[1], add.cOut.getValue());
                c.eq("sub(" + tag + ").s", es[0], sub.s.getValue());
                c.eq("sub(" + tag + ").c_o", es[1], sub.cOut.getValue());
            }
        });
    }

    static boolean throwsBits(boolean subtract, int bits, int aBits, int bBits, int cBits)
    throws Exception {
        ElementAttributes attr = new ElementAttributes().setBits(bits);
        Element e = subtract ? new Sub(attr) : new Add(attr);
        try {
            e.setInputs(ovs(new ObservableValue("a", aBits), new ObservableValue("b", bBits),
                            new ObservableValue("c", cBits)));
            return false;
        } catch (BitsException ex) {
            return true;
        }
    }

    static void checkDescription(Ctx c, ElementTypeDescription d, String name) throws Exception {
        c.eq(name + " name", name, d.getName());
        ElementAttributes attr = new ElementAttributes().setBits(8);
        StringBuilder in = new StringBuilder();
        for (PinDescription p : d.getInputDescription(attr))
            in.append(p.getName()).append(' ');
        c.eq(name + " inputs", "a b c_i ", in.toString());
        StringBuilder keys = new StringBuilder();
        for (Key k : d.getAttributeList())
            keys.append(k.getKey()).append(' ');
        c.eq(name + " attributes", "rotation Label Bits ", keys.toString());
        PinDescriptions outs = d.getOutputDescriptions(attr);
        StringBuilder on = new StringBuilder();
        for (PinDescription p : outs)
            on.append(p.getName()).append(' ');
        c.eq(name + " outputs", "s c_o ", on.toString());
        Element e = d.createElement(attr);
        c.eq(name + " s width", 8, e.getOutputs().get(0).getBits());
        c.eq(name + " c_o width", 1, e.getOutputs().get(1).getBits());
    }

    static final long[][] WIDE_GOLDEN = {
        {31, 0, 0x0L, 0x0L, 0, 0x0L, 0},
        {31, 0, 0x0L, 0x0L, 1, 0x1L, 0},
        {31, 0, 0x1L, 0x1L, 0, 0x2L, 0},
        {31, 0, 0x1L, 0x0L, 1, 0x2L, 0},
        {31, 0, 0x0L, 0x1L, 0, 0x1L, 0},
        {31, 0, 0x7fffffffL, 0x1L, 0, 0x0L, 1},
        {31, 0, 0x7fffffffL, 0x7fffffffL, 1, 0x7fffffffL, 1},
        {31, 0, 0x7fffffffL, 0x0L, 0, 0x7fffffffL, 0},
        {31, 0, 0x40000000L, 0x40000000L, 0, 0x0L, 1},
        {31, 1, 0x0L, 0x0L, 0, 0x0L, 0},
        {31, 1, 0x0L, 0x0L, 1, 0x7fffffffL, 1},
        {31, 1, 0x1L, 0x1L, 0, 0x0L, 0},
        {31, 1, 0x1L, 0x0L, 1, 0x0L, 0},
        {31, 1, 0x0L, 0x1L, 0, 0x7fffffffL, 1},
        {31, 1, 0x7fffffffL, 0x1L, 0, 0x7ffffffeL, 0},
        {31, 1, 0x7fffffffL, 0x7fffffffL, 1, 0x7fffffffL, 1},
        {31, 1, 0x7fffffffL, 0x0L, 0, 0x7fffffffL, 0},
        {31, 1, 0x40000000L, 0x40000000L, 0, 0x0L, 0},
        {32, 0, 0x0L, 0x0L, 0, 0x0L, 0},
        {32, 0, 0x0L, 0x0L, 1, 0x1L, 1},
        {32, 0, 0x1L, 0x1L, 0, 0x2L, 0},
        {32, 0, 0x1L, 0x0L, 1, 0x2L, 0},
        {32, 0, 0x0L, 0x1L, 0, 0x1L, 1},
        {32, 0, 0xffffffffL, 0x1L, 0, 0x0L, 0},
        {32, 0, 0xffffffffL, 0xffffffffL, 1, 0xffffffffL, 1},
        {32, 0, 0xffffffffL, 0x0L, 0, 0xffffffffL, 1},
        {32, 0, 0x80000000L, 0x80000000L, 0, 0x0L, 0},
        {32, 1, 0x0L, 0x0L, 0, 0x0L, 0},
        {32, 1, 0x0L, 0x0L, 1, 0xffffffffL, 1},
        {32, 1, 0x1L, 0x1L, 0, 0x0L, 0},
        {32, 1, 0x1L, 0x0L, 1, 0x0L, 0},
        {32, 1, 0x0L, 0x1L, 0, 0xffffffffL, 1},
        {32, 1, 0xffffffffL, 0x1L, 0, 0xfffffffeL, 0},
        {32, 1, 0xffffffffL, 0xffffffffL, 1, 0xffffffffL, 1},
        {32, 1, 0xffffffffL, 0x0L, 0, 0xffffffffL, 1},
        {32, 1, 0x80000000L, 0x80000000L, 0, 0x0L, 0},
        {33, 0, 0x0L, 0x0L, 0, 0x0L, 0},
        {33, 0, 0x0L, 0x0L, 1, 0x1L, 0},
        {33, 0, 0x1L, 0x1L, 0, 0x2L, 1},
        {33, 0, 0x1L, 0x0L, 1, 0x2L, 1},
        {33, 0, 0x0L, 0x1L, 0, 0x1L, 0},
        {33, 0, 0x1ffffffffL, 0x1L, 0, 0x0L, 0},
        {33, 0, 0x1ffffffffL, 0x1ffffffffL, 1, 0x1ffffffffL, 1},
        {33, 0, 0x1ffffffffL, 0x0L, 0, 0x1ffffffffL, 1},
        {33, 0, 0x100000000L, 0x100000000L, 0, 0x0L, 0},
        {33, 1, 0x0L, 0x0L, 0, 0x0L, 0},
        {33, 1, 0x0L, 0x0L, 1, 0x1ffffffffL, 1},
        {33, 1, 0x1L, 0x1L, 0, 0x0L, 0},
        {33, 1, 0x1L, 0x0L, 1, 0x0L, 0},
        {33, 1, 0x0L, 0x1L, 0, 0x1ffffffffL, 1},
        {33, 1, 0x1ffffffffL, 0x1L, 0, 0x1fffffffeL, 1},
        {33, 1, 0x1ffffffffL, 0x1ffffffffL, 1, 0x1ffffffffL, 1},
        {33, 1, 0x1ffffffffL, 0x0L, 0, 0x1ffffffffL, 1},
        {33, 1, 0x100000000L, 0x100000000L, 0, 0x0L, 0},
        {48, 0, 0x0L, 0x0L, 0, 0x0L, 0},
        {48, 0, 0x0L, 0x0L, 1, 0x1L, 0},
        {48, 0, 0x1L, 0x1L, 0, 0x2L, 0},
        {48, 0, 0x1L, 0x0L, 1, 0x2L, 0},
        {48, 0, 0x0L, 0x1L, 0, 0x1L, 0},
        {48, 0, 0xffffffffffffL, 0x1L, 0, 0x0L, 0},
        {48, 0, 0xffffffffffffL, 0xffffffffffffL, 1, 0xffffffffffffL, 1},
        {48, 0, 0xffffffffffffL, 0x0L, 0, 0xffffffffffffL, 1},
        {48, 0, 0x800000000000L, 0x800000000000L, 0, 0x0L, 0},
        {48, 1, 0x0L, 0x0L, 0, 0x0L, 0},
        {48, 1, 0x0L, 0x0L, 1, 0xffffffffffffL, 1},
        {48, 1, 0x1L, 0x1L, 0, 0x0L, 0},
        {48, 1, 0x1L, 0x0L, 1, 0x0L, 0},
        {48, 1, 0x0L, 0x1L, 0, 0xffffffffffffL, 1},
        {48, 1, 0xffffffffffffL, 0x1L, 0, 0xfffffffffffeL, 1},
        {48, 1, 0xffffffffffffL, 0xffffffffffffL, 1, 0xffffffffffffL, 1},
        {48, 1, 0xffffffffffffL, 0x0L, 0, 0xffffffffffffL, 1},
        {48, 1, 0x800000000000L, 0x800000000000L, 0, 0x0L, 0},
        {63, 0, 0x0L, 0x0L, 0, 0x0L, 0},
        {63, 0, 0x0L, 0x0L, 1, 0x1L, 0},
        {63, 0, 0x1L, 0x1L, 0, 0x2L, 0},
        {63, 0, 0x1L, 0x0L, 1, 0x2L, 0},
        {63, 0, 0x0L, 0x1L, 0, 0x1L, 0},
        {63, 0, 0x7fffffffffffffffL, 0x1L, 0, 0x0L, 1},
        {63, 0, 0x7fffffffffffffffL, 0x7fffffffffffffffL, 1, 0x7fffffffffffffffL, 1},
        {63, 0, 0x7fffffffffffffffL, 0x0L, 0, 0x7fffffffffffffffL, 1},
        {63, 0, 0x4000000000000000L, 0x4000000000000000L, 0, 0x0L, 1},
        {63, 1, 0x0L, 0x0L, 0, 0x0L, 0},
        {63, 1, 0x0L, 0x0L, 1, 0x7fffffffffffffffL, 1},
        {63, 1, 0x1L, 0x1L, 0, 0x0L, 0},
        {63, 1, 0x1L, 0x0L, 1, 0x0L, 0},
        {63, 1, 0x0L, 0x1L, 0, 0x7fffffffffffffffL, 1},
        {63, 1, 0x7fffffffffffffffL, 0x1L, 0, 0x7ffffffffffffffeL, 1},
        {63, 1, 0x7fffffffffffffffL, 0x7fffffffffffffffL, 1, 0x7fffffffffffffffL, 1},
        {63, 1, 0x7fffffffffffffffL, 0x0L, 0, 0x7fffffffffffffffL, 1},
        {63, 1, 0x4000000000000000L, 0x4000000000000000L, 0, 0x0L, 0},
        {64, 0, 0x0L, 0x0L, 0, 0x0L, 0},
        {64, 0, 0x0L, 0x0L, 1, 0x0L, 1},
        {64, 0, 0x1L, 0x1L, 0, 0x0L, 0},
        {64, 0, 0x1L, 0x0L, 1, 0x0L, 1},
        {64, 0, 0x0L, 0x1L, 0, 0x0L, 0},
        {64, 0, 0xffffffffffffffffL, 0x1L, 0, 0x0L, 0},
        {64, 0, 0xffffffffffffffffL, 0xffffffffffffffffL, 1, 0x0L, 1},
        {64, 0, 0xffffffffffffffffL, 0x0L, 0, 0x0L, 0},
        {64, 0, 0x8000000000000000L, 0x8000000000000000L, 0, 0x0L, 0},
        {64, 1, 0x0L, 0x0L, 0, 0x0L, 0},
        {64, 1, 0x0L, 0x0L, 1, 0x0L, 1},
        {64, 1, 0x1L, 0x1L, 0, 0x0L, 0},
        {64, 1, 0x1L, 0x0L, 1, 0x0L, 1},
        {64, 1, 0x0L, 0x1L, 0, 0x0L, 0},
        {64, 1, 0xffffffffffffffffL, 0x1L, 0, 0x0L, 0},
        {64, 1, 0xffffffffffffffffL, 0xffffffffffffffffL, 1, 0x0L, 1},
        {64, 1, 0xffffffffffffffffL, 0x0L, 0, 0x0L, 0},
        {64, 1, 0x8000000000000000L, 0x8000000000000000L, 0, 0x0L, 0},
    };
}
