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

import ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameDecompressor;
import ru.olegcherednik.zip4jvm.compress.zstd.model.SlideWindow;

import org.apache.commons.io.IOUtils;

import java.io.IOException;
import java.io.InputStream;

/**
 * @author Oleg Cherednik
 * @since 25.10.2026
 */
public class ZstdInputStream extends InputStream {

    private final SlideWindow slideWindow = new SlideWindow();
    private final ZstdFrameDecompressor decompressor;

    private int offs;
    private int length;
    private boolean eof;

    public ZstdInputStream(InputStream is) {
        this((In) new InputStreamToInAdapter(is));
    }

    public ZstdInputStream(In in) {
        decompressor = new ZstdFrameDecompressor(in);
    }

    private void readNext() throws IOException {
        int nowRead;

        // a block can be decoded to 0 bytes (e.g. an empty frame), so skip such blocks
        do {
            nowRead = decompressor.readNextDataBlock(slideWindow);
        } while (nowRead == 0);

        if (nowRead < 0)
            eof = true;
        else {
            offs = 0;
            length = nowRead;
        }
    }

    // ---------- InputStream----------

    @Override
    public int read() throws IOException {
        if (eof)
            return IOUtils.EOF;

        if (offs == length)
            readNext();
        if (eof)
            return IOUtils.EOF;

        int off = slideWindow.getBlockStart() + offs;
        offs++;
        return slideWindow.getBuf()[off] & 0xFF;
    }

    // ---------- AutoCloseable ----------

    @Override
    public void close() throws IOException {
        decompressor.close();
        super.close();
    }

}
