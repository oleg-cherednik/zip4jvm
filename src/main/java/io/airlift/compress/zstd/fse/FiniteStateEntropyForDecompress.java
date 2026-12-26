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
package io.airlift.compress.zstd.fse;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.Out;
import io.airlift.compress.zstd.huffman.Table;
import io.airlift.compress.zstd.io.BackwardIn;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.io.IOException;

import static io.airlift.compress.zstd.model.Constants.SIZE_OF_QWORD;
import static io.airlift.compress.zstd.model.Util.highestBit;
import static io.airlift.compress.zstd.model.Util.verify;

@RequiredArgsConstructor
public class FiniteStateEntropyForDecompress {

    private final Table table;

    public void decompress(In in, Out out) throws IOException {
        LocalStream ls = new LocalStream(in);

        int state1 = ls.readBitsAsInt(table.logSize);
        int state2 = ls.readBitsAsInt(table.logSize);

        do {
            int numberOfBits;

            out.writeByte(table.symbol[state1]);
            numberOfBits = table.numberOfBits[state1];
            state1 = table.newState[state1] + ls.readBitsAsInt(numberOfBits);

            out.writeByte(table.symbol[state2]);
            numberOfBits = table.numberOfBits[state2];
            state2 = table.newState[state2] + ls.readBitsAsInt(numberOfBits);

            out.writeByte(table.symbol[state1]);
            numberOfBits = table.numberOfBits[state1];
            state1 = table.newState[state1] + ls.readBitsAsInt(numberOfBits);

            out.writeByte(table.symbol[state2]);
            numberOfBits = table.numberOfBits[state2];
            state2 = table.newState[state2] + ls.readBitsAsInt(numberOfBits);

            ls.load();

        } while (!ls.done);

        while (true) {
            out.writeByte(table.symbol[state1]);
            int numberOfBits = table.numberOfBits[state1];
            state1 = table.newState[state1] + ls.readBitsAsInt(numberOfBits);

            ls.load();

            if (ls.isOverflow()) {
                out.writeByte(table.symbol[state2]);
                break;
            }

            out.writeByte(table.symbol[state2]);
            int numberOfBits1 = table.numberOfBits[state2];
            state2 = table.newState[state2] + ls.readBitsAsInt(numberOfBits1);

            ls.load();

            if (ls.isOverflow()) {
                out.writeByte(table.symbol[state1]);
                break;
            }
        }
    }

    // TODO looks same as BitBackwardWindow
    private static final class LocalStream {

        private final BackwardIn in;

        private long bits;
        private int bitsConsumed;

        public LocalStream(In in) throws IOException {
            this.in = new BackwardIn(in);
            verify(this.in.getTotalBytes() >= 1, "Bitstream is empty");
            init();
        }

        private void init() {
            bits = readHead();
            bitsConsumed = getBitsConsumed();
        }

        public int availableBits() {
            return in.available() * 8 + loadedAvailableBits();
        }

        public int loadedAvailableBits() {
            return Long.SIZE - bitsConsumed;
        }

        private long readHead() {
            int size = Math.min(in.getTotalBytes(), SIZE_OF_QWORD);
            long bits = 0;

            for (int i = 0; i < size; i++)
                bits = (bits << 8) | in.getByte();

            return bits;
        }

        private int getBitsConsumed() {
            int lastByte = in.peekLastByte();
            verify(lastByte != 0, "Bitstream end mark not present");

            int padding = Math.max(0, SIZE_OF_QWORD - in.getTotalBytes());
            return SIZE_OF_QWORD - highestBit(lastByte) + padding * 8;
        }

        public int readBitsAsInt(int num) {
            loadRequiredBits(num);
            long value = (bits << bitsConsumed) >>> 1 >>> (Long.SIZE - num - 1);
            bitsConsumed += num;

            long mask = 0x0;

            for (int i = 0; i < loadedAvailableBits(); i++)
                mask = mask << 1 | 0x1;

            bits &= mask;

            return (int) value;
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

        protected void loadRequiredBits(int requiredBits) {
            if (requiredBits <= loadedAvailableBits())
                return;

            int bytesToRead = (int) Math.ceil((requiredBits - loadedAvailableBits()) / 8.0);

            for (int i = 0; i < bytesToRead; i++) {
                if (in.available() <= 0)
                    break;

                int b = in.getByte();
                bits = (bits << 8) | b;
                bitsConsumed -= 8;
            }
        }

    }

}
