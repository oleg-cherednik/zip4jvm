package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.In;
import lombok.Getter;
import lombok.Setter;

import java.io.IOException;

import static io.airlift.compress.zstd.model.Constants.SIZE_OF_BYTE;
import static io.airlift.compress.zstd.model.Constants.SIZE_OF_DWORD;
import static io.airlift.compress.zstd.model.Constants.SIZE_OF_QWORD;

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
    /** Start of the current block inside {@link #buf}. */
    private int blockStart;

    /** Bytes in the current block ({@code limit - blockStart}). */
    private int size;
    /** End of the current block ({@code blockStart + size}). */
    private int limit1;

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
        blockStart = Math.max(0, blockStart - delta);
        offs = Math.max(0, offs - delta);
        limit1 = Math.max(0, limit1 - delta);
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

        blockStart = (int) pos1;
        pos1 += read;
        offs = blockStart;
        size = read;
        limit1 = blockStart + read;
        return read;
    }

    public int available() {
        return limit1 - blockStart;
    }

    @Override
    public String toString() {
        return String.format("pos: %s, blockStart: %s, offs: %s, size: %s, limit: %s",
                             pos1, blockStart, offs, size, limit1);
    }

}
