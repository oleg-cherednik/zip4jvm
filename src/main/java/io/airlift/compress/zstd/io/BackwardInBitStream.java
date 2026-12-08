package io.airlift.compress.zstd.io;

import lombok.Getter;

import static io.airlift.compress.zstd.model.Constants.SIZE_OF_QWORD;
import static io.airlift.compress.zstd.model.Util.highestBit;
import static io.airlift.compress.zstd.model.Util.verify;

/**
 * A 64-bit window over a {@link BackwardInDecorator}. Zstandard reads Huffman and FSE bitstreams
 * backward: the last byte holds the end mark, and payload bits are taken from the high end of this
 * window. {@link BackwardInDecorator} describes the byte order and the end mark.
 * <p>
 * {@link #init()} loads at most eight bytes and sets {@link #bitsConsumed} so the first read starts
 * on the first payload bit. {@link #load()} shifts earlier bytes in as whole bytes are consumed.
 * <p>
 * <a href="https://www.rfc-editor.org/rfc/rfc8878.html#section-4.2">RFC 8878, section 4.2</a>.
 *
 * @author Oleg Cherednik
 * @since 26.09.2026
 */
@Getter
public class BackwardInBitStream {

    /** Width of the bit window, in bytes. */
    protected static final int BITS_TOTAL_BYTES = SIZE_OF_QWORD;

    /**
     * Byte source. {@link #init()} and {@link #load()} read it from the end of the range toward the
     * start.
     */
    protected final BackwardInDecorator bd;

    /**
     * Loaded window, little-endian. The byte nearest the end of the window occupies the highest loaded
     * byte. A shorter window leaves zeros above it, and those zeros are already included in
     * {@link #bitsConsumed}. The next payload bit is the highest bit that is not consumed.
     */
    protected long bits;

    /**
     * Number of high bits of {@link #bits} that hold no payload. {@link #init()} counts the end mark,
     * every 0-bit above it, and eight bits for each byte a short stream lacks. Each payload bit that is
     * read increases this value. {@link #load()} decreases it by eight for every byte shifted in.
     */
    protected int bitsConsumed;

    /**
     * Set by {@link #load()} when {@link #bitsConsumed} is above 64. The window no longer holds the next
     * bit, so decoding of this stream stops.
     */
    protected boolean overflow;

    /**
     * Loads the first window from {@code bd} and skips the end mark.
     *
     * @param bd byte source positioned on the last byte of the range
     * @throws RuntimeException when the last byte is {@code 0}
     */
    public BackwardInBitStream(BackwardInDecorator bd) {
        this.bd = bd;
        init();
    }

    /**
     * Loads up to eight bytes from the current cursor into {@link #bits} and sets {@link #bitsConsumed}
     * past the end mark. The cursor stops on the byte just before that window, or at {@code -1} when the
     * whole range fits in the window.
     *
     * @throws RuntimeException when the last byte is {@code 0} ({@code Bitstream end mark not present})
     */
    public void init() {
        int lastByte = bd.getLastByte();
        verify(lastByte != 0, "Bitstream end mark not present");

        int size = Math.min(bd.getTotalBytes(), BITS_TOTAL_BYTES);
        bits = bd.readUpToQword(size);
        bitsConsumed = BITS_TOTAL_BYTES - highestBit(lastByte) + (BITS_TOTAL_BYTES - size) * 8;
    }

    /**
     * Shifts one earlier byte into the low end of {@link #bits} for each fully consumed byte, until the
     * start of the range. Bits used inside the current byte stay in {@link #bitsConsumed}.
     * <p>
     * Returns {@code true} when the window cannot take another full reload. That is when more than 64
     * bits have been consumed ({@link #overflow} is set), every byte is already loaded, or the start of
     * the range is reached before each consumed byte is replaced. Returns {@code false} when decoding
     * can continue, including when fewer than eight bits are consumed and unread bytes still remain.
     *
     * @return {@code true} when the window cannot be fully refilled
     */
    public boolean load() {
        if (bd.getOffs() < 0)
            return true;

        int bytes = bitsConsumed / 8;

        if (bitsConsumed > BITS_TOTAL_BYTES)
            overflow = true;
        else {
            for (; bytes > 0 && bd.getOffs() >= 0; bytes--) {
                bits = (bits << 8) | bd.getByte();
                bitsConsumed -= 8;
            }
        }

        return bytes > 0;
    }

}
