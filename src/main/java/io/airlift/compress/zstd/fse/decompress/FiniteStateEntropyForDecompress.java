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
import lombok.Getter;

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
                bd,
                readHead(bd, Math.min(bd.getTotalBytes(), SIZE_OF_QWORD)),
                getBitsConsumed(bd)
        );

        // initialize first FSE stream
        int state1 = (int) peekBits(ls.bitsConsumed, ls.bits, table.log2Size);
        ls.bitsConsumed = getBitsConsumed(bd) + table.log2Size;

        BitBackwardInputDecorator bbid1 = new BitBackwardInputDecorator(bd, ls.bits, ls.bitsConsumed);
        ls.bits = bbid1.getBits();
        ls.bitsConsumed = bbid1.getBitsConsumed();

        // initialize second FSE stream
        int state2 = (int) peekBits(ls.bitsConsumed, ls.bits, table.log2Size);
        ls.bitsConsumed += table.log2Size;

        BitBackwardInputDecorator bbid2 = new BitBackwardInputDecorator(bd, ls.bits, ls.bitsConsumed);
        ls.bits = bbid2.getBits();
        ls.bitsConsumed = bbid2.getBitsConsumed();

        // decode 4 symbols per loop
        while (true) {
            int numberOfBits;

            weights.writeByte(table.symbol[state1]);
            numberOfBits = table.numberOfBits[state1];
            state1 = (int) (table.newState[state1] + peekBits(ls.bitsConsumed, ls.bits, numberOfBits));
            ls.bitsConsumed += numberOfBits;

            weights.writeByte(table.symbol[state2]);
            numberOfBits = table.numberOfBits[state2];
            state2 = (int) (table.newState[state2] + peekBits(ls.bitsConsumed, ls.bits, numberOfBits));
            ls.bitsConsumed += numberOfBits;

            weights.writeByte(table.symbol[state1]);
            numberOfBits = table.numberOfBits[state1];
            state1 = (int) (table.newState[state1] + peekBits(ls.bitsConsumed, ls.bits, numberOfBits));
            ls.bitsConsumed += numberOfBits;

            weights.writeByte(table.symbol[state2]);
            numberOfBits = table.numberOfBits[state2];
            state2 = (int) (table.newState[state2] + peekBits(ls.bitsConsumed, ls.bits, numberOfBits));
            ls.bitsConsumed += numberOfBits;

            BitBackwardInputDecorator bbid3 = new BitBackwardInputDecorator(bd, ls.bits, ls.bitsConsumed);
            boolean done = bbid3.isDone();
            ls.bitsConsumed = bbid3.getBitsConsumed();
            ls.bits = bbid3.getBits();

            if (done)
                break;
        }

        while (true) {
            weights.writeByte(table.symbol[state1]);
            int numberOfBits = table.numberOfBits[state1];
            state1 = (int) (table.newState[state1] + peekBits(ls.bitsConsumed, ls.bits, numberOfBits));
            ls.bitsConsumed += numberOfBits;

            BitBackwardInputDecorator bbid4 = new BitBackwardInputDecorator(bd, ls.bits, ls.bitsConsumed);
            ls.bitsConsumed = bbid4.getBitsConsumed();
            ls.bits = bbid4.getBits();

            if (bbid4.isOverflow()) {
                weights.writeByte(table.symbol[state2]);
                break;
            }

            weights.writeByte(table.symbol[state2]);
            int numberOfBits1 = table.numberOfBits[state2];
            state2 = (int) (table.newState[state2] + ls.peekBits(numberOfBits1));

            ls.load();

            if (ls.isOverflow()) {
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

    private static final class LocalStream {

        private BackwardIn in;
        private long bits;
        private int bitsConsumed;

        public LocalStream(BackwardIn in, long bits, int bitsConsumed) {
            this.in = in;
            this.bits = bits;
            this.bitsConsumed = bitsConsumed;
        }

        public long peekBits(int numberOfBits) {
            long value = (bits << bitsConsumed) >>> 1 >>> (Long.SIZE - numberOfBits - 1);
            bitsConsumed += numberOfBits;
            return value;
        }

        @Getter
        private boolean overflow;
        private boolean done;

        public void load() {
            overflow = false;
            done = false;

            if (bitsConsumed > 64) {
                overflow = true;
                done = true;
                return;
            }

            // offs is right before the loaded window, i.e. on the next byte to load
            if (in.getOffs() < 0) {
                done = true;
                return;
            }

            // shift in a new byte for each fully consumed one, until the stream start is reached
            int bytes = bitsConsumed / 8;

            for (; bytes > 0 && in.getOffs() >= 0; bytes--) {
                bits = (bits << 8) | in.getByte();
                bitsConsumed -= 8;
            }

            done = bytes > 0;
        }

    }

}
