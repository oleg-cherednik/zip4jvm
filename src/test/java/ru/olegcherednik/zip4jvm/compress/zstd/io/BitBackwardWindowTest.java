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

import org.testng.annotations.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Oleg Cherednik
 * @since 23.12.2026
 */
@Test
public class BitBackwardWindowTest {

    public void shouldCorrectlyCountAvailableBits() throws IOException {
        byte[] data = {
                (byte) 0b11010101,
                (byte) 0b11011001
        };
        int totalBits = data.length * 8;

        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));
        BitBackwardWindow bbw = new BitBackwardWindow(in);

        assertThat(bbw.availableBits()).isEqualTo(totalBits);
        assertThat(bbw.readBitsAsInt(4)).isEqualTo(0b1101);
        assertThat(bbw.availableBits()).isEqualTo(totalBits - 4);
    }

    public void shouldPeekAndThenReadCorrectlyUpToIntBits() throws IOException {
        byte[] data = {
                (byte) 0b11010101,
                (byte) 0b10101010,
                (byte) 0b10101011,
                (byte) 0b11011001
        };
        int totalBits = data.length * 8;

        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));
        BitBackwardWindow bbw = new BitBackwardWindow(in);

        assertThat(bbw.availableBits()).isEqualTo(totalBits);
        assertThat(bbw.peekBitsAsInt(4)).isEqualTo(0b1101);
        assertThat(bbw.availableBits()).isEqualTo(totalBits);
        assertThat(bbw.readBitsAsInt(4)).isEqualTo(0b1101);
        assertThat(bbw.availableBits()).isEqualTo(totalBits - 4);

        assertThat(bbw.peekBitsAsInt(10)).isEqualTo(0b1001_101010);
        assertThat(bbw.availableBits()).isEqualTo(totalBits - 4);
        assertThat(bbw.readBitsAsInt(10)).isEqualTo(0b1001_101010);
        assertThat(bbw.availableBits()).isEqualTo(totalBits - 14);

        assertThat(bbw.peekBitsAsInt(17)).isEqualTo(0b11_10101010_1101010);
        assertThat(bbw.availableBits()).isEqualTo(totalBits - 14);
        assertThat(bbw.readBitsAsInt(17)).isEqualTo(0b11_10101010_1101010);
        assertThat(bbw.availableBits()).isEqualTo(totalBits - 31);

        // 1bit more to read
        assertThat(bbw.peekBitsAsInt(5)).isEqualTo(0b1);
        assertThat(bbw.availableBits()).isEqualTo(totalBits - 31);
        assertThat(bbw.readBitsAsInt(5)).isEqualTo(0b1);
        assertThat(bbw.availableBits()).isEqualTo(0);
    }

    public void shouldPeekAndThenReadCorrectlyZeroBits() throws IOException {
        byte[] data = {
                (byte) 0b00000100,
                (byte) 0b01001001,
                (byte) 0b01010100,
                (byte) 0b01011111,
                (byte) 0b01001000,
                (byte) 0b01101011,
                (byte) 0b01010001,
                (byte) 0b11000111
        };
        int totalBits = data.length * 8;

        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));
        BitBackwardWindow bbw = new BitBackwardWindow(in);

        assertThat(bbw.availableBits()).isEqualTo(totalBits);
        assertThat(bbw.peekBitsAsInt(0)).isEqualTo(0);
        assertThat(bbw.availableBits()).isEqualTo(totalBits);
        assertThat(bbw.readBitsAsInt(0)).isEqualTo(0);
        assertThat(bbw.availableBits()).isEqualTo(totalBits);
    }

    public void shouldNotMoveConsumeBitsWhenPeekBits() throws IOException {
        byte[] data = { (byte) 0b11010110 };

        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));
        BitBackwardWindow bbw = new BitBackwardWindow(in);

        assertThat(bbw.peekBitsAsInt(3)).isEqualTo(0b110);
        assertThat(bbw.peekBitsAsInt(3)).isEqualTo(0b110);
        bbw.bitsConsumed += 3;

        assertThat(bbw.peekBitsAsInt(3)).isEqualTo(0b101);
        assertThat(bbw.peekBitsAsInt(3)).isEqualTo(0b101);
        bbw.bitsConsumed += 3;

        assertThat(bbw.peekBitsAsInt(2)).isEqualTo(0b10);
        assertThat(bbw.peekBitsAsInt(2)).isEqualTo(0b10);
        bbw.bitsConsumed += 2;
    }

    public void shouldMoveConsumeBitsWhenGetBits() throws IOException {
        byte[] data = {
                (byte) 0b11010110,
                (byte) 0b11010101,
                (byte) 0b10101010,
                (byte) 0b10101011,
                (byte) 0b11011001
        };

        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));
        BitBackwardWindow bbw = new BitBackwardWindow(in);

        assertThat(bbw.readBitsAsInt(3)).isEqualTo(0b110);
        assertThat(bbw.readBitsAsInt(3)).isEqualTo(0b110);
        assertThat(bbw.readBitsAsInt(2)).isEqualTo(0b1);
    }

}
