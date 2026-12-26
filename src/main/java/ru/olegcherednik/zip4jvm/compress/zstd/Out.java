package ru.olegcherednik.zip4jvm.compress.zstd;

import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;

import java.io.Closeable;
import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 17.11.2026
 */
public interface Out extends Closeable {

    int available();

    int getLimit();

    int getOffs();

    void writeByte(int x);

    void writeWord(int x);

    void writeDword(long x);

    default void copyMemory(RandomAccess rao) throws IOException {
        copyMemory(rao, rao.available());
    }

    void copyMemory(RandomAccess rao, int size) throws IOException;

}
