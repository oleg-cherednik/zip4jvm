package ru.olegcherednik.zip4jvm.compress.zstd.io;

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import ru.olegcherednik.zip4jvm.compress.zstd.Out;

import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 17.11.2026
 */
public interface RandomAccess extends In, Out {

    // TODO limit выставляется не верно
    RandomAccess slice(int offs, int len);

    void setOffs(int offs);

    int readPrevByte();

    // ---------- Closeable ----------

    @Override
    default void close() throws IOException {
    }

}
