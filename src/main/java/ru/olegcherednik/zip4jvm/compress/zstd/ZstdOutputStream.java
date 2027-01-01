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

import ru.olegcherednik.zip4jvm.compress.zstd.compress.CompressionContext;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.CompressionParameters;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.XXHash64;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameCompressorNew;
import ru.olegcherednik.zip4jvm.compress.zstd.io.ByteArrayRandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.io.SlideWindowByteArrayRandomAccessNew;
import ru.olegcherednik.zip4jvm.compress.zstd.io.XXHash64In;

import org.apache.commons.io.IOUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * @author Oleg Cherednik
 * @since 01.01.2027
 */
@SuppressWarnings("PMD.CloseResource")
public class ZstdOutputStream extends OutputStream {

    private final OutputStream out;
    private final SlideWindowByteArrayRandomAccessNew rai;
    private final ZstdFrameCompressorNew compressor;

    private final RandomAccess rao;
    private final CompressionContext context;
    private final XXHash64 xxHash64 = new XXHash64();
    private final ByteArrayOutputStream baos = new ByteArrayOutputStream();

    public ZstdOutputStream(OutputStream out, long uncompressedSize) {
        this.out = out;
        CompressionParameters parameters =
                CompressionParameters.compute(CompressionParameters.DEFAULT_COMPRESSION_LEVEL, uncompressedSize);
        rai = new SlideWindowByteArrayRandomAccessNew(parameters.getWindowSize(), parameters.getBlockSize());
        rao = new ByteArrayRandomAccess(new ZstdCompressor().maxCompressedLength((int) uncompressedSize));
        context = new CompressionContext(parameters, uncompressedSize);
        compressor = new ZstdFrameCompressorNew(rao, parameters, rai, context, uncompressedSize);
    }

    private void foo() {

    }

    // ---------- OutputStream ----------

    @Override
    public void write(int b) throws IOException {
        if (baos.size() >= rai.getBlockSize()) {
            foo();
        }

        xxHash64.update(b);
        baos.write(b);

        if (baos.size() >= rai.getBlockSize()) {
            byte[] input = baos.toByteArray();
            In in = new InputStreamToInAdapter(new ByteArrayInputStream(input));
            compressor.writeNextDataBlock(in);
            baos.reset();
        }
    }

    // ---------- AutoCloseable ----------

    @Override
    public void close() throws IOException {
        byte[] input = baos.toByteArray();

        In in = new InputStreamToInAdapter(new ByteArrayInputStream(input));

        while (in.available() > 0) {
            if (in.available() >= rai.getBlockSize()) {
                int nowRead = compressor.writeNextDataBlock(in);

                if (nowRead == IOUtils.EOF)
                    break;
            } else {
                compressor.writeTail(in);
                break;
            }
        }

        compressor.close(xxHash64.getValue());

        int len = rao.getOffs();
        rao.setOffs(0);

        byte[] buf = new byte[1];

        while (rao.getOffs() < len) {
            int readNow = rao.read(buf, 0, buf.length);

            if (readNow == IOUtils.EOF)
                break;

            out.write(buf, 0, readNow);
        }
    }

}
