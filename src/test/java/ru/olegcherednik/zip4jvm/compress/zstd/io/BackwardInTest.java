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

import org.apache.commons.io.IOUtils;
import org.testng.annotations.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Oleg Cherednik
 * @since 07.12.2026
 */
@Test
@SuppressWarnings("PMD.CloseResource")
public class BackwardInTest {

    public void shouldCopyTheRequestedRangeAndKeepItsStartPosition() throws IOException {
        byte[] data = { 0x01, 0x02, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77 };
        ByteArrayRandomAccess in = new ByteArrayRandomAccess(data, 2, data.length);
        BackwardIn bi = new BackwardIn(BoundInDecorator.create(in, 3));

        assertThat(bi.getTotalBytes()).isEqualTo(3);
        assertThat(in.getPos()).isEqualTo(5);
        assertThat(bi.toString()).isEqualTo("offs: 2, total: 3");
    }

    public void shouldReadBytesFromTheEndTowardTheStart() throws IOException {
        byte[] data = { 0x11, 0x22, 0x33, 0x44 };
        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));

        assertThat(in.getByte()).isEqualTo(0x44);
        assertThat(in.getByte()).isEqualTo(0x33);
        assertThat(in.getByte()).isEqualTo(0x22);
        assertThat(in.getByte()).isEqualTo(0x11);
    }

    public void shouldReadLongAsLittleEndianOfTheLastEightBytes() throws IOException {
        byte[] data = { 0x01, 0x02 };
        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));

        assertThat(in.getByte()).isEqualTo(0x02);
        assertThat(in.getByte()).isEqualTo(0x01);
    }

    public void shouldNotMoveCursorWhenCountingConsumedBits() throws IOException {
        byte[] data = { 0x11, 0x22, 0x70 };
        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));

        assertThat(in.getByte()).isEqualTo(0x70);
    }

    public void shouldCorrectlyCountAvailableBytes() throws IOException {
        byte[] data = { 0x11, 0x22, 0x70 };
        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));

        assertThat(in.available()).isEqualTo(3);

        in.getByte();
        assertThat(in.available()).isEqualTo(2);

        in.getByte();
        assertThat(in.available()).isEqualTo(1);

        in.getByte();
        assertThat(in.available()).isEqualTo(0);
        assertThat(in.getByte()).isEqualTo(IOUtils.EOF);
    }

}
