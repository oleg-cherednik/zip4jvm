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
import org.apache.commons.io.IOUtils;

import java.io.IOException;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.SIZE_OF_BYTE;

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
public class BackwardIn {

    private final byte[] buf;
    @Getter
    private final int totalBytes;
    /**
     * Index of the next byte {@link #getByte()} returns. It starts at {@link #getTotalBytes()} {@code - 1} and
     * decreases by one for each byte read. {@code -1} means every byte has been read.
     */
    @Getter
    private int offs;

    public BackwardIn(In in) throws IOException {
        buf = new byte[in.available()];
        totalBytes = in.read(buf, 0, buf.length);
        offs = totalBytes - 1;
    }

    public int available() {
        return offs < 0 ? 0 : offs + 1;
    }

    /**
     * Returns the byte at {@link #offs} as an unsigned value ({@code 0..255})
     * and moves the cursor one byte toward the start of the range.
     *
     * @return a byte from the stream or {@link IOUtils#EOF} in case of no more
     *         available bytes to read
     */
    public int getByte() {
        if (offs < 0)
            return IOUtils.EOF;

        int res = buf[offs] & 0xFF;
        offs -= SIZE_OF_BYTE;
        return res;
    }

    // ---------- Object ----------

    @Override
    public String toString() {
        return String.format("offs: %d, total: %d", offs, buf.length);
    }

}
