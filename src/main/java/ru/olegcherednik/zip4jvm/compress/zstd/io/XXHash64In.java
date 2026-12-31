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

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.XXHash64;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.NotImplementedException;

import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 06.12.2026
 */
@RequiredArgsConstructor
@SuppressWarnings({ "NewClassNamingConvention", "checkstyle:AbbreviationAsWordInName" })
public class XXHash64In implements In {

    private final In in;
    private final XXHash64 xxHash64 = new XXHash64();

    public long getChecksum() {
        return xxHash64.getValue();
    }

    // ---------- In ----------

    @Override
    public int readByte() {
        int b = in.readByte();

        if (b >= 0)
            xxHash64.update(b);

        return b;
    }

    @Override
    public int readWord() {
        int w = in.readWord();

        if (w >= 0)
            xxHash64.update(w);

        return w;
    }

    @Override
    public long readDword() {
        long dw = in.readDword();

        if (dw >= 0) {
            xxHash64.update((byte) (dw & 0xFF));
            xxHash64.update((byte) (dw & 0xFF00) >> 8);
            xxHash64.update((byte) (dw & 0xFF0000 >> 8 * 2));
            xxHash64.update((byte) (dw & 0xFF000000L) >> 8 * 3);
        }

        return dw;
    }

    @Override
    public long readQword() {
        throw new NotImplementedException();
    }

    @Override
    public long getPos() {
        return in.getPos();
    }

    @Override
    public int available() {
        return in.available();
    }

    @Override
    public int read(byte[] buf) throws IOException {
        int nowRead = in.read(buf);

        if (nowRead >= 0)
            xxHash64.update(buf, 0, nowRead);

        return nowRead;
    }

    @Override
    public int read(byte[] buf, int offs, int len) throws IOException {
        int nowRead = in.read(buf, offs, len);

        if (nowRead >= 0)
            xxHash64.update(buf, offs, nowRead);

        return nowRead;
    }

    @Override
    public void close() throws IOException {
        in.close();
    }
}
