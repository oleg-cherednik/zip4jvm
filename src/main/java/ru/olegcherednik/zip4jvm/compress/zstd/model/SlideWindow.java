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
 *                                   ^ block start                         ^ writePos         ^ capacity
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
    private int writePos;
    @Getter(AccessLevel.NONE)
    private int readPos;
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

        writePos = 0;
        readPos = 0;
        blockStart = 0;
    }

    /*
     * when there is no room for the next block, only the last Window_Size
     * bytes are kept (matches cannot refer further back)
     */
    public void slide() {
        if (writePos + blockMaxSize <= capacity || writePos <= windowSize)
            return;

        System.arraycopy(buf, writePos - windowSize, buf, 0, windowSize);
        writePos = windowSize;
    }

    // the decoded size of the block started at writePos cannot exceed Block_Maximum_Size and the window
    public int getBlockOutputLimit() {
        return Math.min(capacity, writePos + blockMaxSize);
    }

    /**
     * Appends an LZ77 match starting {@code offset} bytes before the current position.
     * Overlapping matches repeat the pattern every {@code offset} bytes.
     */
    public void copyMatch(int offset, int length) {
        int lo = writePos - offset;
        int hi = writePos;
        int remaining = length;

        while (remaining > 0) {
            // [lo, hi) is already written and never overlaps [hi, hi + bytes); for overlapped match the
            // distance doubles on every iteration as the copied part is a repetition of the source pattern
            int bytes = Math.min(hi - lo, remaining);
            System.arraycopy(buf, lo, buf, hi, bytes);
            hi += bytes;
            remaining -= bytes;
        }

        writePos = hi;
    }

    public boolean hasRemaining() {
        return readPos < writePos;
    }

    public int readByte() {
        int b = buf[readPos] & 0xFF;
        readPos++;
        return b;
    }

    public int write(In in, int len) throws IOException {
        int nowRead = in.read(buf, writePos, len);

        if (nowRead > 0)
            writePos += nowRead;

        return nowRead;
    }

    public void write(byte[] literalsBase, int literalsAddress, int literalsLength) {
        System.arraycopy(literalsBase, literalsAddress, buf, writePos, literalsLength);
        writePos += literalsLength;
    }

    public void fill(In in, int len) {
        Arrays.fill(buf, writePos, writePos + len, (byte) in.readByte());
        writePos += len;
    }

    public void markBlockStart() {
        blockStart = writePos;
        readPos = writePos;
    }

    public int getDecodedSize() {
        return writePos - blockStart;
    }

    public int available() {
        return getBlockOutputLimit() - writePos;
    }

    public void updateChecksum(Checksum checksum) {
        checksum.update(buf, blockStart, getDecodedSize());
    }

}
