/*
 * Copyright 2019 Oleg Cherednik (oleg.cherednik@gmail.com)
 *
 * Licensed under The Apache Software License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package ru.olegcherednik.zip4jvm.compress.zstd.io;

import ru.olegcherednik.zip4jvm.compress.zstd.In;

import lombok.Getter;

import java.io.IOException;

/**
 * Sliding input window for block compression: history ({@code <= windowSize}) followed by the current block
 * ({@code <= blockSize}). Filled sequentially from {@link In}; match finders use random access inside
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
public final class SlideWindowByteArrayRandomAccessNew extends ByteArrayRandomAccess {

    private final int windowSize;
    private final int blockSize;

    /** End of valid data / next fill index. */
    private long pos1;

    public SlideWindowByteArrayRandomAccessNew(int windowSize, int blockSize) {
        super(windowSize + blockSize);
        this.windowSize = windowSize;
        this.blockSize = blockSize;
    }

    public boolean isBlockReady() {
        return available() >= blockSize;
    }

    /**
     * When there is no room for the next block, keep only the last {@code windowSize} bytes. Returns the slide
     * delta (0 if no slide), so hash tables can be rebased.
     */
    public int slide() {
        if (pos1 + blockSize <= buf.length || pos1 <= windowSize)
            return 0;

        int delta = (int) pos1 - windowSize;
        System.arraycopy(buf, delta, buf, 0, windowSize);
        pos1 = windowSize;
        offs = Math.max(0, offs - delta);
        limit = Math.max(0, limit - delta);
        return delta;
    }

    /**
     * Appends up to {@code want} bytes from {@code in} at {@link #pos1}. Sets
     * the current block view to the newly read range. Returns the number of
     * bytes read (0 at EOF).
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
        limit = offs + read;
        return read;
    }

    public void write(int b) {
        buf[(int) pos1] = (byte) (b & 0xFF);
        pos1++;
        limit = (int) pos1;
    }

    public void resetWrite() {
        offs = (int) pos1;
    }

}
