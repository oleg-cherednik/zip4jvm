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
package ru.olegcherednik.zip4jvm.io.in.file.random;

import ru.olegcherednik.zip4jvm.io.ByteOrder;
import ru.olegcherednik.zip4jvm.io.in.DataInput;
import ru.olegcherednik.zip4jvm.utils.PathUtils;

import lombok.Getter;
import org.apache.commons.io.IOUtils;

import java.util.Arrays;

import static ru.olegcherednik.zip4jvm.utils.ValidationUtils.requireLessOrEqual;
import static ru.olegcherednik.zip4jvm.utils.ValidationUtils.requireZeroOrPositive;

/**
 * An implementation of {@link DataInput} base on given byte array.
 *
 * @author Oleg Cherednik
 * @since 05.10.2026
 */
public class ByteArrayDataInput extends BaseRandomAccessDataInput {

    private final byte[] buf;
    @Getter
    private long absOffs;

    public ByteArrayDataInput(byte[] buf) {
        super(buf.length, ByteOrder.LITTLE_ENDIAN);
        this.buf = Arrays.copyOf(buf, buf.length);
    }

    // ---------- RandomAccessDataInput ----------

    @Override
    public void seek(long absOffs) {
        requireZeroOrPositive(absOffs, "seek.absOffs");
        requireLessOrEqual(absOffs, buf.length - 1, "seek.absOffs");

        this.absOffs = (int) absOffs;
    }

    // ---------- RandomAccessDataInput ----------

    @Override
    public long skip(long bytes) {
        int skipNow = (int) Math.min(bytes, available());
        absOffs += skipNow;
        return skipNow;
    }

    @Override
    public int read(byte[] buf, int offs, int len) {
        int readNow = (int) Math.min(len, available());

        if (readNow == 0)
            return IOUtils.EOF;

        System.arraycopy(this.buf, (int) absOffs, buf, offs, readNow);
        absOffs += readNow;
        return readNow;
    }

    // ---------- Object ----------

    @Override
    public String toString() {
        return PathUtils.getOffsStr(getAbsOffs());
    }

}
