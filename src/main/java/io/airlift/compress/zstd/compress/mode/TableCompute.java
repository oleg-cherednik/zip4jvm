package io.airlift.compress.zstd.compress.mode;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.compress.TableSet;

/**
 * @author Oleg Cherednik
 * @since 26.12.2026
 */
public interface TableCompute {

    void computeLiteralsTable(In in, TableSet ts, TableSet curTs);

    void computeOffsetsTable(In in, TableSet ts, TableSet curTs);

    void computeMatchLengthTable(In in, TableSet ts, TableSet curTs);

}
