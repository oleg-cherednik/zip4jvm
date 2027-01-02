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

import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;

import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;

/**
 * @author Oleg Cherednik
 * @since 01.01.2027
 */
public class OutputStreamToOutAdapter extends FilterOutputStream implements Out {

    private final byte[] buf = new byte[8192];

    public OutputStreamToOutAdapter(OutputStream out) {
        super(new DataOutputStream(out));
    }

    private DataOutputStream getOut() {
        return (DataOutputStream) out;
    }

    @Override
    public void write(byte[] data, int offs, int len) throws IOException {
        out.write(data, offs, len);
    }

    // ---------- Out ----------

    @Override
    public int available() {
        return getLimit() - getOffs();
    }

    @Override
    public int getLimit() {
        // Streams have no fixed capacity. DataOutputStream.size() saturates at this value.
        return Integer.MAX_VALUE;
    }

    @Override
    public int getOffs() {
        return getOut().size();
    }

    @Override
    public void writeByte(int x) {
        try {
            getOut().writeByte(x);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void writeWord(int x) {
        try {
            getOut().writeShort(Short.reverseBytes((short) x));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void writeDword(long x) {
        try {
            getOut().writeInt(Integer.reverseBytes((int) x));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void copyMemory(RandomAccess rao, int size) throws IOException {
        if (size < 0)
            throw new IllegalArgumentException("Negative copy size");

        int remaining = size;

        while (remaining > 0) {
            int read = rao.read(buf, 0, Math.min(remaining, buf.length));

            if (read <= 0)
                throw new EOFException("Incomplete Zstd block");

            out.write(buf, 0, read);
            remaining -= read;
        }
    }

    // ---------- Object ----------

    @Override
    public String toString() {
        return String.format("offs: %d, available: %d", getOut().size(), available());
    }
}
