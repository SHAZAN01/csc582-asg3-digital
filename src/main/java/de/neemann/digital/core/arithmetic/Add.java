package de.neemann.digital.core.arithmetic;

import de.neemann.digital.core.*;
import de.neemann.digital.core.element.Element;
import de.neemann.digital.core.element.ElementAttributes;
import de.neemann.digital.core.element.ElementTypeDescription;
import de.neemann.digital.core.element.Keys;

import java.util.Objects;

import static de.neemann.digital.core.ObservableValues.ovs;
import static de.neemann.digital.core.element.PinInfo.input;

/**
 * A adder.
 *
 * @author hneemann
 */
public class Add extends Node implements Element {

    /**
     * The adders description
     */
    // *INDENT-OFF*
    public static final ElementTypeDescription DESCRIPTION
            = new ElementTypeDescription(Add.class, input("a"), input("b"), input("c_i"))
            .addAttribute(Keys.ROTATE)
            .addAttribute(Keys.LABEL)
            .addAttribute(Keys.BITS);
    // *INDENT-ON*

    /**
     * The calculation done by the component. The result is not masked yet,
     * the carry out is taken from it in writeOutputs.
     */
    protected interface Operation {
        /**
         * Calculates the result.
         *
         * @param a       the first operand
         * @param b       the second operand
         * @param carryIn the carry-in, 0 or 1
         * @return the unmasked result
         */
        long calc(long a, long b, long carryIn);
    }

    private static final Operation ADDITION = (a, b, carryIn) -> a + b + carryIn;

    private final Operation operation;
    private final int bits;
    private final ObservableValue sum;
    private final ObservableValue cOut;
    private final long mask;
    private ObservableValue a;
    private ObservableValue b;
    private ObservableValue cIn;
    private long value;

    /**
     * Create a new instance
     *
     * @param attributes the attributes
     */
    public Add(ElementAttributes attributes) {
        this(attributes, ADDITION);
    }

    /**
     * Creates a new instance which uses the given operation.
     *
     * @param attributes the attributes
     * @param operation  the operation to use, not null
     */
    protected Add(ElementAttributes attributes, Operation operation) {
        this.operation = Objects.requireNonNull(operation, "operation");
        bits = attributes.get(Keys.BITS);
        // int shift on purpose, same as the baseline (wrong carry for bits >= 32,
        // see TC09 and limitations.md)
        this.mask = 1 << bits;

        this.sum = new ObservableValue("s", bits);
        this.cOut = new ObservableValue("c_o", 1);
    }

    @Override
    public void readInputs() throws NodeException {
        value = operation.calc(a.getValue(), b.getValue(), cIn.getValue());
    }

    @Override
    public void writeOutputs() throws NodeException {
        sum.setValue(value);
        cOut.setValue((value & mask) == 0 ? 0 : 1);
    }

    @Override
    public void setInputs(ObservableValues inputs) throws BitsException {
        a = inputs.get(0).addObserverToValue(this).checkBits(bits, this);
        b = inputs.get(1).addObserverToValue(this).checkBits(bits, this);
        cIn = inputs.get(2).addObserverToValue(this).checkBits(1, this);
    }

    @Override
    public ObservableValues getOutputs() {
        return ovs(sum, cOut);
    }

}
