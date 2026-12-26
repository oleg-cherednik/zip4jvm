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
