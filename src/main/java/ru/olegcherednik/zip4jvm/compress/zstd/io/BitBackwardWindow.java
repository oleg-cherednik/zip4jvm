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

import lombok.RequiredArgsConstructor;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.highestBit;

/**
 * A 64-bit register over a {@link BackwardIn}. Each read takes one byte, from
 * the end of the range toward the start.
 *
 * @author Oleg Cherednik
 * @since 26.09.2026
 */
@RequiredArgsConstructor
public class BitBackwardWindow {

    protected final BackwardIn in;

    /**
     * Loaded window, little-endian. The byte nearest the end of the window occupies the highest loaded
     * byte. A shorter window leaves zeros above it, and those zeros are already included in
     * {@link #bitsConsumed}. The next payload bit is the highest bit that is not consumed.
     */
    protected long bits;

    /**
     * Number of high bits of {@link #bits} that hold no payload.
     */
    protected int bitsConsumed = Long.SIZE;
    protected boolean firstByte = true;

    /**
     * Retrieves total available bits.
     *
     * @return amount of available bits
     */
    public int availableBits() {
        return in.available() * 8 + loadedAvailableBits();
    }

    public int loadedAvailableBits() {
        return Long.SIZE - bitsConsumed;
    }

    /**
     * Peek up to {@code num} next bits, but do not move {@code bitsConsumed}.
     *
     * @param num amount of bit to peek ({@link Integer#SIZE} max)
     * @return bits
     */
    public int peekBitsAsInt(int num) {
        num = Math.min(Math.max(0, num), Integer.SIZE);
        loadRequiredBits(num);

        num = Math.min(loadedAvailableBits(), num);
        return num == 0 ? 0 : (int) ((bits << bitsConsumed) >>> (Long.SIZE - num));
    }

    public int readBitsAsInt(int num) {
        int value = peekBitsAsInt(num);
        bitsConsumed += Math.min(loadedAvailableBits(), num);
        return value;
    }

    protected void loadRequiredBits(int requiredBits) {
        if (requiredBits <= loadedAvailableBits())
            return;

        int bytesToRead = (int) Math.ceil((requiredBits - loadedAvailableBits()) / 8.0);

        for (int i = 0; i < bytesToRead && in.available() > 0; i++) {
            int b = in.getByte();
            bits = (bits << 8) | b;
            // TODO think about - this looks like business logic
            bitsConsumed -= firstByte ? highestBit((int) bits) + 1 : 8;
            firstByte = false;
        }
    }

}
