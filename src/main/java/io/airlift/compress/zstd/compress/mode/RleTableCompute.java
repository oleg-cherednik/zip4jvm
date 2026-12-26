package io.airlift.compress.zstd.compress.mode;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.compress.TableSet;
import lombok.RequiredArgsConstructor;

import static io.airlift.compress.zstd.model.Constants.DEFAULT_MAX_OFFSET_CODE_SYMBOL;
import static io.airlift.compress.zstd.model.Constants.MAX_LITERALS_LENGTH_SYMBOL;
import static io.airlift.compress.zstd.model.Constants.MAX_MATCH_LENGTH_SYMBOL;
import static io.airlift.compress.zstd.model.Util.verify;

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
        int value = in.readByte();
        verify(value <= DEFAULT_MAX_OFFSET_CODE_SYMBOL, "Value exceeds expected maximum value");
        ts.offsetCodes.init(value);
        curTs.offsetCodes = ts.offsetCodes;
    }

    @Override
    public void computeMatchLengthTable(TableSet ts, TableSet curTs) {
        int value = in.readByte();
        verify(value <= MAX_MATCH_LENGTH_SYMBOL, "Value exceeds expected maximum value");

        ts.matchLength.init(value);
        curTs.matchLength = ts.matchLength;
    }

}
