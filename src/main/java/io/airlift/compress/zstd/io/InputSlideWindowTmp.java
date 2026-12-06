package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.In;
import lombok.Getter;
import org.apache.commons.io.IOUtils;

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
public final class InputSlideWindowTmp {

    private final byte[] buf;
    private final int windowSize;
    private final int blockSize;

    /** End of valid data / next fill index. */
    private int blockEnd;
    /** Start of the current block inside {@link #buf}. */
    private int blockLo;
    private boolean full;

    public InputSlideWindowTmp(int windowSize, int blockSize) {
        this.windowSize = windowSize;
        this.blockSize = blockSize;
        buf = new byte[windowSize + blockSize];
    }

    /**
     * Appends up to {@code size} bytes from {@code in} at {@link #blockEnd}. The current block starts at the previous
     * {@code pos}. Returns the number of bytes read (0 at EOF).
     */
    public int fill(In in, int size) throws IOException {
        int toRead = Math.min(blockSize, size);

        if (toRead <= 0)
            return IOUtils.EOF;

        int nowRead1 = in.read(buf, blockEnd, Math.min(toRead, buf.length - blockEnd));

        if (nowRead1 <= 0)
            return IOUtils.EOF;

        blockLo = blockEnd;
        blockEnd = (blockEnd + nowRead1) % buf.length;

        if (nowRead1 < size) {
            full = true;
            int nowRead2 = in.read(buf, blockEnd, Math.min(toRead - nowRead1, blockLo));

            if (nowRead2 > 0)
                blockEnd += nowRead2;

            return nowRead1 + Math.max(nowRead2, 0);
        }

        return nowRead1;
    }

    /**
     * When there is no room for the next block, keep only the last {@code windowSize} bytes. Returns the slide
     * delta (0 if no slide), so hash tables can be rebased.
     */
    public int slide() {
//        if (blockEnd + blockSize <= buf.length || blockEnd <= windowSize)
//            return 0;
//
//        int delta = blockEnd - windowSize;
//        System.arraycopy(buf, delta, buf, 0, windowSize);
//        blockEnd = windowSize;
//        blockLo = Math.max(0, blockLo - delta);
//        return delta;
        return 0;
    }

}
