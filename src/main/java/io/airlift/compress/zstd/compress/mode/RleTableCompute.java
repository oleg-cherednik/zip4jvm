package io.airlift.compress.zstd.compress.mode;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.compress.TableSet;
import lombok.RequiredArgsConstructor;

import static io.airlift.compress.zstd.model.Constants.MAX_LITERALS_LENGTH_SYMBOL;
import static io.airlift.compress.zstd.model.Constants.MAX_MATCH_LENGTH_SYMBOL;
import static io.airlift.compress.zstd.model.Constants.MAX_OFFSET_CODE_SYMBOL;
import static io.airlift.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class RleTableCompute implements TableCompute {

    private final int literalsMax = MAX_LITERALS_LENGTH_SYMBOL;
    private final int offsetsMax = MAX_OFFSET_CODE_SYMBOL;
    private final int matchLengthMax = MAX_MATCH_LENGTH_SYMBOL;

    @Override
    public void computeLiteralsTable(In in, TableSet ts, TableSet curTs) {
        int b = in.readByte();
        verify(b <= literalsMax, "Value exceeds expected maximum value");

        ts.literalsLength.init(b);
        curTs.literalsLength = ts.literalsLength;
    }

//    public void computeOffsetsTable(In in, TableSet ts, TableSet curTs) {
//        int b = in.readByte();
//        verify(b <= offsetsMax, "Value exceeds expected maximum value");
//
//        ts.offsetCodes.init(b);
//        curTs.offsetCodes = ts.offsetCodes;
//    }
//
//    public void computeMatchLengthTable(In in, TableSet ts, TableSet curTs) {
//        int b = in.readByte();
//        verify(b <= matchLengthMax, "Value exceeds expected maximum value");
//
//        ts.matchLength.init(b);
//        curTs.matchLength = ts.matchLength;
//    }

}
