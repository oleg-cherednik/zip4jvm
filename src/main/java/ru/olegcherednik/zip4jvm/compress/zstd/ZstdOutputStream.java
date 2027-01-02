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

import ru.olegcherednik.zip4jvm.compress.zstd.compress.CompressionParameters;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.XXHash64;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameCompressorNew;
import ru.olegcherednik.zip4jvm.compress.zstd.io.SlideWindowByteArrayRandomAccessNew;

import java.io.IOException;
import java.io.OutputStream;

/**
 * @author Oleg Cherednik
 * @since 01.01.2027
 */
public class ZstdOutputStream extends OutputStream {

    private final SlideWindowByteArrayRandomAccessNew rai;
    private final ZstdFrameCompressorNew compressor;
    private final XXHash64 xxHash64 = new XXHash64();

    public ZstdOutputStream(OutputStream os, long uncompressedSize) {
        this((Out) new OutputStreamToOutAdapter(os), uncompressedSize);
    }

    public ZstdOutputStream(Out out, long uncompressedSize) {
        CompressionParameters parameters =
                CompressionParameters.compute(CompressionParameters.DEFAULT_COMPRESSION_LEVEL, uncompressedSize);
        rai = new SlideWindowByteArrayRandomAccessNew(parameters.getWindowSize(), parameters.getBlockSize());
        compressor = new ZstdFrameCompressorNew(out, parameters, rai, uncompressedSize);
    }

    // ---------- OutputStream ----------

    @Override
    public void write(int b) throws IOException {
        xxHash64.update(b);
        rai.write(b);

        if (rai.isBlockReady()) {
            compressor.writeNextBlock();
            rai.resetWrite();
        }
    }

    // ---------- AutoCloseable ----------

    @Override
    public void close() throws IOException {
        compressor.writeLastBlock();
        compressor.close(xxHash64.getValue());
        super.close();

//        int len = rao.getOffs();
//        rao.setOffs(0);
//
//        byte[] buf = new byte[1];
//
//        while (rao.getOffs() < len) {
//            int readNow = rao.read(buf, 0, buf.length);
//
//            if (readNow == IOUtils.EOF)
//                break;
//
//            out.write(buf, 0, readNow);
//        }
    }

}
