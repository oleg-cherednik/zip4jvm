package io.airlift.compress.zstd.compress.mode;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.compress.TableSet;
import io.airlift.compress.zstd.huffman.Table;
import lombok.RequiredArgsConstructor;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class PredefinedTableCompute implements TableCompute {

    private final Table literalsLength;
    private final Table offsetCodes;

    @Override
    public void computeLiteralsTable(In in, TableSet ts, TableSet curTs) {
        curTs.literalsLength = literalsLength;
    }

    @Override
    public void computeOffsetsTable(In in, TableSet ts, TableSet curTs) {
        curTs.offsetCodes = offsetCodes;
    }

//    public void computeMatchLengthTable(In in, TableSet ts, TableSet curTs) {
//        int b = in.readByte();
//        verify(b <= matchLengthMax, "Value exceeds expected maximum value");
//
//        ts.matchLength.init(b);
//        curTs.matchLength = ts.matchLength;
//    }

}
