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
