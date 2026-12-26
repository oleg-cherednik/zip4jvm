package ru.olegcherednik.zip4jvm.compress.zstd.io;

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 18.11.2026
 */
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
public class BoundInDecorator implements In {

    private final In in;
    private final long loPos;
    private final long totalBytes;

    public static BoundInDecorator create(In in, long totalBytes) {
        return new BoundInDecorator(in, in.getPos(), Math.min(in.available(), totalBytes));
    }

    // ---------- In ----------

    @Override
    public int readByte() {
        return in.readByte();
    }

    @Override
    public int readWord() {
        return in.readWord();
    }

    @Override
    public long readDword() {
        return in.readDword();
    }

    @Override
    public long readQword() {
        return in.readQword();
    }

    @Override
    public long getPos() {
        return in.getPos();
    }

    @Override
    public int available() {
        return (int) (totalBytes - getPos() + loPos);
    }

    @Override
    public int read(byte[] buf) throws IOException {
        return in.read(buf);
    }

    @Override
    public int read(byte[] buf, int offs, int len) throws IOException {
        return in.read(buf, offs, len);
    }

    // ---------- Closeable ----------

    @Override
    public void close() throws IOException {
        in.close();
    }

    // ---------- Object ----------

    @Override
    public String toString() {
        return String.format("offs: %d, available: %d", getPos(), available());
    }
}
