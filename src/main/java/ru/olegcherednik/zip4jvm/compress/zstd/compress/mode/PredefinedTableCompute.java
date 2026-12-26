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
