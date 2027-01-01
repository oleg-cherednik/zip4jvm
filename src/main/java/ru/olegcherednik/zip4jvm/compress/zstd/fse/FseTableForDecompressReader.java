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
package ru.olegcherednik.zip4jvm.compress.zstd.fse;

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import ru.olegcherednik.zip4jvm.compress.zstd.huffman.HuffmanConst;
import ru.olegcherednik.zip4jvm.compress.zstd.huffman.Table;

import lombok.RequiredArgsConstructor;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.highestBit;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.verify;

@RequiredArgsConstructor
public class FseTableForDecompressReader {

    private final short[] nextSymbol = new short[HuffmanConst.MAX_SYMBOL + 1];
    private final short[] normalizedCounters = new short[HuffmanConst.MAX_SYMBOL + 1];

    private final int maxTableLog;
    private final Table table;

    public FseTableForDecompressReader(int logSize, int maxTableLog) {
        this(maxTableLog, new Table(logSize));
    }

    /*
     * 4.1.1. FSE Table Description
     * bytes are read from 'in' sequentially; when the method returns, 'in' points to the first byte behind the table
     * (the bit stream of the table is padded to a whole number of bytes)
     */
    @SuppressWarnings({ "PMD.CognitiveComplexity", "PMD.AvoidArrayLoops" })
    public Table readFseTable(In in, int totalBytes, int maxSymbol) {
        BitReader bits = new BitReader(in, totalBytes);

        int symbolNumber = 0;
        boolean previousIsZero = false;

        int accuracyLog = bits.readBitsAsInt(4) + HuffmanConst.MIN_TABLE_LOG;
        verify(accuracyLog <= maxTableLog, "FSE table size exceeds maximum allowed size");

        int numberOfBits = accuracyLog + 1;
        int remaining = (1 << accuracyLog) + 1;
        int threshold = 1 << accuracyLog;

        while (remaining > 1 && symbolNumber <= maxSymbol) {
            if (previousIsZero) {
                int n0 = symbolNumber;

                // repeat flag: '3' means 3 more zero symbols follow
                while (bits.peekBitsAsInt(2) == 3) {
                    n0 += 3;
                    bits.readBitsAsInt(2);
                }

                n0 += bits.readBitsAsInt(2);
                verify(n0 <= maxSymbol, "Symbol larger than max value");

                while (symbolNumber < n0) {
                    normalizedCounters[symbolNumber] = 0;
                    symbolNumber++;
                }
            }

            final short max = (short) (2 * threshold - 1 - remaining);
            short count = (short) bits.peekBitsAsInt(numberOfBits - 1);

            if (count < max) {
                bits.readBitsAsInt(numberOfBits - 1);
            } else {
                count = (short) bits.readBitsAsInt(numberOfBits);
                if (count >= threshold) {
                    count -= max;
                }
            }

            count--;  // extra accuracy

            remaining -= Math.abs(count);
            normalizedCounters[symbolNumber] = count;
            symbolNumber++;
            previousIsZero = count == 0;

            while (remaining < threshold) {
                numberOfBits--;
                threshold >>>= 1;
            }
        }

        verify(remaining == 1 && !bits.isOverflow(), "Input is corrupted");

        maxSymbol = symbolNumber - 1;
        verify(maxSymbol <= HuffmanConst.MAX_SYMBOL, "Max symbol value too large (too many symbols for FSE)");

        // populate decoding table
        int symbolCount = maxSymbol + 1;
        int tableSize = 1 << accuracyLog;
        int highThreshold = tableSize - 1;

        table.logSize = accuracyLog;

        for (byte symbol = 0; symbol < symbolCount; symbol++) {
            if (normalizedCounters[symbol] == -1) {
                table.symbol[highThreshold] = symbol;
                highThreshold--;
                nextSymbol[symbol] = 1;
            } else {
                nextSymbol[symbol] = normalizedCounters[symbol];
            }
        }

        int position = FseCompressionTable.spreadSymbols(normalizedCounters,
                                                         maxSymbol,
                                                         tableSize,
                                                         highThreshold,
                                                         table.symbol);

        // position must reach all cells once, otherwise normalizedCounter is incorrect
        verify(position == 0, "Input is corrupted");

        for (int i = 0; i < tableSize; i++) {
            byte symbol = table.symbol[i];
            short nextState = nextSymbol[symbol];
            nextSymbol[symbol]++;
            table.numberOfBits[i] = (byte) (accuracyLog - highestBit(nextState));
            table.newState[i] = (short) ((nextState << table.numberOfBits[i]) - tableSize);
        }

        return table;
    }

}
