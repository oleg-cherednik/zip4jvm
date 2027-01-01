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

import ru.olegcherednik.zip4jvm.compress.zstd.huffman.Table;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.LITERAL_LENGTH_TABLE_LOG;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MATCH_LENGTH_TABLE_LOG;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.OFFSET_TABLE_LOG;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
public final class TableSet {

    public Table literalsLength;
    public Table offsetCodes;
    public Table matchLength;

    public static TableSet createNull() {
        return new TableSet();
    }

    public static TableSet createEmpty() {
        TableSet ts = new TableSet();
        ts.literalsLength = new Table(LITERAL_LENGTH_TABLE_LOG);
        ts.offsetCodes = new Table(OFFSET_TABLE_LOG);
        ts.matchLength = new Table(MATCH_LENGTH_TABLE_LOG);
        return ts;
    }

    public void reset() {
        literalsLength = null;
        offsetCodes = null;
        matchLength = null;
    }

}
