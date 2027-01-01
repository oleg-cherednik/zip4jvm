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
import ru.olegcherednik.zip4jvm.compress.zstd.fse.FiniteStateEntropyForDecompress;
import ru.olegcherednik.zip4jvm.compress.zstd.fse.FseTableForDecompressReader;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BackwardIn;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BitBackwardWindow;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BoundInDecorator;
import ru.olegcherednik.zip4jvm.compress.zstd.io.ByteArrayRandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.model.Util;

import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.util.Arrays;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.isPowerOf2;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.verify;

@RequiredArgsConstructor
public class HuffmanDecompressor {

    private static final int TABLE_NOT_LOADED = -1;
    private static final String INPUT_CORRUPTED = "Input is corrupted";

    // table
    private int tableLog = TABLE_NOT_LOADED;
    private final byte[] symbols = new byte[1 << HuffmanConst.MAX_TABLE_LOG];
    private final byte[] numbersOfBits = new byte[1 << HuffmanConst.MAX_TABLE_LOG];
    private final ByteArrayRandomAccess weights = new ByteArrayRandomAccess(HuffmanConst.MAX_SYMBOL + 1);
    private final int[] ranks = new int[HuffmanConst.MAX_TABLE_LOG + 1];

    public boolean isLoaded() {
        return tableLog != TABLE_NOT_LOADED;
    }

    public void reset() {
        tableLog = TABLE_NOT_LOADED;
        weights.reset();
        Arrays.fill(ranks, 0);
    }

    // see 4.2.1.1
    @SuppressWarnings("PMD.AvoidLiteralsInIfCondition")
    public int readTable(In in) throws IOException {
        int headerByte = in.readByte();

        if (headerByte >= 128) {
            readWeightsAsDirect(in, headerByte, weights);
            headerByte = weights.getOffs() / 2;
        } else
            readWeightsAsFse(in, headerByte, weights);

        int totalBytes = weights.getOffs();
        int totalWeight = 0;

        weights.setOffs(0);

        for (int i = 0; i < totalBytes; i++) {
            int w = weights.readByte();
            ranks[w]++;
            totalWeight += (1 << w) >> 1;
        }

        verify(totalWeight != 0, INPUT_CORRUPTED);

        tableLog = Util.highestBit(totalWeight) + 1;
        verify(tableLog <= HuffmanConst.MAX_TABLE_LOG, INPUT_CORRUPTED);

        int rest = (1 << tableLog) - totalWeight;
        verify(isPowerOf2(rest), INPUT_CORRUPTED);

        int lastWeight = Util.highestBit(rest) + 1;
        weights.writeByte((byte) lastWeight);
        ranks[lastWeight]++;

        int numberOfSymbols = totalBytes + 1;
        int nextRankStart = 0;

        // populate table
        for (int i = 1; i < tableLog + 1; i++) {
            int cur = nextRankStart;
            nextRankStart += ranks[i] << (i - 1);
            ranks[i] = cur;
        }

        weights.setOffs(0);

        for (int i = 0; i < numberOfSymbols; i++) {
            int weight = weights.readByte();
            int length = (1 << weight) >> 1;

            byte symbol = (byte) i;
            byte numberOfBits = (byte) (tableLog + 1 - weight);

            for (int j = ranks[weight]; j < ranks[weight] + length; j++) {
                symbols[j] = symbol;
                numbersOfBits[j] = numberOfBits;
            }

            ranks[weight] += length;
        }

        verify(ranks[1] >= 2 && (ranks[1] & 1) == 0, INPUT_CORRUPTED);
        return headerByte + 1;
    }

    private static void readWeightsAsDirect(In in, int headerByte, Out weights) {
        int numberOfSymbols = headerByte - 127;

        for (int i = 0; i < numberOfSymbols; i += 2) {
            int b = in.readByte();
            weights.writeByte((byte) (b >> 4));

            if (i + 1 < numberOfSymbols)
                weights.writeByte((byte) (b & 0xF));
        }
    }

    private static void readWeightsAsFse(In in, int totalBytes, Out out) throws IOException {
        long lo = in.getPos();

        Table table = new FseTableForDecompressReader(HuffmanConst.MAX_FSE_TABLE_LOG, HuffmanConst.MAX_TABLE_LOG)
                .readFseTable(in, totalBytes, HuffmanConst.MAX_SYMBOL);

        totalBytes -= (int) (in.getPos() - lo);
        new FiniteStateEntropyForDecompress(BoundInDecorator.create(in, totalBytes), table).decompress(out);
    }

    public void decodeSingleStream(In in, Out out) throws IOException {
        BitBackwardWindowDecorator bwd = new BitBackwardWindowDecorator(in, tableLog);

        while (out.available() > 0) {
            bwd.decodeByte(out);
        }

        verify(in.available() == 0, "Bit stream is not fully consumed");
    }

    public void decode4Streams(In in, RandomAccess rao) throws IOException {
        verify(in.available() >= 10, INPUT_CORRUPTED); // jump table + 1 byte per stream

        int size1 = in.readWord();
        int size2 = in.readWord();
        int size3 = in.readWord();
        int size4 = in.available() - size1 - size2 - size3;

        int segmentSize = (rao.available() + 3) / 4;

        StreamData s1 = createStreamData(in, size1, rao, 0, segmentSize);
        StreamData s2 = createStreamData(in, size2, rao, segmentSize, 2 * segmentSize);
        StreamData s3 = createStreamData(in, size3, rao, 2 * segmentSize, 3 * segmentSize);
        StreamData s4 = createStreamData(in, size4, rao, 3 * segmentSize, rao.available());

        while (true) {
            boolean m1 = s1.decodeByte();
            boolean m2 = s2.decodeByte();
            boolean m3 = s3.decodeByte();
            boolean m4 = s4.decodeByte();

            if (!m1 && !m2 && !m3 && !m4)
                break;
        }
    }

    private StreamData createStreamData(In in, int totalBytes, RandomAccess rao, int offs, int len) throws IOException {
        return new StreamData(
                new BitBackwardWindowDecorator(in, totalBytes, tableLog),
                rao.slice(offs, len));
    }

    private final class BitBackwardWindowDecorator {

        private final BitBackwardWindow bbw;
        private final int windowSize;

        private BitBackwardWindowDecorator(In in, int windowSize) throws IOException {
            this(in, in.available(), windowSize);
        }

        private BitBackwardWindowDecorator(In in, int totalBytes, int windowSize) throws IOException {
            bbw = new BitBackwardWindow(new BackwardIn(boundWhenNeeded(in, totalBytes)));
            this.windowSize = windowSize;
            verify(bbw.readBitsAsInt(1) == 1, "Huffman stream highest bit should be 1");
        }

        private In boundWhenNeeded(In in, int totalBytes) {
            return in.available() > totalBytes ? BoundInDecorator.create(in, totalBytes) : in;
        }

        private void decodeByte(Out out) {
            if (bbw.availableBits() > 0) {
                int value = matchWindow(bbw.peekBitsAsInt(windowSize), windowSize);
                out.writeByte(symbols[value]);
                bbw.readBitsAsInt(numbersOfBits[value]);
            }
        }

        private int matchWindow(int val, int requiredLength) {
            int actualLength = bbw.loadedAvailableBits();

            while (actualLength++ < requiredLength)
                val <<= 1;

            return val;
        }

    }

    @RequiredArgsConstructor
    private static final class StreamData {

        private final BitBackwardWindowDecorator in;
        private final RandomAccess out;

        private boolean decodeByte() {
            in.decodeByte(out);
            return out.available() > 0;
        }

    }

}
