package io.airlift.compress.zstd.io;

import lombok.Getter;
import lombok.Setter;

import static io.airlift.compress.zstd.model.Constants.SIZE_OF_QWORD;
import static io.airlift.compress.zstd.model.Util.highestBit;
import static io.airlift.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 26.09.2026
 */
public class SequencesInitializer {

    private final BackwardIn in;
    @Getter
    @Setter
    private long bits;
    @Getter
    @Setter
    private int bitsConsumed;

    public SequencesInitializer(BackwardIn in) {
        this.in = in;
        init();
    }

    public long peekBits(int numberOfBits) {
        long value = (bits << bitsConsumed) >>> 1 >>> (Long.SIZE - numberOfBits - 1);
        bitsConsumed += numberOfBits;
        return value;
    }

    private void init() {
        int lastByte = in.getLastByte();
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

    @Getter
    private boolean overflow;
    @Getter
    private boolean done;

    public void load() {
        overflow = false;
        done = false;

        if (bitsConsumed > 64) {
            overflow = true;
            done = true;
            return;
        }

        // offs is right before the loaded window, i.e. on the next byte to load
        if (in.getOffs() < 0) {
            done = true;
            return;
        }

        // shift in a new byte for each fully consumed one, until the stream start is reached
        int bytes = bitsConsumed / 8;

        for (; bytes > 0 && in.getOffs() >= 0; bytes--) {
            bits = (bits << 8) | in.getByte();
            bitsConsumed -= 8;
        }

        done = bytes > 0;
    }

    private long readTail(int totalBytes) {
        long bits = 0;

        for (int i = 0; i < totalBytes; i++)
            bits = (bits << 8) | in.getByte();

        return bits;
    }

}
