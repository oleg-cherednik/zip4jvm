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
package ru.olegcherednik.zip4jvm.compress.zstd.compress;

import lombok.Getter;

import java.util.Arrays;

@Getter
public class BlockCompressionState {

    private final Table hashTable;
    private final Table chainTable;
    private int windowBaseOffs;

    public BlockCompressionState(CompressionParameters parameters) {
        hashTable = new Table(parameters.getHashLog());
        chainTable = new Table(parameters.getChainLog());
    }

    public void reset() {
        hashTable.reset();
        chainTable.reset();
    }

    public void enforceMaxDistance(int newOffs) {
        if (windowBaseOffs < newOffs)
            windowBaseOffs = newOffs;
    }

    public void rebase(int delta) {
        if (delta <= 0)
            return;

        hashTable.rebase(delta);
        chainTable.rebase(delta);
        windowBaseOffs = Math.max(0, windowBaseOffs - delta);
    }

    public static final class Table {

        private final int[] data;
        @Getter
        private final int bits;

        public Table(int bits) {
            this.bits = bits;
            data = new int[1 << bits];
        }

        public int get(int offs) {
            return data[offs];
        }

        public void set(int offs, int val) {
            data[offs] = val;
        }

        public void reset() {
            Arrays.fill(data, 0);
        }

        public void rebase(int delta) {
            for (int i = 0; i < data.length; i++) {
                int v = data[i];
                data[i] = v >= delta ? v - delta : 0;
            }
        }

    }

}
