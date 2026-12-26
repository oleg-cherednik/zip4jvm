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

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.TableSet;
import ru.olegcherednik.zip4jvm.compress.zstd.fse.FseTableForDecompressReader;

import lombok.RequiredArgsConstructor;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.DEFAULT_MAX_OFFSET_CODE_SYMBOL;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.LITERAL_LENGTH_TABLE_LOG;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MATCH_LENGTH_TABLE_LOG;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAX_LITERALS_LENGTH_SYMBOL;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAX_MATCH_LENGTH_SYMBOL;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.OFFSET_TABLE_LOG;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class FseCompressedTableCompute implements TableCompute {

    private final In in;
    private final long inputLimit;

    @Override
    public void computeLiteralsTable(TableSet ts, TableSet curTs) {
        curTs.literalsLength = new FseTableForDecompressReader(LITERAL_LENGTH_TABLE_LOG, ts.literalsLength)
                .readFseTable(in, (int) (inputLimit - in.getPos()), MAX_LITERALS_LENGTH_SYMBOL);
    }

    @Override
    public void computeOffsetsTable(TableSet ts, TableSet curTs) {
        curTs.offsetCodes = new FseTableForDecompressReader(OFFSET_TABLE_LOG, ts.offsetCodes)
                .readFseTable(in, (int) (inputLimit - in.getPos()), DEFAULT_MAX_OFFSET_CODE_SYMBOL);
    }

    @Override
    public void computeMatchLengthTable(TableSet ts, TableSet curTs) {
        curTs.matchLength = new FseTableForDecompressReader(MATCH_LENGTH_TABLE_LOG, ts.matchLength)
                .readFseTable(in, (int) (inputLimit - in.getPos()), MAX_MATCH_LENGTH_SYMBOL);
    }

}
