package io.airlift.compress.zstd.io;

import lombok.Getter;

import static io.airlift.compress.zstd.model.Util.highestBit;

/**
 * @author Oleg Cherednik
 * @since 26.09.2026
 */
public class SequencesBitBackwardReader {

    private final BackwardIn in;
    @Getter
    private long bits;
    @Getter
    private int bitsConsumed = Long.SIZE;

    public SequencesBitBackwardReader(BackwardIn in) {
        this.in = in;
        init();
    }

    private void init() {
        bits = in.getByte();
        bitsConsumed -= highestBit((int) bits) + 1;
    }

    public int loadedAvailableBits() {
        return Long.SIZE - bitsConsumed;
    }

    public int readBitsAsInt(int num) {
        num = Math.min(Math.max(0, num), Integer.SIZE);
        loadRequiredBits(num);

        num = Math.min(loadedAvailableBits(), num);
        int value = num == 0 ? 0 : (int) ((bits << bitsConsumed) >>> (Long.SIZE - num));
        bitsConsumed += Math.min(loadedAvailableBits(), num);
        return value;
    }

    protected void loadRequiredBits(int requiredBits) {
        if (requiredBits <= loadedAvailableBits())
            return;

        int bytesToRead = (int) Math.ceil((requiredBits - loadedAvailableBits()) / 8.0);

        for (int i = 0; i < bytesToRead && in.available() > 0; i++) {
            int b = in.getByte();
            bits = (bits << 8) | b;
            bitsConsumed -= 8;
        }
    }

}
