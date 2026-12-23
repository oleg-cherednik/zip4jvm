package io.airlift.compress.zstd.io;

import lombok.Getter;

import static io.airlift.compress.zstd.model.Util.highestBit;

/**
 * A 64-bit register over a {@link BackwardIn}. Each read takes one byte, from the end of the range toward
 * the start.
 * <p>
 * {@link #init()} loads the last byte and sets {@link #bitsConsumed} so the first read starts on the first
 * payload bit. The other seven bytes of the register count as consumed until {@link #load()} shifts them in,
 * one byte at a time.
 *
 * @author Oleg Cherednik
 * @since 26.09.2026
 */
@Getter
public class BitBackwardWindow {

    /**
     * Byte source. {@link #init()} and {@link #load()} read it from the end of the range toward the
     * start.
     */
    protected final BackwardIn in;

    /**
     * Loaded window, little-endian. The byte nearest the end of the window occupies the highest loaded
     * byte. A shorter window leaves zeros above it, and those zeros are already included in
     * {@link #bitsConsumed}. The next payload bit is the highest bit that is not consumed.
     */
    protected long bits;

    /**
     * Number of high bits of {@link #bits} that hold no payload. {@link #init()} counts the end mark,
     * every 0-bit above it, and the seven bytes not loaded yet. Each payload bit that is read increases
     * this value. {@link #load()} decreases it by eight for the byte it shifts in.
     */
    protected int bitsConsumed = Long.SIZE;

    /**
     * Set by {@link #load()} when {@link #bitsConsumed} is above 64. The window no longer holds the next
     * bit, so decoding of this stream stops.
     */
    protected boolean overflow;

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
     * Shifts one earlier byte into the low end of {@link #bits} when at least eight bits have been consumed.
     * Bits used inside the current byte stay in {@link #bitsConsumed}.
     * <p>
     * Returns {@code true} when a byte is required and cannot be read: more than 64 bits have been consumed
     * ({@link #overflow} is set), or the cursor is already before the first byte. Returns {@code false} when
     * fewer than eight bits are consumed, or when this call shifted one byte in.
     *
     * @return {@code true} when the register cannot take the next byte
     */
    public boolean load() {
        if (bitsConsumed > Long.SIZE) {
            overflow = true;
            return true;
        }

        if (bitsConsumed < 8)
            return false;

        if (in.getOffs() < 0)
            return true;

        bits = (bits << 8) | in.getByte();
        bitsConsumed -= 8;
        return false;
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
        return peekBitsFast(num);
    }

    public int getBitsAsInt(int num) {
        num = Math.min(num, Integer.SIZE);
        loadRequiredBits(num);

        num = Math.min(loadedAvailableBits(), num);
        int value = peekBitsFast(num);
        bitsConsumed += num;

        int mask = 0x0;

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

    protected int peekBitsFast(int num) {
        num = Math.min(loadedAvailableBits(), num);
        int b = Long.SIZE - num;
        long a = bits;

        for (int i = 0; i < bitsConsumed; i++)
            a <<= 1;
        for (int i = 0; i < b; i++)
            a >>>= 1;

        return (int) a;
    }

}
