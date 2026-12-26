package io.airlift.compress.zstd.io;

import lombok.Getter;

import static io.airlift.compress.zstd.model.Constants.SIZE_OF_QWORD;
import static io.airlift.compress.zstd.model.Util.highestBit;
import static io.airlift.compress.zstd.model.Util.verify;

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
        int lastByte = in.peekLastByte();
        verify(lastByte != 0, "Bitstream end mark not present");

        bitsConsumed = SIZE_OF_QWORD - highestBit(lastByte);
        int totalBytes = in.getTotalBytes();

        if (totalBytes >= SIZE_OF_QWORD) {  /* normal case */
            bits = in.readQword();
        } else {
            bits = readTail(totalBytes);
            bitsConsumed += (SIZE_OF_QWORD - totalBytes) * 8;
        }
    }

    private long readTail(int totalBytes) {
        long bits = 0;

        for (int i = 0; i < totalBytes; i++)
            bits = (bits << 8) | in.getByte();

        return bits;
    }

    public int availableBits() {
        return in.available() * 8 + loadedAvailableBits();
    }

    public int loadedAvailableBits() {
        return Long.SIZE - bitsConsumed;
    }

    public int readBitsAsInt(int num) {
        num = Math.min(Math.max(0, num), Integer.SIZE);
        loadRequiredBits(num);

        long value = (bits << bitsConsumed) >>> 1 >>> (Long.SIZE - num - 1);
        bitsConsumed += num;
        return (int) value;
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
