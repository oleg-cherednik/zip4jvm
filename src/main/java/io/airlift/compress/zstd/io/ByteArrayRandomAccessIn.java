package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.In;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import java.io.IOException;

import static io.airlift.compress.zstd.model.Constants.SIZE_OF_BYTE;
import static io.airlift.compress.zstd.model.Constants.SIZE_OF_DWORD;
import static io.airlift.compress.zstd.model.Constants.SIZE_OF_QWORD;

/**
 * Random-access cursor over an {@link InputSlideWindow}. The window keeps match history and the current block;
 * {@link #offs} walks that buffer for {@link #getByte()}, {@link #getInt()} and {@link #getLong()}.
 *
 * @author Oleg Cherednik
 * @since 17.11.2026
 */
@Getter
public final class ByteArrayRandomAccessIn {

    @Getter(AccessLevel.NONE)
    private final InputSlideWindow window;

    /** Cursor for {@link #getByte()} / {@link #getInt()} / {@link #getLong()}. */
    @Setter
    private int offs;
    /** Bytes in the current block ({@code limit - blockStart}). */
    @Setter
    private int size;
    /** End of the current block ({@code blockStart + size}). */
    @Setter
    private int limit;

    public ByteArrayRandomAccessIn(int windowSize, int blockMaxSize) {
        window = new InputSlideWindow(windowSize, blockMaxSize);
    }

    /**
     * When there is no room for the next block, keep only the last {@code windowSize} bytes. Returns the slide
     * delta (0 if no slide), so hash tables can be rebased. The read cursor moves with the buffer.
     */
    public int slide() {
        int delta = window.slide();

        if (delta > 0) {
            offs = Math.max(0, offs - delta);
            limit = Math.max(0, limit - delta);
        }

        return delta;
    }

    /**
     * Appends up to {@code want} bytes from {@code in}. Sets the current block view to the newly read range.
     * Returns the number of bytes read (0 at EOF).
     */
    public int fill(In in, int want) throws IOException {
        int read = window.fill(in, want);

        if (read <= 0)
            return 0;

        offs = window.getBlockStart();
        size = read;
        limit = offs + read;
        return read;
    }

    public byte[] getBuf() {
        return window.getBuf();
    }

    public int getWindowSize() {
        return window.getWindowSize();
    }

    public int getBlockMaxSize() {
        return window.getBlockMaxSize();
    }

    public int getPos() {
        return window.getPos();
    }

    public int getBlockStart() {
        return window.getBlockStart();
    }

    public int available() {
        return limit - offs;
    }

    public int getByte() {
        int res = window.getBuf()[offs] & 0xFF;
        offs += SIZE_OF_BYTE;
        return res;
    }

    public int getInt() {
        byte[] buf = window.getBuf();
        long val = 0;

        for (int i = 0; i < SIZE_OF_DWORD; i++)
            val = ((long) (buf[offs + i] & 0xFF) << 8 * i) | val;

        offs += SIZE_OF_DWORD;
        return (int) val;
    }

    public long getLong() {
        byte[] buf = window.getBuf();
        long val = 0;

        for (int i = 0; i < SIZE_OF_QWORD; i++)
            val = ((long) (buf[offs + i] & 0xFF) << 8 * i) | val;

        offs += SIZE_OF_QWORD;
        return val;
    }

    @Override
    public String toString() {
        return String.format("pos: %s, blockStart: %s, offs: %s, size: %s, limit: %s",
                             window.getPos(), window.getBlockStart(), offs, size, limit);
    }

}
