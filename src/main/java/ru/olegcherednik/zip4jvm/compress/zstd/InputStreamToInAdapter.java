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

import lombok.Getter;

import java.io.DataInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.SIZE_OF_BYTE;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.SIZE_OF_DWORD;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.SIZE_OF_QWORD;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.SIZE_OF_WORD;

/**
 * @author Oleg Cherednik
 * @since 27.10.2026
 */
@SuppressWarnings("PMD.AvoidCatchingGenericException")
public class InputStreamToInAdapter extends FilterInputStream implements In {

    @Getter
    private long pos;
    private long markPos;

    public InputStreamToInAdapter(InputStream in) {
        super(new DataInputStream(in));
    }

    private DataInputStream getIn() {
        return (DataInputStream) in;
    }

    // ---------- InputStream ----------

    @Override
    public int read() throws IOException {
        int b = super.read();

        if (b != -1)
            pos++;

        return b;
    }

    @Override
    public long skip(long n) throws IOException {
        long skipped = super.skip(n);
        pos += skipped;
        return skipped;
    }

    @Override
    public synchronized void mark(int readLimit) {
        super.mark(readLimit);
        markPos = pos;
    }

    @Override
    public synchronized void reset() throws IOException {
        super.reset();
        pos = markPos;
    }

    // ---------- In ----------

    @Override
    public int readByte() {
        try {
            return getIn().readUnsignedByte();
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            pos += SIZE_OF_BYTE;
        }
    }

    @Override
    public int readWord() {
        try {
            return Short.toUnsignedInt(Short.reverseBytes(getIn().readShort()));
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            pos += SIZE_OF_WORD;
        }
    }

    @Override
    public long readDword() {
        try {
            return Integer.toUnsignedLong(Integer.reverseBytes(getIn().readInt()));
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            pos += SIZE_OF_DWORD;
        }
    }

    @Override
    public long readQword() {
        try {
            return Long.reverseBytes(getIn().readLong());
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            pos += SIZE_OF_QWORD;
        }
    }

    @Override
    public int available() {
        try {
            return getIn().available();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public int read(byte[] buf) throws IOException {
        int nowRead = getIn().read(buf);

        if (nowRead != -1)
            pos += nowRead;

        return nowRead;
    }

    @Override
    public int read(byte[] buf, int offs, int len) throws IOException {
        int nowRead = getIn().read(buf, offs, len);

        if (nowRead != -1)
            pos += nowRead;

        return nowRead;
    }

    // ---------- Object ----------

    @Override
    public String toString() {
        return String.format("offs: %d, available: %d", getPos(), available());
    }

}
