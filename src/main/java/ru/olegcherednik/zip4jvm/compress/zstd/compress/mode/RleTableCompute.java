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
