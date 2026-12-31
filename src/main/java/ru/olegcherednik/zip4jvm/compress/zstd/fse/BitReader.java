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
package ru.olegcherednik.zip4jvm.compress.zstd.fse;

import ru.olegcherednik.zip4jvm.compress.zstd.In;

import lombok.RequiredArgsConstructor;

/**
 * Forward (little-endian, least significant bit first) bit reader over {@link In}.
 * <p>
 * Bytes are pulled from the input <b>lazily, one at a time, and only when their bits are actually
 * required</b>, therefore the input offset is always {@code ceil(readBits / 8)} bytes ahead of the
 * position it had when the reader was created; i.e. when the last bit of the FSE table has been
 * consumed, {@code in} points exactly to the first byte behind the table.
 * <p>
 * Bits behind the end of the available data are read as zero (and mark the reader as overflown).
 *
 * @author Oleg Cherednik
 * @since 12.09.2026
 */
@RequiredArgsConstructor
final class BitReader {

    private final In in;
    private final int totalBytes;

    /**
     * buffered bits; the least significant bit is the next bit to be read
     */
    private long buf;
    /**
     * number of valid bits in {@link #buf}
     */
    private int bufBits;
    /**
     * total number of bits consumed so far
     */
    private int readBits;
    /**
     * total number of bytes pulled out of {@link #in} so far
     */
    private int readBytes;

    /**
     * Next {@code num} bits, without consuming them.
     */
    public int peekBitsAsInt(int num) {
        num = Math.min(num, Integer.SIZE);
        loadRequiredBits(num);
        return (int) (buf & ((1L << num) - 1));
    }

    @SuppressWarnings("checkstyle:VariableDeclarationUsageDistance")
    public int readBitsAsInt(int num) {
        int res = peekBitsAsInt(num);
        buf >>>= num;
        bufBits -= num;
        readBits += num;
        return res;
    }

    /**
     * {@code true} if more bits were consumed than the input actually contains
     */
    public boolean isOverflow() {
        return readBits > totalBytes * 8;
    }

    private void loadRequiredBits(int requiredBits) {
        while (bufBits < requiredBits) {
            if (readBytes < totalBytes) {
                buf |= (long) (in.readByte() & 0xFF) << bufBits;
                readBytes++;
            }

            bufBits += 8;
        }
    }
}
