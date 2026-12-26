package ru.olegcherednik.zip4jvm.compress.zstd;

import ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameDecompressor;
import ru.olegcherednik.zip4jvm.compress.zstd.model.SlideWindow;
import org.apache.commons.io.IOUtils;

import java.io.IOException;
import java.io.InputStream;

/**
 * @author Oleg Cherednik
 * @since 25.10.2026
 */
public class ZstdInputStream extends InputStream {

    private final SlideWindow slideWindow = new SlideWindow();
    private final ZstdFrameDecompressor decompressor;

    private int offs;
    private int length;
    private boolean eof;

    public ZstdInputStream(InputStream is) {
        this((In) new InputStreamToInAdapter(is));
    }

    public ZstdInputStream(In in) {
        decompressor = new ZstdFrameDecompressor(in);
    }

    private void readNext() throws IOException {
        int nowRead;

        // a block can be decoded to 0 bytes (e.g. an empty frame), so skip such blocks
        do {
            nowRead = decompressor.readNextDataBlock(slideWindow);
        } while (nowRead == 0);

        if (nowRead < 0)
            eof = true;
        else {
            offs = 0;
            length = nowRead;
        }
    }

    // ---------- InputStream----------

    @Override
    public int read() throws IOException {
        if (eof)
            return IOUtils.EOF;

        if (offs == length)
            readNext();
        if (eof)
            return IOUtils.EOF;

        return slideWindow.getBuf()[slideWindow.getBlockStart() + offs++] & 0xFF;
    }

    // ---------- AutoCloseable ----------

    @Override
    public void close() throws IOException {
        decompressor.close();
        super.close();
    }

}
