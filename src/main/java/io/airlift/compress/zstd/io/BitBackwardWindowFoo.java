package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.Out;

import static io.airlift.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 08.12.2026
 */
public class BitBackwardWindowFoo extends BitBackwardWindow {

    private final int tableLog;
    private final ByteSupplier symbols;
    private final ByteSupplier numbersOfBits;

    public static BitBackwardWindowFoo create(BackwardIn bi,
                                              int tableLog,
                                              ByteSupplier symbols,
                                              ByteSupplier numbersOfBits) {
        verify(bi.getLastByte() != 0, "Bitstream end mark not present");
        BitBackwardWindowFoo bbw = new BitBackwardWindowFoo(bi, tableLog, symbols, numbersOfBits);
        // 4.2.2. Huffman-Coded Streams - highest bit should be 1 and it's not in decode stream
        int b = bbw.peekBitsAsInt(1);
        assert b == 1;
        bbw.bitsConsumed++;
        return bbw;
    }

    private BitBackwardWindowFoo(BackwardIn bi, int tableLog, ByteSupplier symbols, ByteSupplier numbersOfBits) {
        super(bi);

        this.tableLog = tableLog;
        this.symbols = symbols;
        this.numbersOfBits = numbersOfBits;
    }

    public void decodeSymbol(Out out) {
        int value = (int) BitBackwardInputDecorator.peekBitsFast(bitsConsumed, bits, tableLog);
        out.writeByte(symbols.get(value));
        bitsConsumed += numbersOfBits.get(value);
    }

    public void decodeTail(Out out) {
        while (out.available() > 0) {
            BitBackwardInputDecorator bbid = new BitBackwardInputDecorator(in, bits, bitsConsumed);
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

}
