package io.airlift.compress.zstd.io;

import io.airlift.compress.zstd.In;
import io.airlift.compress.zstd.compress.XXHash64;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.NotImplementedException;

import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 06.12.2026
 */
@RequiredArgsConstructor
public class XXHash64In implements In {

    private final In in;
    private final XXHash64 xxHash64 = new XXHash64();

    public long getChecksum() {
        return xxHash64.getValue();
    }

    // ---------- In ----------

    @Override
    public int readByte() {
        throw new NotImplementedException();
    }

    @Override
    public int readWord() {
        throw new NotImplementedException();
    }

    @Override
    public long readDword() {
        throw new NotImplementedException();
    }

    @Override
    public long readQword() {
        throw new NotImplementedException();
    }

    @Override
    public long getPos() {
        return in.getPos();
    }

    @Override
    public int available() {
        return in.available();
    }

    @Override
    public int read(byte[] buf) throws IOException {
        throw new NotImplementedException();
    }

    @Override
    public int read(byte[] buf, int offs, int len) throws IOException {
        int nowRead = in.read(buf, offs, len);

        if (nowRead >= 0)
            xxHash64.update(buf, offs, nowRead);

        return nowRead;
    }

    @Override
    public void close() throws IOException {
        in.close();
    }
}
