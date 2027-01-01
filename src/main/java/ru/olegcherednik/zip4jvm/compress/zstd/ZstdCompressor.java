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
import ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameCompressor;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameCompressorNew;
import ru.olegcherednik.zip4jvm.compress.zstd.io.XXHash64In;

import java.io.IOException;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAX_BLOCK_SIZE;

public class ZstdCompressor {

    public int maxCompressedLength(int uncompressedSize) {
        int result = uncompressedSize + (uncompressedSize >>> 8);

        if (uncompressedSize < MAX_BLOCK_SIZE) {
            result += (MAX_BLOCK_SIZE - uncompressedSize) >>> 11;
        }

        return result;
    }

    public void compress(In in, Out out) throws IOException {
        new ZstdFrameCompressor(out, CompressionParameters.DEFAULT_COMPRESSION_LEVEL).compress(in);
    }

    public void compress1(In in, Out out) throws IOException {
        XXHash64In xxIn = new XXHash64In(in);
        ZstdFrameCompressorNew frameCompressor =
                new ZstdFrameCompressorNew(out, CompressionParameters.DEFAULT_COMPRESSION_LEVEL, xxIn.available());

        frameCompressor.compress(xxIn);
        frameCompressor.close(xxIn);
    }

}
