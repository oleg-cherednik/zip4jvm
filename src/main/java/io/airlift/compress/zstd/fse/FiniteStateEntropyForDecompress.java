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
import io.airlift.compress.zstd.io.BitBackwardWindow;
import lombok.RequiredArgsConstructor;

import java.io.IOException;

import static io.airlift.compress.zstd.model.Util.verify;

@RequiredArgsConstructor
public class FiniteStateEntropyForDecompress {

    private final In in;
    private final Table table;

    public void decompress(Out out) throws IOException {
        BitBackwardWindow bbw = new BitBackwardWindow(new BackwardIn(in));
        verify(bbw.readBitsAsInt(1) == 1, "Huffman stream highest bit should be 1");

        int s1 = bbw.readBitsAsInt(table.logSize);
        int s2 = bbw.readBitsAsInt(table.logSize);

        out.writeByte(table.symbol[s1]);
        out.writeByte(table.symbol[s2]);

        boolean done1 = false;
        boolean done2 = false;

        while (bbw.availableBits() >= 0 && (!done1 || !done2)) {
            int numBits1 = table.numberOfBits[s1];
            int numBits2 = table.numberOfBits[s2];

            if (bbw.availableBits() >= numBits1) {
                s1 = table.newState[s1] + bbw.readBitsAsInt(numBits1);
                out.writeByte(table.symbol[s1]);
            } else
                done1 = true;

            if (bbw.availableBits() >= numBits2) {
                s2 = table.newState[s2] + bbw.readBitsAsInt(numBits2);
                out.writeByte(table.symbol[s2]);
            } else
                done2 = true;
        }
    }

}
