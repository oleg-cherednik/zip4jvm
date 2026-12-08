package io.airlift.compress.zstd.io;

/**
 * @author Oleg Cherednik
 * @since 08.12.2026
 */
public class BackwardInBitStreamFoo extends BackwardInBitStream {

    public BackwardInBitStreamFoo(BackwardInDecorator bd, int tableLog, byte[] symbols, byte[] numbersOfBits) {
        super(bd, tableLog, symbols, numbersOfBits);
    }

}
