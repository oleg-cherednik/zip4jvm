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

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
public class Table {

    public int logSize;
    public final int[] newState;
    public final byte[] symbol;
    public final byte[] numberOfBits;

    public Table(int logSize) {
        int size = 1 << logSize;
        newState = new int[size];
        symbol = new byte[size];
        numberOfBits = new byte[size];
    }

    @SuppressWarnings({ "PMD.ArrayIsStoredDirectly", "AssignmentOrReturnOfFieldWithMutableType" })
    public Table(int logSize, int[] newState, byte[] symbol, byte[] numberOfBits) {
        int size = 1 << logSize;

        if (newState.length != size || symbol.length != size || numberOfBits.length != size)
            throw new IllegalArgumentException("Expected arrays to match provided size");

        this.logSize = logSize;
        this.newState = newState;
        this.symbol = symbol;
        this.numberOfBits = numberOfBits;
    }

    public void init(int value) {
        logSize = 0;
        symbol[0] = (byte) value;
        newState[0] = 0;
        numberOfBits[0] = 0;
    }

}
