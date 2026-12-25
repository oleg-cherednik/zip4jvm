package io.airlift.compress.zstd.compress.mode;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.compress.TableSet;
import io.airlift.compress.zstd.fse.decompress.FseTableForDecompressReader;
import lombok.RequiredArgsConstructor;

import static io.airlift.compress.zstd.model.Constants.LITERAL_LENGTH_TABLE_LOG;
import static io.airlift.compress.zstd.model.Constants.MAX_LITERALS_LENGTH_SYMBOL;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class FseCompressedTableCompute implements TableCompute {

    private final long inputLimit;

    @Override
    public void computeLiteralsTable(In in, TableSet ts, TableSet curTs) {
        new FseTableForDecompressReader(LITERAL_LENGTH_TABLE_LOG, ts.literalsLength, LITERAL_LENGTH_TABLE_LOG)
                .readFseTable(in, (int) (inputLimit - in.getPos()), MAX_LITERALS_LENGTH_SYMBOL);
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
