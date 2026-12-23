package io.airlift.compress.zstd.huffman;

import io.airlift.compress.zstd.Out;
import io.airlift.compress.zstd.io.BitBackwardWindow;
import io.airlift.compress.zstd.io.ByteSupplier;

import static io.airlift.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 08.12.2026
 */
class HuffmanBitBackwardWindowDecorator {

    private final BitBackwardWindow bbw;
    private final int windowSize;
    private final ByteSupplier symbols;
    private final ByteSupplier numbersOfBits;

    public HuffmanBitBackwardWindowDecorator(BitBackwardWindow bbw,
                                             int windowSize,
                                             ByteSupplier symbols,
                                             ByteSupplier numbersOfBits) {
        this.bbw = bbw;
        this.windowSize = windowSize;
        this.symbols = symbols;
        this.numbersOfBits = numbersOfBits;
        verify(bbw.getBitsAsInt(1) == 1, "Huffman stream highest bit should be 1");
    }

    public int availableBits() {
        return bbw.availableBits();
    }

    public void decodeByte(Out out) {
        int value = matchWindow(bbw.peekBitsAsInt(windowSize), windowSize);
        out.writeByte(symbols.get(value));
        bbw.getBitsAsInt(numbersOfBits.get(value));
    }

    protected int matchWindow(int val, int requiredLength) {
        int actualLength = bbw.loadedAvailableBits();

        while (actualLength++ < requiredLength)
            val <<= 1;

        return val;
    }

    public void decodeTail(Out out) {
        while (out.available() > 0)
            decodeByte(out);

        // all bytes are loaded (offs is right before the stream start) and all bits are consumed
        verify(bbw.availableBits() == 0, "Bit stream is not fully consumed");
    }

}
