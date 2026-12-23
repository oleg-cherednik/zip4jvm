/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.airlift.compress.zstd.huffman;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.Out;
import io.airlift.compress.zstd.fse.decompress.FiniteStateEntropyForDecompress;
import io.airlift.compress.zstd.io.BackwardIn;
import io.airlift.compress.zstd.io.BoundInDecorator;
import io.airlift.compress.zstd.io.ByteArrayRandomAccess;
import io.airlift.compress.zstd.io.ByteSupplier;
import io.airlift.compress.zstd.io.HuffmanBackwardWindow;
import io.airlift.compress.zstd.io.RandomAccess;
import io.airlift.compress.zstd.model.Util;
import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.util.Arrays;

import static io.airlift.compress.zstd.model.Util.isPowerOf2;
import static io.airlift.compress.zstd.model.Util.verify;

@RequiredArgsConstructor
public class HuffmanDecompressor {

    private static final int TABLE_NOT_LOADED = -1;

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

        verify(totalWeight != 0, "Input is corrupted");

        tableLog = Util.highestBit(totalWeight) + 1;
        verify(tableLog <= HuffmanConst.MAX_TABLE_LOG, "Input is corrupted");

        int rest = (1 << tableLog) - totalWeight;
        verify(isPowerOf2(rest), "Input is corrupted");

        int lastWeight = Util.highestBit(rest) + 1;
        weights.writeByte((byte) lastWeight);
        ranks[lastWeight]++;

        int numberOfSymbols = totalBytes + 1;

        // populate table
        for (int i = 1, nextRankStart = 0; i < tableLog + 1; i++) {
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

        verify(ranks[1] >= 2 && (ranks[1] & 1) == 0, "Input is corrupted");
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
        FiniteStateEntropyForDecompress fse = new FiniteStateEntropyForDecompress().readFseTable(in, totalBytes);
        totalBytes -= (int) (in.getPos() - lo);
        fse.decompress(new BackwardIn(BoundInDecorator.create(in, totalBytes)), out);
    }

    public void decodeSingleStream(In in, Out out) throws IOException {
        BackwardIn bd = new BackwardIn(in);
        ByteSupplier symbols = i -> this.symbols[i];
        ByteSupplier numbersOfBits = i -> this.numbersOfBits[i];
        HuffmanBackwardWindow hbw = new HuffmanBackwardWindow(bd, tableLog, symbols, numbersOfBits);
        verify(hbw.getBitsAsInt(1) == 1, "Huffman stream highest bit should be 1");

        while (out.available() >= 4) {
            if (loadUntilByteBoundary(hbw))
                break;

            hbw.decodeSymbol(out);
            hbw.decodeSymbol(out);
            hbw.decodeSymbol(out);
            hbw.decodeSymbol(out);
        }

        hbw.decodeTail(out);
    }

    public void decode4Streams(In in, RandomAccess rao) throws IOException {
        verify(in.available() >= 10, "Input is corrupted"); // jump table + 1 byte per stream

        int size1 = in.readWord();
        int size2 = in.readWord();
        int size3 = in.readWord();
        int size4 = in.available() - size1 - size2 - size3;

        int segmentSize = (rao.available() + 3) / 4;
        int offsSegment2 = segmentSize;
        int offsSegment3 = offsSegment2 + segmentSize;
        int offsSegment4 = offsSegment3 + segmentSize;

        HuffmanBackwardWindow bbs1 = createStream(in, size1);
        HuffmanBackwardWindow bbs2 = createStream(in, size2);
        HuffmanBackwardWindow bbs3 = createStream(in, size3);
        HuffmanBackwardWindow bbs4 = createStream(in, size4);

        RandomAccess out1 = rao.slice(0, offsSegment2);
        RandomAccess out2 = rao.slice(offsSegment2, offsSegment3);
        RandomAccess out3 = rao.slice(offsSegment3, offsSegment4);
        RandomAccess out4 = rao.slice(offsSegment4, rao.available());

        while (rao.available() >= 8) {
            if (loadUntilByteBoundary(bbs1))
                break;
            if (loadUntilByteBoundary(bbs2))
                break;
            if (loadUntilByteBoundary(bbs3))
                break;
            if (loadUntilByteBoundary(bbs4))
                break;

            // 4 * 4 per loop; each symbol is at most 12 bits, and the reloads above leave 57 bits free
            for (int i = 0; i < 4; i++) {
                bbs1.decodeSymbol(out1);
                bbs2.decodeSymbol(out2);
                bbs3.decodeSymbol(out3);
                bbs4.decodeSymbol(out4);
            }
        }

        verify(out1.getOffs() <= offsSegment2, "Input is corrupted");
        verify(out2.getOffs() <= offsSegment3, "Input is corrupted");
        verify(out3.getOffs() <= offsSegment4, "Input is corrupted");

        bbs1.decodeTail(out1);
        bbs2.decodeTail(out2);
        bbs3.decodeTail(out3);
        bbs4.decodeTail(out4);
    }

    /**
     * {@link BitBackwardWindow#load()} shifts in one byte. Repeat until fewer than eight bits are consumed,
     * so the following symbols fit in the register.
     *
     * @return {@code true} when a byte is still required and the stream has none left
     */
    private static boolean loadUntilByteBoundary(HuffmanBackwardWindow stream) {
        while (stream.getBitsConsumed() >= 8)
            if (stream.load())
                return true;

        return false;
    }

    private HuffmanBackwardWindow createStream(In in, int totalBytes) throws IOException {
        BackwardIn bd = new BackwardIn(BoundInDecorator.create(in, totalBytes));
        ByteSupplier symbols = i -> this.symbols[i];
        ByteSupplier numbersOfBits = i -> this.numbersOfBits[i];
        HuffmanBackwardWindow hbw = new HuffmanBackwardWindow(bd, tableLog, symbols, numbersOfBits);
        verify(hbw.getBitsAsInt(1) == 1, "Huffman stream highest bit should be 1");
        return hbw;
    }

}
