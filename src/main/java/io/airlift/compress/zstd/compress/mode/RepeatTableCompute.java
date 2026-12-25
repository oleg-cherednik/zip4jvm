package io.airlift.compress.zstd.compress.mode;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.compress.TableSet;
import lombok.RequiredArgsConstructor;

import static io.airlift.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class RepeatTableCompute implements TableCompute {

    @Override
    public void computeLiteralsTable(In in, TableSet ts, TableSet curTs) {
        verify(curTs.literalsLength != null, "Expected match length table to be present");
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
