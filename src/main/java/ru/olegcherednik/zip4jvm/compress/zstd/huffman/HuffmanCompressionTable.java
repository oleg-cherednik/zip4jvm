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

import ru.olegcherednik.zip4jvm.compress.zstd.Out;
import ru.olegcherednik.zip4jvm.compress.zstd.fse.FiniteStateEntropyForCompress;
import ru.olegcherednik.zip4jvm.compress.zstd.fse.FseCompressionTable;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BitMaskOutputStream;
import ru.olegcherednik.zip4jvm.compress.zstd.io.HeaderDataOutDecorator;
import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.model.Histogram;
import ru.olegcherednik.zip4jvm.compress.zstd.model.Util;
import ru.olegcherednik.zip4jvm.utils.BitUtils;

import java.util.Arrays;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.checkArgument;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.minTableLog;

public final class HuffmanCompressionTable {

    private final short[] values;
    private final byte[] numberOfBits;

    private int maxSymbol;
    private int maxNumberOfBits;

    public HuffmanCompressionTable() {
        this(HuffmanConst.MAX_SYMBOL_COUNT);
    }

    public HuffmanCompressionTable(int capacity) {
        values = new short[capacity];
        numberOfBits = new byte[capacity];
    }

    @SuppressWarnings("PMD.AvoidLiteralsInIfCondition")
    public static int optimalNumberOfBits(int maxNumberOfBits, int inputSize, int maxSymbol) {
        if (inputSize <= 1)
            throw new IllegalArgumentException(); // not supported. Use RLE instead

        int result = maxNumberOfBits;

        // we may be able to reduce accuracy if input is small
        result = Math.min(result, Util.highestBit(inputSize - 1) - 1);

        // Need a minimum to safely represent all symbol values
        result = Math.max(result, minTableLog(inputSize, maxSymbol));
        result = Math.max(result, HuffmanConst.MIN_TABLE_LOG); // absolute minimum for Huffman
        result = Math.min(result, HuffmanConst.MAX_TABLE_LOG); // absolute maximum for Huffman

        return result;
    }

    public void init(int[] counts,
                     int maxSymbol,
                     int maxNumberOfBits,
                     HuffmanCompressionTableWorkspace workspace) {
        workspace.reset();

        NodeTable nodeTable = workspace.nodeTable;
        nodeTable.reset();

        int lastNonZero = buildTree(counts, maxSymbol, nodeTable);

        // enforce max table log
        maxNumberOfBits = setMaxHeight(nodeTable, lastNonZero, maxNumberOfBits, workspace);
        checkArgument(maxNumberOfBits <= HuffmanConst.MAX_TABLE_LOG,
                      "Max number of bits larger than max table size");

        // populate table
        int symbolCount = maxSymbol + 1;
        for (int node = 0; node < symbolCount; node++) {
            int symbol = nodeTable.getSymbol(node);
            numberOfBits[symbol] = nodeTable.getNumberOfBits(node);
        }

        short[] entriesPerRank = workspace.entriesPerRank;
        short[] valuesPerRank = workspace.valuesPerRank;

        for (int n = 0; n <= lastNonZero; n++) {
            entriesPerRank[nodeTable.getNumberOfBits(n)]++;
        }

        // determine starting value per rank
        short startingValue = 0;
        for (int rank = maxNumberOfBits; rank > 0; rank--) {
            valuesPerRank[rank] = startingValue; // get starting value within each rank
            startingValue += entriesPerRank[rank];
            startingValue >>>= 1;
        }

        for (int n = 0; n <= maxSymbol; n++) {
            // assign value within rank, symbol order
            values[n] = valuesPerRank[numberOfBits[n]];
            valuesPerRank[numberOfBits[n]]++;
        }

        this.maxSymbol = maxSymbol;
        this.maxNumberOfBits = maxNumberOfBits;
    }

    @SuppressWarnings({ "checkstyle:VariableDeclarationUsageDistance", "PMD.CognitiveComplexity" })
    private static int buildTree(int[] counts, int maxSymbol, NodeTable nodeTable) {
        // populate the leaves of the node table from the histogram of counts
        // in descending order by count, ascending by symbol value.
        short current = 0;

        for (int symbol = 0; symbol <= maxSymbol; symbol++) {
            int count = counts[symbol];

            // simple insertion sort
            int position = current;
            while (position > 1 && count > nodeTable.getCount(position - 1)) {
                nodeTable.copyNode(position - 1, position);
                position--;
            }

            nodeTable.setCount(position, count);
            nodeTable.setSymbol(position, symbol);

            current++;
        }

        int lastNonZero = maxSymbol;
        while (nodeTable.getCount(lastNonZero) == 0) {
            lastNonZero--;
        }

        // populate the non-leaf nodes
        short nonLeafStart = HuffmanConst.MAX_SYMBOL_COUNT;
        current = nonLeafStart;

        int currentLeaf = lastNonZero;

        // combine the two smallest leaves to create the first intermediate node
        nodeTable.setCount(current, nodeTable.getCount(currentLeaf) + nodeTable.getCount(currentLeaf - 1));
        nodeTable.setParent(currentLeaf, current);
        nodeTable.setParent(currentLeaf - 1, current);

        int currentNonLeaf = current;
        current++;
        currentLeaf -= 2;

        int root = HuffmanConst.MAX_SYMBOL_COUNT + lastNonZero - 1;

        // fill in sentinels
        for (int n = current; n <= root; n++) {
            nodeTable.setCount(n, 1 << 30);
        }

        // create parents
        while (current <= root) {
            int child1;
            if (currentLeaf >= 0 && nodeTable.getCount(currentLeaf) < nodeTable.getCount(currentNonLeaf)) {
                child1 = currentLeaf;
                currentLeaf--;
            } else {
                child1 = currentNonLeaf;
                currentNonLeaf++;
            }

            int child2;
            if (currentLeaf >= 0 && nodeTable.getCount(currentLeaf) < nodeTable.getCount(currentNonLeaf)) {
                child2 = currentLeaf;
                currentLeaf--;
            } else {
                child2 = currentNonLeaf;
                currentNonLeaf++;
            }

            nodeTable.setCount(current, nodeTable.getCount(child1) + nodeTable.getCount(child2));
            nodeTable.setParent(child1, current);
            nodeTable.setParent(child2, current);
            current++;
        }

        // distribute weights
        nodeTable.setNumberOfBits(root, (byte) 0);
        for (int n = root - 1; n >= nonLeafStart; n--) {
            short parent = nodeTable.getParent(n);
            nodeTable.setNumberOfBits(n, (byte) (nodeTable.getNumberOfBits(parent) + 1));
        }

        for (int n = 0; n <= lastNonZero; n++) {
            short parent = nodeTable.getParent(n);
            nodeTable.setNumberOfBits(n, (byte) (nodeTable.getNumberOfBits(parent) + 1));
        }

        return lastNonZero;
    }

    public void encodeSymbol(HuffmanBitOutputStream bos, int symbol) {
        bos.addBits(values[symbol], numberOfBits[symbol]);
    }

    private static final int HEADER_SIZE_BYTES = 1;

    public void write(RandomAccess rao) {
        HeaderDataOutDecorator hdod = new HeaderDataOutDecorator(rao);
        hdod.setHeaderSize(HEADER_SIZE_BYTES);

        HuffmanTableWriterWorkspace workspace = new HuffmanTableWriterWorkspace();

        // convert to weights per RFC 8478 section 4.2.1
        for (int symbol = 0; symbol < maxSymbol; symbol++) {
            int bits = numberOfBits[symbol];
            workspace.weights[symbol] = bits == 0 ? 0 : (byte) (maxNumberOfBits + 1 - bits);
        }

        // attempt weights compression by FSE
        compressWeights(hdod.getOutForData(), maxSymbol, workspace);
        int size = hdod.saveAndGetDataSize();

        if (maxSymbol > 127 && size > 127) {
            /*
             * This should never happen. Since weights are in the range [0, 12],
             * they can be compressed optimally to ~3.7 bits per symbol for a
             * uniform distribution.
             *
             * Since maxSymbol has to be <= MAX_SYMBOL (255), this is 119 bytes
             * + FSE headers.
             */
            throw new AssertionError();
        }

        if (size != 0 && size != 1 && size < maxSymbol / 2) {
            /*
             * Go with FSE only if:
             *  - the weights are compressible
             *  - the compressed size is better than what we'd get with the raw
             *    encoding below
             *  - the compressed size is <= 127 bytes, which is the most that
             *    the encoding can hold for FSE-compressed weights (see RFC 8478
             *    section 4.2.1.1). This is implied by the maxSymbol / 2 check,
             *    since maxSymbol must be <= 255
             */
            hdod.getOutForHeader().writeByte((byte) size);
            hdod.close();
        } else {
            // Use raw encoding (4 bits per entry)

            // #entries = #symbols - 1 since last symbol is implicit. Thus, #entries = (maxSymbol + 1) - 1 = maxSymbol
            int entryCount = maxSymbol;

            // encode number of symbols
            // header = #entries + 127 per RFC
            hdod.reset();
            rao.writeByte((byte) (127 + entryCount));

            // last weight is implicit, so set to 0 so that it doesn't get encoded below
            workspace.weights[maxSymbol] = 0;
            for (int i = 0; i < entryCount; i += 2)
                rao.writeByte((byte) ((workspace.weights[i] << 4) + workspace.weights[i + 1]));
        }
    }

    /**
     * Can this table encode all symbols with non-zero count?
     */
    public boolean isValid(int[] counts, int maxSymbol) {
        if (maxSymbol > this.maxSymbol) {
            // some non-zero count symbols cannot be encoded by the current table
            return false;
        }

        for (int symbol = 0; symbol <= maxSymbol; ++symbol) {
            if (counts[symbol] != 0 && numberOfBits[symbol] == 0) {
                return false;
            }
        }
        return true;
    }

    public int estimateCompressedSize(int[] counts, int maxSymbol) {
        int numOfBits = 0;
        int max = Math.min(maxSymbol, this.maxSymbol);

        for (int symbol = 0; symbol <= max; symbol++)
            numOfBits += numberOfBits[symbol] * counts[symbol];

        return BitUtils.toBytes(numOfBits);
    }

    // http://fastcompression.blogspot.com/2015/07/huffman-revisited-part-3-depth-limited.html
    @SuppressWarnings("PMD.CognitiveComplexity")
    private static int setMaxHeight(NodeTable nodeTable,
                                    int lastNonZero,
                                    int maxNumberOfBits,
                                    HuffmanCompressionTableWorkspace workspace) {
        int largestBits = nodeTable.getNumberOfBits(lastNonZero);

        if (largestBits <= maxNumberOfBits) {
            return largestBits;   // early exit: no elements > maxNumberOfBits
        }

        // there are several too large elements (at least >= 2)
        int totalCost = 0;
        int baseCost = 1 << (largestBits - maxNumberOfBits);
        int n = lastNonZero;

        while (nodeTable.getNumberOfBits(n) > maxNumberOfBits) {
            totalCost += baseCost - (1 << (largestBits - nodeTable.getNumberOfBits(n)));
            nodeTable.setNumberOfBits(n, (byte) maxNumberOfBits);
            n--;
        }  // n stops at nodeTable.numberOfBits[n + offset] <= maxNumberOfBits

        while (nodeTable.getNumberOfBits(n) == maxNumberOfBits) {
            n--;   // n ends at index of smallest symbol using < maxNumberOfBits
        }

        // renormalize totalCost
        totalCost >>>= largestBits - maxNumberOfBits;  // note: totalCost is necessarily a multiple of baseCost

        // repay normalized cost
        int noSymbol = 0xF0F0F0F0;
        int[] rankLast = workspace.rankLast;
        Arrays.fill(rankLast, noSymbol);

        // Get pos of last (smallest) symbol per rank
        int currentNbBits = maxNumberOfBits;
        for (int pos = n; pos >= 0; pos--) {
            if (nodeTable.getNumberOfBits(pos) >= currentNbBits) {
                continue;
            }
            currentNbBits = nodeTable.getNumberOfBits(pos);   // < maxNumberOfBits
            rankLast[maxNumberOfBits - currentNbBits] = pos;
        }

        while (totalCost > 0) {
            int numberOfBitsToDecrease = Util.highestBit(totalCost) + 1;
            for (; numberOfBitsToDecrease > 1; numberOfBitsToDecrease--) {
                int highPosition = rankLast[numberOfBitsToDecrease];
                int lowPosition = rankLast[numberOfBitsToDecrease - 1];
                if (highPosition == noSymbol) {
                    continue;
                }
                if (lowPosition == noSymbol) {
                    break;
                }
                int highTotal = nodeTable.getCount(highPosition);
                int lowTotal = 2 * nodeTable.getCount(lowPosition);
                if (highTotal <= lowTotal) {
                    break;
                }
            }

            /*
             * only triggered when no more rank 1 symbol left => find closest
             * one (note : there is necessarily at least one !)
             *
             * HUF_MAX_TABLELOG test just to please gcc 5+; but it should not
             * be necessary
             */
            while ((numberOfBitsToDecrease <= HuffmanConst.MAX_TABLE_LOG)
                    && (rankLast[numberOfBitsToDecrease] == noSymbol)) {
                numberOfBitsToDecrease++;
            }
            totalCost -= 1 << (numberOfBitsToDecrease - 1);
            if (rankLast[numberOfBitsToDecrease - 1] == noSymbol) {
                // this rank is no longer empty
                rankLast[numberOfBitsToDecrease - 1] = rankLast[numberOfBitsToDecrease];
            }
            nodeTable.incNumberOfBits(rankLast[numberOfBitsToDecrease]);
            /* special case, reached largest symbol */
            if (rankLast[numberOfBitsToDecrease] == 0) {
                rankLast[numberOfBitsToDecrease] = noSymbol;
            } else {
                rankLast[numberOfBitsToDecrease]--;
                if (nodeTable.getNumberOfBits(rankLast[numberOfBitsToDecrease])
                        != maxNumberOfBits - numberOfBitsToDecrease) {
                    rankLast[numberOfBitsToDecrease] = noSymbol;   // this rank is now empty
                }
            }
        }

        while (totalCost < 0) {  // Sometimes, cost correction overshoot
            if (rankLast[1] == noSymbol) {
                /*
                 * special case : no rank 1 symbol (using maxNumberOfBits-1);
                 * let's create one from largest rank 0 (using maxNumberOfBits)
                 */
                while (nodeTable.getNumberOfBits(n) == maxNumberOfBits) {
                    n--;
                }
                nodeTable.decNumberOfBits(n + 1);
                rankLast[1] = n + 1;
                totalCost++;
                continue;
            }
            nodeTable.decNumberOfBits(rankLast[1] + 1);
            rankLast[1]++;
            totalCost++;
        }

        return maxNumberOfBits;
    }

    /**
     * All elements within weightTable must be <= Huffman.MAX_TABLE_LOG
     */
    @SuppressWarnings("PMD.AvoidLiteralsInIfCondition")
    private static void compressWeights(Out out, int weightsLength, HuffmanTableWriterWorkspace workspace) {
        if (weightsLength <= 2)
            return; // too short for FSE: it needs more than 2 symbols (two interleaved states)

        // Scan input and build symbol stats
        Histogram histogram = new Histogram(HuffmanConst.MAX_TABLE_LOG + 1);
        histogram.count(workspace.weights, weightsLength);
        int maxSymbol = histogram.findMaxSymbol(HuffmanConst.MAX_TABLE_LOG);
        int maxCount = histogram.findLargestCount(maxSymbol);

        if (maxCount == weightsLength)
            // only a single symbol in source
            // TODO initially just retrieve size 1
            out.writeByte((byte) 0);
        if (maxCount == 1)
            // each symbol present maximum once => not compressible
            return;

        FiniteStateEntropyForCompress fse = new FiniteStateEntropyForCompress();

        short[] normalizedCounts = workspace.normalizedCounts;
        int tableLog = fse.optimalTableLog(HuffmanConst.MAX_FSE_TABLE_LOG, weightsLength, maxSymbol);
        fse.normalizeCounts(normalizedCounts, tableLog, histogram.getCounts(), weightsLength, maxSymbol);

        // Write table description header
        fse.writeNormalizedCounts(out, normalizedCounts, maxSymbol, tableLog);

        // Compress
        FseCompressionTable compressionTable = workspace.fseTable;
        compressionTable.initialize(normalizedCounts, maxSymbol, tableLog);

        try (BitMaskOutputStream bos = new BitMaskOutputStream(out)) {
            fse.compress(bos, workspace.weights, weightsLength, compressionTable);
        }
    }
}
