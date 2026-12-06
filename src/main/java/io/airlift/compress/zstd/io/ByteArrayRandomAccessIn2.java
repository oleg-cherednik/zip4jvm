package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.In;
import lombok.Getter;

import java.io.IOException;

/**
 * Sliding input window for block compression: history ({@code <= windowSize}) followed by the current block
 * ({@code <= blockMaxSize}). Filled sequentially from {@link In}; match finders use random access inside
 * {@link #buf}.
 *
 * <pre>
 * buf = [ history (&lt;= Window_Size) | current block (&lt;= Block_Maximum_Size) ]
 *                                   ^ blockStart                         ^ pos
 * </pre>
 *
 * @author Oleg Cherednik
 * @since 17.11.2026
 */
@Getter
public final class ByteArrayRandomAccessIn2 extends ByteArrayRandomAccess {

    private final int windowSize;
    private final int blockMaxSize;

    /** End of valid data / next fill index. */
    private long pos1;

    /** Bytes in the current block ({@code limit - blockStart}). */
    private int size;

    public ByteArrayRandomAccessIn2(int windowSize, int blockMaxSize) {
        super(windowSize + blockMaxSize);
        this.windowSize = windowSize;
        this.blockMaxSize = blockMaxSize;
    }

    /**
     * When there is no room for the next block, keep only the last {@code windowSize} bytes. Returns the slide
     * delta (0 if no slide), so hash tables can be rebased.
     */
    public int slide() {
        if (pos1 + blockMaxSize <= buf.length || pos1 <= windowSize)
            return 0;

        int delta = (int) pos1 - windowSize;
        System.arraycopy(buf, delta, buf, 0, windowSize);
        pos1 = windowSize;
        offs = Math.max(0, offs - delta);
        limit = Math.max(0, limit - delta);
        return delta;
    }

    /**
     * Appends up to {@code want} bytes from {@code in} at {@link #pos1}. Sets the current block view to the newly
     * read range. Returns the number of bytes read (0 at EOF).
     */
    public int fill(In in, int want) throws IOException {
        int toRead = Math.min(want, buf.length - (int) pos1);
        if (toRead <= 0)
            return 0;

        int read = in.read(buf, (int) pos1, toRead);

        if (read <= 0)
            return 0;

        offs = (int) pos1;
        pos1 += read;
        size = read;
        limit = offs + read;
        return read;
    }

    public int available() {
        return limit - offs;
    }

    @Override
    public String toString() {
        return String.format("pos: %s, blockStart: %s, offs: %s, size: %s, limit: %s",
                             pos1, offs, offs, size, limit);
    }

}
