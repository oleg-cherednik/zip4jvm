package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.In;
import lombok.Getter;

import java.io.IOException;

/**
 * Sliding input buffer for block compression: history ({@code <= windowSize}) followed by the current block
 * ({@code <= blockMaxSize}). Filled sequentially from {@link In}.
 *
 * <pre>
 * buf = [ history (&lt;= Window_Size) | current block (&lt;= Block_Maximum_Size) ]
 *                                   ^ blockStart                         ^ pos
 * </pre>
 *
 * @author Oleg Cherednik
 * @since 06.12.2026
 */
@Getter
public final class InputSlideWindow {

    private final byte[] buf;
    private final int windowSize;
    private final int blockMaxSize;

    /** End of valid data / next fill index. */
    private int pos;
    /** Start of the current block inside {@link #buf}. */
    private int blockStart;

    public InputSlideWindow(int windowSize, int blockMaxSize) {
        this.windowSize = windowSize;
        this.blockMaxSize = blockMaxSize;
        buf = new byte[windowSize + blockMaxSize];
    }

    /**
     * When there is no room for the next block, keep only the last {@code windowSize} bytes. Returns the slide
     * delta (0 if no slide), so hash tables can be rebased.
     */
    public int slide() {
        if (pos + blockMaxSize <= buf.length || pos <= windowSize)
            return 0;

        int delta = pos - windowSize;
        System.arraycopy(buf, delta, buf, 0, windowSize);
        pos = windowSize;
        blockStart = Math.max(0, blockStart - delta);
        return delta;
    }

    /**
     * Appends up to {@code want} bytes from {@code in} at {@link #pos}. The current block starts at the previous
     * {@code pos}. Returns the number of bytes read (0 at EOF).
     */
    public int fill(In in, int want) throws IOException {
        int toRead = Math.min(want, buf.length - pos);
        if (toRead <= 0)
            return 0;

        int read = in.read(buf, pos, toRead);

        if (read <= 0)
            return 0;

        blockStart = pos;
        pos += read;
        return read;
    }

}
