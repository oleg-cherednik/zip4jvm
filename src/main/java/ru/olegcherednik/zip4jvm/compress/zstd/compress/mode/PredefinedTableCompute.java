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
package ru.olegcherednik.zip4jvm.compress.zstd.compress.mode;

import ru.olegcherednik.zip4jvm.compress.zstd.compress.TableSet;
import ru.olegcherednik.zip4jvm.compress.zstd.huffman.Table;

import lombok.RequiredArgsConstructor;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class PredefinedTableCompute implements TableCompute {

    private final Table literalsLength;
    private final Table offsetCodes;
    private final Table matchLength;

    @Override
    public void computeLiteralsTable(TableSet ts, TableSet curTs) {
        curTs.literalsLength = literalsLength;
    }

    @Override
    public void computeOffsetsTable(TableSet ts, TableSet curTs) {
        curTs.offsetCodes = offsetCodes;
    }

    @Override
    public void computeMatchLengthTable(TableSet ts, TableSet curTs) {
        curTs.matchLength = matchLength;
    }

}
