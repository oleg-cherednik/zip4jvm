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
package ru.olegcherednik.zip4jvm.compress.zstd.model;

import ru.olegcherednik.zip4jvm.compress.zstd.In;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.ArrayUtils;

import java.io.IOException;
import java.util.Arrays;
import java.util.zip.Checksum;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAX_BLOCK_SIZE;

/**
 * Decoded data of the current frame: the history for matches (up to
 * {@code Window_Size} bytes) followed by the current block. The output is
 * write-only, so matches are copied within this buffer and only finished blocks
 * go to the output.
 * <pre>
 * buf = [ history (<= Window_Size) | current block (<= Block_Maximum_Size) | free space ]
 *                                   ^ block start                         ^ pos         ^ capacity
 * </pre>
 *
 * @author Oleg Cherednik
 * @see <a href="https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.1.2">RFC 8878, 3.1.1.1.2.
 *         Window_Descriptor</a>
 * @since 26.10.2026
 */
@Getter
public class SlideWindow {

    @Getter(AccessLevel.NONE)
    private byte[] buf = ArrayUtils.EMPTY_BYTE_ARRAY;
    private int capacity;
    // next write position in buf
    @Setter
    private int pos;
    private int windowSize;
    // Block_Maximum_Size = min(Window_Size, 128 KB)
    // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.2.3
    private int blockMaxSize;
    private int blockStart;

    public void init(int windowSize, long contentSize) {
        this.windowSize = windowSize;
        blockMaxSize = Math.min(windowSize, MAX_BLOCK_SIZE);

        // the whole frame fits into the window - it is never slid; otherwise there is a room for one more window to
        // slide it not after every block
        capacity = contentSize != FrameHeader.UNKNOWN_SIZE && contentSize <= windowSize
                   ? (int) contentSize
                   : 2 * windowSize + blockMaxSize;

        if (buf.length < capacity)
            buf = new byte[capacity];

        pos = 0;
        blockStart = 0;
    }

    /*
     * when there is no room for the next block, only the last Window_Size
     * bytes are kept (matches cannot refer further back)
     */
    public void slide() {
        if (pos + blockMaxSize <= capacity || pos <= windowSize)
            return;

        System.arraycopy(buf, pos - windowSize, buf, 0, windowSize);
        pos = windowSize;
    }

    // the decoded size of the block started at pos cannot exceed Block_Maximum_Size and the window
    public int getBlockOutputLimit() {
        return Math.min(capacity, pos + blockMaxSize);
    }

    /**
     * Copies {@code length} bytes from {@code lo} to {@code hi} within the
     * {@link #buf} (LZ77 match). The source may overlap the destination
     * ({@code hi - lo < length}): then the output repeats with period
     * {@code hi - lo}.
     */
    public void copyMatch(int lo, int hi, int length) {
        int remaining = length;

        while (remaining > 0) {
            // [lo, hi) is already written and never overlaps [hi, hi + bytes); for overlapped match the
            // distance doubles on every iteration as the copied part is a repetition of the source pattern
            int bytes = Math.min(hi - lo, remaining);
            System.arraycopy(buf, lo, buf, hi, bytes);
            hi += bytes;
            remaining -= bytes;
        }
    }

    public int readByte(int offs) {
        return buf[offs] & 0xFF;
    }

    public int read(In in, int len) throws IOException {
        int nowRead = in.read(buf, pos, len);
        pos += len;
        return nowRead;
    }

    public void write(byte[] literalsBase, int literalsAddress, int curOutOffs, int literalsLength) {
        System.arraycopy(literalsBase, literalsAddress, buf, curOutOffs, literalsLength);
    }

    public void fill(In in, int len) {
        Arrays.fill(buf, pos, pos + len, (byte) in.readByte());
        pos += len;
    }

    public void markBlockStart() {
        blockStart = pos;
    }

    public int getDecodedSize() {
        return pos - blockStart;
    }

    public int available() {
        return getBlockOutputLimit() - pos;
    }

    public void updateChecksum(Checksum checksum) {
        checksum.update(buf, blockStart, getDecodedSize());
    }

}
