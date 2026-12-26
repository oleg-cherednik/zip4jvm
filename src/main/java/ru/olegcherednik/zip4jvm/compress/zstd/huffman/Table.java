package ru.olegcherednik.zip4jvm.compress.zstd.huffman;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
public class Table {

    public int logSize;
    public final int[] newState;
    public final byte[] symbol;
    public final byte[] numberOfBits;

    public Table(int logSize) {
        int size = 1 << logSize;
        newState = new int[size];
        symbol = new byte[size];
        numberOfBits = new byte[size];
    }

    public Table(int logSize, int[] newState, byte[] symbol, byte[] numberOfBits) {
        int size = 1 << logSize;

        if (newState.length != size || symbol.length != size || numberOfBits.length != size)
            throw new IllegalArgumentException("Expected arrays to match provided size");

        this.logSize = logSize;
        this.newState = newState;
        this.symbol = symbol;
        this.numberOfBits = numberOfBits;
    }

    public void init(int value) {
        logSize = 0;
        symbol[0] = (byte) value;
        newState[0] = 0;
        numberOfBits[0] = 0;
    }

}
