/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.In;
import lombok.Getter;

import java.io.IOException;

import static io.airlift.compress.zstd.model.Constants.SIZE_OF_BYTE;
import static io.airlift.compress.zstd.model.Constants.SIZE_OF_QWORD;

/**
 * Copies a forward range from an {@link In} and reads it from the last byte back toward the first. Huffman
 * symbols and FSE bitstreams are consumed this way: decoding starts at the end of the section.
 * <p>
 * A bitstream is a byte-aligned little-endian stream. Bits are numbered from the low end of each byte, and the
 * stream is read from right to left:
 * <pre>
 * ... [16 17 18 19 20 21 22 23] [8 9 10 11 12 13 14 15] [0 1 2 3 4 5 6 7]
 * </pre>
 * The last byte holds the end mark. After the last payload bit the compressor writes one 1-bit and fills the
 * rest of that byte with zeros, so the last byte is never 0. Decoding skips that 1-bit and the 0-bits above it.
 * <a href="https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.2">RFC 8878, section 3.1.1.3.2.1.2</a>,
 * <a href="https://www.rfc-editor.org/rfc/rfc8878.html#section-4.2">RFC 8878, section 4.2</a>.
 */
public class BackwardInDecorator {

    private final byte[] buf;

    /**
     * Index of the next byte {@link #getByte()} returns. It starts at {@link #getTotalBytes()} {@code - 1} and
     * decreases by one for each byte read. {@code -1} means every byte has been read.
     */
    @Getter
    private int offs;

    public BackwardInDecorator(In in) throws IOException {
        this(in, in.available());
    }

    /**
     * Copies {@code totalBytes} from {@code in} and places the cursor on the last copied byte.
     *
     * @param in         source, positioned at the first byte of the range
     * @param totalBytes number of bytes to copy
     * @throws IOException when {@code in} fails while the range is read
     */
    public BackwardInDecorator(In in, int totalBytes) throws IOException {
        buf = new byte[totalBytes];
        offs = buf.length - 1;
        in.read(buf, 0, totalBytes);
    }

    /** Size of the copied range, in bytes. */
    public int getTotalBytes() {
        return buf.length;
    }

    /**
     * Unsigned value ({@code 0..255}) of the last copied byte. That byte carries the bitstream end mark. The
     * cursor does not move.
     */
    public int getLastByte() {
        return buf[buf.length - 1] & 0xFF;
    }

    /**
     * Returns the byte at {@link #offs} as an unsigned value ({@code 0..255}) and moves the cursor one byte
     * toward the start of the range.
     */
    public int getByte() {
        int res = buf[offs] & 0xFF;
        offs -= SIZE_OF_BYTE;
        return res;
    }

    /**
     * Reads eight bytes from the cursor toward the start of the range and returns them as a little-endian
     * {@code long}. Bytes are shifted in from the low end, so the first byte read, the one nearest the end of
     * the range, becomes the high byte. The memory order {@code 11 22 33 44 55 66 77 88} yields
     * {@code 0x8877665544332211}.
     */
    public long readQword() {
        long val = 0;

        for (int i = 0; i < SIZE_OF_QWORD; i++)
            val = (val << 8) | getByte();

        return val;
    }

    public long readUpToQword(int size) {
        int maxSize = Math.min(size, SIZE_OF_QWORD);
        long res = 0;

        for (int i = 0; i < maxSize; i++)
            res = (res << 8) | getByte();

        return res;
    }

    // ---------- Object ----------

    @Override
    public String toString() {
        return String.format("offs: %d, total: %d", offs, buf.length);
    }

}
