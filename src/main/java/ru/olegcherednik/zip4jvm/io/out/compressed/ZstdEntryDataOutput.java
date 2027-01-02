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
package ru.olegcherednik.zip4jvm.io.out.compressed;

import ru.olegcherednik.zip4jvm.compress.zstd.ZstdOutputStream;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.CompressionParameters;
import ru.olegcherednik.zip4jvm.io.out.DataOutput;
import ru.olegcherednik.zip4jvm.io.out.DataOutputOutputStream;
import ru.olegcherednik.zip4jvm.model.settings.CompressionLevelEnum;
import ru.olegcherednik.zip4jvm.utils.quitely.Quietly;

/**
 * @author Oleg Cherednik
 * @since 07.11.2021
 */
final class ZstdEntryDataOutput extends CompressedEntryDataOutput {

    private final ZstdOutputStream zstd;

    ZstdEntryDataOutput(DataOutput out, CompressionLevelEnum compressionLevel, long uncompressedSize) {
        super(out);
        zstd = new ZstdOutputStream(DataOutputOutputStream.createUnseasonable(out),
                                    getCompressionLevel(compressionLevel),
                                    uncompressedSize);
    }

    // ---------- WriteBuffer ----------

    @Override
    public void write(int b) {
        Quietly.doRuntime(() -> zstd.write(b));
    }

    // ---------- AutoCloseable ----------

    @Override
    public void close() {
        Quietly.doRuntime(zstd::close);
        super.close();
    }

    // ---------- static ----------

    private static int getCompressionLevel(CompressionLevelEnum compressionLevel) {
        if (compressionLevel == CompressionLevelEnum.SUPER_FAST)
            return 1;
        if (compressionLevel == CompressionLevelEnum.FAST)
            return 2;
        if (compressionLevel == CompressionLevelEnum.NORMAL)
            return CompressionParameters.DEFAULT_COMPRESSION_LEVEL;
        if (compressionLevel == CompressionLevelEnum.MAXIMUM)
            return CompressionParameters.MAX_COMPRESSION_LEVEL;
        return CompressionParameters.DEFAULT_COMPRESSION_LEVEL;
    }

}
