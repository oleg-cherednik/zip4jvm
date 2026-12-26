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

    private final In in;

    @Override
    public void computeLiteralsTable(TableSet ts, TableSet curTs) {
        verify(curTs.literalsLength != null, "Expected match length table to be present");
    }

    @Override
    public void computeOffsetsTable(TableSet ts, TableSet curTs) {
        verify(curTs.offsetCodes != null, "Expected match length table to be present");
    }

    @Override
    public void computeMatchLengthTable(TableSet ts, TableSet curTs) {
        verify(curTs.matchLength != null, "Expected match length table to be present");
    }

}
