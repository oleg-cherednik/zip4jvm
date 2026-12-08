package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.Out;

import static io.airlift.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 08.12.2026
 */
public class BitBackwardWindowFoo extends BitBackwardWindow {

    private final int tableLog;
    private final byte[] symbols;
    private final byte[] numbersOfBits;

    public static BitBackwardWindowFoo create(BackwardIn bi, int tableLog, byte[] symbols, byte[] numbersOfBits) {
        verify(bi.getLastByte() != 0, "Bitstream end mark not present");
        return new BitBackwardWindowFoo(bi, tableLog, symbols, numbersOfBits);
    }

    private BitBackwardWindowFoo(BackwardIn bi, int tableLog, byte[] symbols, byte[] numbersOfBits) {
        super(bi);

        this.tableLog = tableLog;
        this.symbols = symbols;
        this.numbersOfBits = numbersOfBits;
    }

    public void decodeTail(Out out) {
        while (out.available() > 0) {
            BackwardBitInputDecorator bbid = new BackwardBitInputDecorator(in, bits, bitsConsumed);
            bitsConsumed = bbid.getBitsConsumed();
            bits = bbid.getBits();

            if (bbid.isDone())
                break;

            decodeSymbol(out);
        }

        // not more data in bit stream, so no need to reload
        while (out.available() > 0)
            decodeSymbol(out);

        // all bytes are loaded (offs is right before the stream start) and all bits are consumed
        verify(in.getOffs() < 0 && bitsConsumed == Long.SIZE, "Bit stream is not fully consumed");
    }

    public void decodeSymbol(Out out) {
        int value = (int) BackwardBitInputDecorator.peekBitsFast(bitsConsumed, bits, tableLog);
        out.writeByte(symbols[value]);
        bitsConsumed += numbersOfBits[value];
    }

}
