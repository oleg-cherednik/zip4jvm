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

import lombok.RequiredArgsConstructor;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class RepeatTableCompute implements TableCompute {

    @Override
    public void computeLiteralsTable(TableSet ts, TableSet curTs) {
        verify(curTs.literalsLength != null, "Expected match length table to be present");
    }

    @Override
    public void computeOffsetsTable(TableSet ts, TableSet curTs) {
        verify(curTs.offsetCodes != null, "Expected match length table to be present");
    }

    @Override
    public void computeMatchLengthTable(TableSet ts, TableSet curTs) {
        verify(curTs.matchLength != null, "Expected match length table to be present");
    }

}
