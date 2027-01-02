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
package ru.olegcherednik.zip4jvm.compress.zstd;

import ru.olegcherednik.zip4jvm.compress.zstd.io.ByteArrayRandomAccess;

import org.testng.annotations.Test;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Test
public class OutputStreamToOutAdapterTest {

    public void shouldWriteLittleEndianValuesAndCountStreamWrites() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (OutputStreamToOutAdapter out = new OutputStreamToOutAdapter(bytes)) {
            out.writeByte(0xFF);
            out.writeWord(0xABCD);
            out.writeDword(0xFD2FB528L);
            out.write(1);
            out.write(new byte[] { 2, 3 });
            assertThat(out.getOffs()).isEqualTo(10);
            assertThat(out.available()).isEqualTo(out.getLimit() - 10);
        }

        assertThat(bytes.toByteArray()).containsExactly(0xFF, 0xCD, 0xAB, 0x28, 0xB5, 0x2F, 0xFD, 1, 2, 3);
    }

    public void shouldCopyFromCurrentOffsetAcrossBufferBoundaries() throws IOException {
        byte[] data = new byte[16387];

        for (int i = 0; i < data.length; i++)
            data[i] = (byte) i;

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (OutputStreamToOutAdapter out = new OutputStreamToOutAdapter(bytes);
             ByteArrayRandomAccess in = new ByteArrayRandomAccess(data)) {
            in.setOffs(1);
            out.copyMemory(in, 16385);
            assertThat(in.available()).isEqualTo(1);
            assertThat(out.getOffs()).isEqualTo(16385);
            out.copyMemory(in);
            assertThat(bytes.toByteArray()).isEqualTo(Arrays.copyOfRange(data, 1, data.length));
            assertThatThrownBy(() -> out.copyMemory(in, 1)).isInstanceOf(EOFException.class);
        }
    }

}
