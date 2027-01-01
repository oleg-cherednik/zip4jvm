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

import ru.olegcherednik.zip4jvm.compress.zstd.Out;
import ru.olegcherednik.zip4jvm.utils.BitUtils;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class BitMaskOutputStream implements AutoCloseable {

    private static final long[] BIT_MASK = {
            0x0, 0x1, 0x3, 0x7, 0xF, 0x1F,
            0x3F, 0x7F, 0xFF, 0x1FF, 0x3FF, 0x7FF,
            0xFFF, 0x1FFF, 0x3FFF, 0x7FFF, 0xFFFF, 0x1FFFF,
            0x3FFFF, 0x7FFFF, 0xFFFFF, 0x1FFFFF, 0x3FFFFF, 0x7FFFFF,
            0xFFFFFF, 0x1FFFFFF, 0x3FFFFFF, 0x7FFFFFF, 0xFFFFFFF, 0x1FFFFFFF,
            0x3FFFFFFF, 0x7FFFFFFF }; // up to 31 bits

    private final Out out;

    private long container;
    private int bitCount;

    public void addBits(int value, int bits) {
        container |= (value & BIT_MASK[bits]) << bitCount;
        bitCount += bits;
        flush();
    }

    private void flush() {
        int bytes = BitUtils.toBytes(bitCount);

        for (int i = 0; i < bytes; i++) {
            out.writeByte((byte) container);
            container >>>= 8;
        }

        bitCount &= 0b111;
    }

    // ---------- AutoCloseable ----------

    @Override
    public void close() {
        container |= 1L << bitCount;
        bitCount += 1;

        flush();

        if (bitCount > 0)
            out.writeByte((byte) container);
    }

}
