package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.Out;

import static io.airlift.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 08.12.2026
 */
public class HuffmanBackwardWindow extends BitBackwardWindow {

    private final int windowSize;
    private final ByteSupplier symbols;
    private final ByteSupplier numbersOfBits;

    public HuffmanBackwardWindow(BackwardIn bi, int windowSize, ByteSupplier symbols, ByteSupplier numbersOfBits) {
        super(bi);

        this.windowSize = windowSize;
        this.symbols = symbols;
        this.numbersOfBits = numbersOfBits;
        verify(getBitsAsInt(1) == 1, "Huffman stream highest bit should be 1");
    }

    public void decodeByte(Out out) {
        int value = matchWindow(peekBitsAsInt(windowSize), windowSize);
        out.writeByte(symbols.get(value));
        getBitsAsInt(numbersOfBits.get(value));
    }

    protected int matchWindow(int val, int requiredLength) {
        int actualLength = loadedAvailableBits();

        while (actualLength++ < requiredLength)
            val <<= 1;

        return val;
    }

    public void decodeTail(Out out) {
        while (out.available() > 0)
            decodeByte(out);

        // all bytes are loaded (offs is right before the stream start) and all bits are consumed
        verify(in.available() == 0 && availableBits() == 0, "Bit stream is not fully consumed");
    }

}
