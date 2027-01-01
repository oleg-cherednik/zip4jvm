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
package ru.olegcherednik.zip4jvm.compress.zstd.huffman;

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import ru.olegcherednik.zip4jvm.compress.zstd.Out;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BackwardIn;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BoundInDecorator;
import ru.olegcherednik.zip4jvm.compress.zstd.io.HeaderDataOutDecorator;
import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;

import lombok.RequiredArgsConstructor;

import java.io.IOException;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.SIZE_OF_BYTE;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.SIZE_OF_WORD;

@RequiredArgsConstructor
@SuppressWarnings("checkstyle:VariableDeclarationUsageDistance")
public class HuffmanCompressor {

    private final In in;
    private final HuffmanCompressionTable table;

    @SuppressWarnings("PMD.CloseResource")
    public void compressFourStreams(RandomAccess rao, final int totalBytes) throws IOException {
        if (totalBytes <= 3 * SIZE_OF_WORD + 3 * SIZE_OF_BYTE) // jump table + one byte per stream
            return;  // no saving possible: input too small

        HeaderDataOutDecorator hdod = new HeaderDataOutDecorator(rao);
        hdod.setHeaderSize(3 * SIZE_OF_WORD);

        int segmentSize = (totalBytes + 3) / 4;

        Out dataOut = hdod.getOutForData();
        int size1 = compressSingleStreamAndGetSize(dataOut, segmentSize);
        int size2 = compressSingleStreamAndGetSize(dataOut, segmentSize);
        int size3 = compressSingleStreamAndGetSize(dataOut, segmentSize);
        compressSingleStream(dataOut, totalBytes - 3 * segmentSize);

        hdod.saveDataSize();

        Out headerOut = hdod.getOutForHeader();
        headerOut.writeWord((short) size1);
        headerOut.writeWord((short) size2);
        headerOut.writeWord((short) size3);

        hdod.close();
    }

    public void compressSingleStream(Out out, int totalBytes) throws IOException {
        try (HuffmanBitOutputStream bos = new HuffmanBitOutputStream(out)) {
            int maxBytes = Math.min(totalBytes, in.available());
            BackwardIn bd = new BackwardIn(BoundInDecorator.create(in, maxBytes));

            for (int i = 0; i < maxBytes; i++)
                table.encodeSymbol(bos, bd.getByte());
        }
    }

    private int compressSingleStreamAndGetSize(Out out, int totalBytes) throws IOException {
        int offs = out.getOffs();
        compressSingleStream(out, totalBytes);
        return out.getOffs() - offs;
    }
}
