package ru.olegcherednik.zip4jvm.compress.zstd.compress.mode;

import ru.olegcherednik.zip4jvm.compress.zstd.compress.TableSet;
import lombok.RequiredArgsConstructor;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.verify;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
@RequiredArgsConstructor
public class RepeatTableCompute implements TableCompute {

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
