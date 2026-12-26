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

import lombok.RequiredArgsConstructor;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.DEFAULT_MAX_OFFSET_CODE_SYMBOL;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAX_LITERALS_LENGTH_SYMBOL;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAX_MATCH_LENGTH_SYMBOL;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class RleTableCompute implements TableCompute {

    private final In in;

    @Override
    public void computeLiteralsTable(TableSet ts, TableSet curTs) {
        int b = in.readByte();
        verify(b <= MAX_LITERALS_LENGTH_SYMBOL, "Value exceeds expected maximum value");

        ts.literalsLength.init(b);
        curTs.literalsLength = ts.literalsLength;
    }

    @Override
    public void computeOffsetsTable(TableSet ts, TableSet curTs) {
        int b = in.readByte();
        verify(b <= DEFAULT_MAX_OFFSET_CODE_SYMBOL, "Value exceeds expected maximum value");

        ts.offsetCodes.init(b);
        curTs.offsetCodes = ts.offsetCodes;
    }

    @Override
    public void computeMatchLengthTable(TableSet ts, TableSet curTs) {
        int b = in.readByte();
        verify(b <= MAX_MATCH_LENGTH_SYMBOL, "Value exceeds expected maximum value");

        ts.matchLength.init(b);
        curTs.matchLength = ts.matchLength;
    }

}
