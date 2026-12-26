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

import ru.olegcherednik.zip4jvm.utils.BitUtils;

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import ru.olegcherednik.zip4jvm.compress.zstd.Out;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MIN_WINDOW_LOG;
import static ru.olegcherednik.zip4jvm.utils.BitUtils.BIT0;
import static ru.olegcherednik.zip4jvm.utils.BitUtils.BIT1;
import static ru.olegcherednik.zip4jvm.utils.BitUtils.BIT2;
import static ru.olegcherednik.zip4jvm.utils.BitUtils.BIT3;
import static ru.olegcherednik.zip4jvm.utils.BitUtils.BIT4;
import static ru.olegcherednik.zip4jvm.utils.BitUtils.BIT5;
import static ru.olegcherednik.zip4jvm.utils.BitUtils.BIT6;
import static ru.olegcherednik.zip4jvm.utils.BitUtils.BIT7;

/**
 * see: 3.1.1.1.2.
 *
 * @author Oleg Cherednik
 * @since 18.11.2026
 */
@Getter
@RequiredArgsConstructor
public class WindowDescriptor {

    private final int mantissa;
    private final int exponent;

    public WindowDescriptor(int windowSize) {
        int base = Integer.highestOneBit(windowSize);

        exponent = 32 - Integer.numberOfLeadingZeros(base) - 1;

        if (exponent < MIN_WINDOW_LOG)
            throw new IllegalArgumentException("Minimum window size is " + (1 << MIN_WINDOW_LOG));

        int remainder = windowSize - base;

        if (remainder % (base / 8) != 0)
            throw new IllegalArgumentException(
                    "Window size of magnitude 2^" + exponent + " must be multiple of " + (base / 8));

        // mantissa is guaranteed to be between 0-7
        mantissa = remainder / (base / 8);
    }

    public static WindowDescriptor decode(In in) {
        int b = in.readByte();
        int mantissa = BitUtils.getValue(b, BIT0 | BIT1 | BIT2);
        int exponent = BitUtils.getValue(b, BIT3 | BIT4 | BIT5 | BIT6 | BIT7);
        return new WindowDescriptor(mantissa, exponent);
    }

    public void encode(Out out) {
        int encoded = ((exponent - MIN_WINDOW_LOG) << 3) | mantissa;
        out.writeByte((byte) encoded);
    }

    public long getWindowSize() {
        long base = 1L << (MIN_WINDOW_LOG + exponent);
        return base + (base / 8) * mantissa;
    }

}
