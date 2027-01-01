package ru.olegcherednik.zip4jvm.compress.zstd;

import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;

import java.io.DataOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * @author Oleg Cherednik
 * @since 01.01.2027
 */
public class OutputStreamToOutAdapter extends FilterOutputStream implements Out {

    public OutputStreamToOutAdapter(OutputStream out) {
        super(new DataOutputStream(out));
    }

    // ---------- Out ----------

    @Override
    public int available() {
        return 0;
    }

    @Override
    public int getLimit() {
        return 0;
    }

    @Override
    public int getOffs() {
        return 0;
    }

    @Override
    public void writeByte(int x) {
        int a = 0;
        a++;
    }

    @Override
    public void writeWord(int x) {
        int a = 0;
        a++;
    }

    @Override
    public void writeDword(long x) {
        int a = 0;
        a++;
    }

    @Override
    public void copyMemory(RandomAccess rao, int size) throws IOException {
        int a = 0;
        a++;
    }
}
