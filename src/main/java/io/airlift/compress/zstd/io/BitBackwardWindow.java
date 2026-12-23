package io.airlift.compress.zstd.io;

import lombok.Getter;

import static io.airlift.compress.zstd.model.Util.highestBit;

/**
 * A 64-bit register over a {@link BackwardIn}. Each read takes one byte, from
 * the end of the range toward the start.
 *
 * @author Oleg Cherednik
 * @since 26.09.2026
 */
@Getter
public class BitBackwardWindow {

    protected final BackwardIn in;

    /**
     * Loaded window, little-endian. The byte nearest the end of the window occupies the highest loaded
     * byte. A shorter window leaves zeros above it, and those zeros are already included in
     * {@link #bitsConsumed}. The next payload bit is the highest bit that is not consumed.
     */
    protected long bits;

    /** Number of high bits of {@link #bits} that hold no payload. */
    protected int bitsConsumed = Long.SIZE;

    /**
     * Loads the last byte from {@code in} and skips the end mark.
     *
     * @param in byte source positioned on the last byte of the range
     */
    public BitBackwardWindow(BackwardIn in) {
        this.in = in;
        init();
    }

    /**
     * Loads the last byte into {@link #bits} and sets {@link #bitsConsumed} past the end mark. The cursor
     * moves to the previous byte, or to {@code -1} when the range is that single byte.
     */
    private void init() {
        int lastByte = in.getByte();
        bits = lastByte;
        // the other seven bytes of the register are not loaded yet, so they count as consumed
        bitsConsumed = Long.SIZE - highestBit(lastByte) - 1;
    }

    /**
     * Retrieves total available bits.
     *
     * @return amount of available bits
     */
    public int availableBits() {
        return in.available() * 8 + loadedAvailableBits();
    }

    protected int loadedAvailableBits() {
        return Long.SIZE - bitsConsumed;
    }

    /**
     * Peek up to {@code num} next bits, but do not move {@code bitsConsumed}.
     *
     * @param num amount of bit to peek ({@link Integer#SIZE} max)
     * @return bits
     */
    public int peekBitsAsInt(int num) {
        num = Math.min(num, Integer.SIZE);
        loadRequiredBits(num);

        num = Math.min(loadedAvailableBits(), num);
        return (int) ((bits << bitsConsumed) >>> (Long.SIZE - num));
    }

    public int getBitsAsInt(int num) {
        int value = peekBitsAsInt(num);
        bitsConsumed += Math.min(loadedAvailableBits(), num);

        long mask = 0x0;

        for (int i = 0; i < loadedAvailableBits(); i++)
            mask = mask << 1 | 0x1;

        bits &= mask;

        return value;
    }

    protected void loadRequiredBits(int requiredBits) {
        if (requiredBits <= loadedAvailableBits())
            return;

        int bytesToRead = (int) Math.ceil((requiredBits - loadedAvailableBits()) / 8.0);

        for (int i = 0; i < bytesToRead; i++) {
            if (in.available() <= 0)
                break;

            bits = (bits << 8) | in.getByte();
            bitsConsumed -= 8;
        }
    }

}
