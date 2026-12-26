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

import java.io.IOException;

import static io.airlift.compress.zstd.model.Util.highestBit;
import static io.airlift.compress.zstd.model.Util.verify;

@RequiredArgsConstructor
public class FiniteStateEntropyForDecompress {

    private final In in;
    private final Table table;

    public void decompress(Out out) throws IOException {
        LocalBitBackwardIn ls = new LocalBitBackwardIn(in);

        int s1 = ls.readBitsAsInt(table.logSize);
        int s2 = ls.readBitsAsInt(table.logSize);

        out.writeByte(table.symbol[s1]);
        out.writeByte(table.symbol[s2]);

        boolean done1 = false;
        boolean done2 = false;

        while (ls.availableBits() >= 0 && (!done1 || !done2)) {
            int numBits1 = table.numberOfBits[s1];
            int numBits2 = table.numberOfBits[s2];

            if (ls.availableBits() >= numBits1) {
                s1 = table.newState[s1] + ls.readBitsAsInt(numBits1);
                out.writeByte(table.symbol[s1]);
            } else
                done1 = true;

            if (ls.availableBits() >= numBits2) {
                s2 = table.newState[s2] + ls.readBitsAsInt(numBits2);
                out.writeByte(table.symbol[s2]);
            } else
                done2 = true;
        }
    }

    // TODO looks same as BitBackwardWindow
    public static final class LocalBitBackwardIn {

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

        public int availableBits() {
            return in.available() * 8 + loadedAvailableBits();
        }

        public int loadedAvailableBits() {
            return Long.SIZE - bitsConsumed;
        }

        public int readBitsAsInt(int num) {
            num = Math.min(num, Integer.SIZE);
            loadRequiredBits(num);

            num = Math.min(loadedAvailableBits(), num);

            long value = (bits << bitsConsumed) >>> 1 >>> (Long.SIZE - num - 1);
            bitsConsumed += num;

            if(num == 0) {
                long v = (bits << bitsConsumed) >>> (Long.SIZE - num);
                int a = 0;
                a++;
            }

            return (int) value;
        }

        /*
            public int peekBitsAsInt(int num) {
        num = Math.min(num, Integer.SIZE);
        loadRequiredBits(num);

        num = Math.min(loadedAvailableBits(), num);
        return (int) ((bits << bitsConsumed) >>> (Long.SIZE - num));
    }
         */

        private void loadRequiredBits(int requiredBits) {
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
