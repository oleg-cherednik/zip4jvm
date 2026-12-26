package ru.olegcherednik.zip4jvm.compress.zstd.compress.mode;

import ru.olegcherednik.zip4jvm.compress.zstd.compress.TableSet;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
public interface TableCompute {

    void computeLiteralsTable(TableSet ts, TableSet curTs);

    void computeOffsetsTable(TableSet ts, TableSet curTs);

    void computeMatchLengthTable(TableSet ts, TableSet curTs);

}
