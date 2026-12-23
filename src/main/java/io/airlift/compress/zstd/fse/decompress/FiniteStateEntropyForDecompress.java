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
package io.airlift.compress.zstd.fse.decompress;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.Out;
import io.airlift.compress.zstd.huffman.HuffmanConst;
import io.airlift.compress.zstd.io.BackwardIn;
import io.airlift.compress.zstd.io.BitBackwardInputDecorator;
import lombok.AllArgsConstructor;

import static io.airlift.compress.zstd.model.Constants.SIZE_OF_QWORD;
import static io.airlift.compress.zstd.model.Util.highestBit;
import static io.airlift.compress.zstd.model.Util.verify;

public class FiniteStateEntropyForDecompress {

    private final FiniteStateEntropyForDecompress.Table table =
            new FiniteStateEntropyForDecompress.Table(HuffmanConst.MAX_FSE_TABLE_LOG);

    public FiniteStateEntropyForDecompress readFseTable(In in, int totalBytes) {
        new FseTableForDecompressReader(table, HuffmanConst.MAX_TABLE_LOG)
                .readFseTable(in, totalBytes, HuffmanConst.MAX_SYMBOL);
        return this;
    }

    public void decompress(BackwardIn bd, Out weights) {
        verify(bd.getTotalBytes() >= 1, "Bitstream is empty");

        LocalStream ls = new LocalStream(
                readHead(bd, Math.min(bd.getTotalBytes(), SIZE_OF_QWORD)),
                getBitsConsumed(bd)
        );

        // a stream shorter than SIZE_OF_LONG is read as is; getBitsConsumed() counts the missing bytes as consumed
        int bitsConsumed = ls.bitsConsumed;

        // initialize first FSE stream
        int state1 = (int) peekBits(bitsConsumed, ls.bits, table.log2Size);
        bitsConsumed = getBitsConsumed(bd) + table.log2Size;

        BitBackwardInputDecorator bbid1 = new BitBackwardInputDecorator(bd, ls.bits, bitsConsumed);
        ls.bits = bbid1.getBits();
        bitsConsumed = bbid1.getBitsConsumed();

        // initialize second FSE stream
        int state2 = (int) peekBits(bitsConsumed, ls.bits, table.log2Size);
        bitsConsumed += table.log2Size;

        BitBackwardInputDecorator bbid2 = new BitBackwardInputDecorator(bd, ls.bits, bitsConsumed);
        ls.bits = bbid2.getBits();
        bitsConsumed = bbid2.getBitsConsumed();

        // decode 4 symbols per loop
        while (true) {
            int numberOfBits;

            weights.writeByte(table.symbol[state1]);
            numberOfBits = table.numberOfBits[state1];
            state1 = (int) (table.newState[state1] + peekBits(bitsConsumed, ls.bits, numberOfBits));
            bitsConsumed += numberOfBits;

            weights.writeByte(table.symbol[state2]);
            numberOfBits = table.numberOfBits[state2];
            state2 = (int) (table.newState[state2] + peekBits(bitsConsumed, ls.bits, numberOfBits));
            bitsConsumed += numberOfBits;

            weights.writeByte(table.symbol[state1]);
            numberOfBits = table.numberOfBits[state1];
            state1 = (int) (table.newState[state1] + peekBits(bitsConsumed, ls.bits, numberOfBits));
            bitsConsumed += numberOfBits;

            weights.writeByte(table.symbol[state2]);
            numberOfBits = table.numberOfBits[state2];
            state2 = (int) (table.newState[state2] + peekBits(bitsConsumed, ls.bits, numberOfBits));
            bitsConsumed += numberOfBits;

            BitBackwardInputDecorator bbid3 = new BitBackwardInputDecorator(bd, ls.bits, bitsConsumed);
            boolean done = bbid3.isDone();
            bitsConsumed = bbid3.getBitsConsumed();
            ls.bits = bbid3.getBits();

            if (done)
                break;
        }

        while (true) {
            weights.writeByte(table.symbol[state1]);
            int numberOfBits = table.numberOfBits[state1];
            state1 = (int) (table.newState[state1] + peekBits(bitsConsumed, ls.bits, numberOfBits));
            bitsConsumed += numberOfBits;

            BitBackwardInputDecorator bbid4 = new BitBackwardInputDecorator(bd, ls.bits, bitsConsumed);
            bitsConsumed = bbid4.getBitsConsumed();
            ls.bits = bbid4.getBits();

            if (bbid4.isOverflow()) {
                weights.writeByte(table.symbol[state2]);
                break;
            }

            weights.writeByte(table.symbol[state2]);
            int numberOfBits1 = table.numberOfBits[state2];
            state2 = (int) (table.newState[state2] + peekBits(bitsConsumed, ls.bits, numberOfBits1));
            bitsConsumed += numberOfBits1;

            BitBackwardInputDecorator bbid5 = new BitBackwardInputDecorator(bd, ls.bits, bitsConsumed);
            bitsConsumed = bbid5.getBitsConsumed();
            ls.bits = bbid5.getBits();

            if (bbid5.isOverflow()) {
                weights.writeByte(table.symbol[state1]);
                break;
            }
        }
    }

    /**
     * Returns how many high bits of a 64-bit container hold no payload. A later read skips that many bits and
     * starts at the first useful bit. The cursor does not move.
     * <p>
     * The container is this range in little-endian order, zero-padded on the high side to eight bytes. Padding
     * bytes of a range shorter than eight bytes count as consumed. In the last byte, the end mark (its highest
     * 1-bit) and every 0-bit above it count as consumed too. A last byte of 0 has no end mark.
     *
     * @throws RuntimeException when the last byte is {@code 0}
     */
    private static int getBitsConsumed(BackwardIn bd) {
        // the whole bitstream, zero-padded up to SIZE_OF_LONG so that the tail of a short stream
        // can be read with a plain getLong() instead of a byte-by-byte special case
        int lastByte = bd.getLastByte();
        verify(lastByte != 0, "Bitstream end mark not present");

        // padding bits of a stream shorter than SIZE_OF_LONG are consumed up front
        int padding = Math.max(0, SIZE_OF_QWORD - bd.getTotalBytes());
        return SIZE_OF_QWORD - highestBit(lastByte) + padding * 8;
    }

    private static long readHead(BackwardIn bd, int size) {
        long bits = 0;

        for (int i = 0; i < size; i++)
            bits = (bits << 8) | bd.getByte();

        return bits;
    }

    public static final class Table {

        public int log2Size;
        public final int[] newState;
        public final byte[] symbol;
        public final byte[] numberOfBits;

        public Table(int log2Capacity) {
            int capacity = 1 << log2Capacity;
            newState = new int[capacity];
            symbol = new byte[capacity];
            numberOfBits = new byte[capacity];
        }

        public Table(int log2Size, int[] newState, byte[] symbol, byte[] numberOfBits) {
            int size = 1 << log2Size;

            if (newState.length != size || symbol.length != size || numberOfBits.length != size) {
                throw new IllegalArgumentException("Expected arrays to match provided size");
            }

            this.log2Size = log2Size;
            this.newState = newState;
            this.symbol = symbol;
            this.numberOfBits = numberOfBits;
        }

        public void init(int value) {
            log2Size = 0;
            symbol[0] = (byte) value;
            newState[0] = 0;
            numberOfBits[0] = 0;
        }

    }

    private static long peekBits(int bitsConsumed, long bitContainer, int numberOfBits) {
        return (bitContainer << bitsConsumed) >>> 1 >>> (Long.SIZE - numberOfBits - 1);
    }

    @AllArgsConstructor
    private static final class LocalStream {

        private long bits;
        private int bitsConsumed;
    }

}
