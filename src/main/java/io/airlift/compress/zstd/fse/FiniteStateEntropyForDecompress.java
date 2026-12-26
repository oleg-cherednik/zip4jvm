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
import lombok.RequiredArgsConstructor;
import org.apache.commons.io.IOUtils;

import java.io.IOException;

import static io.airlift.compress.zstd.model.Util.highestBit;
import static io.airlift.compress.zstd.model.Util.verify;

@RequiredArgsConstructor
public class FiniteStateEntropyForDecompress {

    private final Table table;

    public void decompress(In in, Out out) throws IOException {
        LocalBitBackwardIn ls = new LocalBitBackwardIn(in);

        int state1 = ls.readBitsAsInt(table.logSize);
        int state2 = ls.readBitsAsInt(table.logSize);

        System.out.printf("state: %d - %d\n", state1, state2);

        while (ls.inAvailable() > 0) {
            System.out.println("--- 1 ---");
            System.out.printf("state: %d - %d\n", state1, state2);
            state1 = decompressState(ls, out, state1);
            state2 = decompressState(ls, out, state2);
            ls.load();
        }

        while (ls.availableBits() >= 0) {
            System.out.println("--- 2 ---");

            out.writeByte(table.symbol[state1]);
            state1 = decompressState2(ls, state1);

            if (state1 == IOUtils.EOF) {
                out.writeByte(table.symbol[state2]);
                break;
            }

            out.writeByte(table.symbol[state2]);
            state2 = decompressState2(ls, state2);

            if (state2 == IOUtils.EOF) {
                out.writeByte(table.symbol[state1]);
                break;
            }
        }


        System.out.println("------------------------------------------------------------");
    }

    private int decompressState(LocalBitBackwardIn ls, Out out, int state) {
        System.out.printf("decompressState: ab=%d, ia=%d\n", ls.availableBits(), ls.inAvailable());
        out.writeByte(table.symbol[state]);
        int numBits = table.numberOfBits[state];
        return ls.availableBits() >= numBits ? table.newState[state] + ls.readBitsAsInt(numBits) : IOUtils.EOF;
    }

    private int decompressState2(LocalBitBackwardIn ls, int state) {
        System.out.printf("decompressState: ab=%d, ia=%d\n", ls.availableBits(), ls.inAvailable());
        int numBits = table.numberOfBits[state];
        return ls.availableBits() >= numBits ? table.newState[state] + ls.readBitsAsInt(numBits) : IOUtils.EOF;
    }

    // TODO looks same as BitBackwardWindow
    private static final class LocalBitBackwardIn {

        private final BackwardIn in;

        private long bits;
        private int bitsConsumed = Long.SIZE;

        public LocalBitBackwardIn(In in) throws IOException {
            this.in = new BackwardIn(in);
            verify(this.in.getTotalBytes() >= 1, "Bitstream is empty");
            init();
            readBitsAsInt(1);
        }

        private void init() {
            bits = in.getByte();
            bitsConsumed -= highestBit((int) bits) + 1;
        }

        public int inAvailable() {
            return in.available();
        }

        public int availableBits() {
            return in.available() * 8 + loadedAvailableBits();
        }

        public int loadedAvailableBits() {
            return Long.SIZE - bitsConsumed;
        }

        public int readBitsAsInt(int num) {
            loadRequiredBits(num);

            if (availableBits() < num) {
                int a = 0;
                a++;
            }

            long value = (bits << bitsConsumed) >>> 1 >>> (Long.SIZE - num - 1);
            bitsConsumed += num;

            long mask = 0x0;

            for (int i = 0; i < loadedAvailableBits(); i++)
                mask = mask << 1 | 0x1;

            bits &= mask;

            return (int) value;
        }

        public void load() {
            int bytesToRead = Math.min(1, bitsConsumed / 8);

            for (int i = 0; i < bytesToRead && in.available() > 0; i++) {
                int b = in.getByte();
                bits = (bits << 8) | b;
                bitsConsumed -= 8;
            }
        }

        protected void loadRequiredBits(int requiredBits) {
            if (requiredBits <= loadedAvailableBits())
                return;

            int bytesToRead = (int) Math.ceil((requiredBits - loadedAvailableBits()) / 8.0);

            for (int i = 0; i < bytesToRead && in.available() > 0; i++) {
                int b = in.getByte();
                bits = (bits << 8) | b;
                bitsConsumed -= 8;
            }
        }

    }

}
