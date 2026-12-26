package ru.olegcherednik.zip4jvm.compress.zstd.io;

import org.testng.annotations.Test;

import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 21.11.2026
 */
@Test
public class ByteArrayRandomAccessInTest {

    public void foo() throws IOException {
        ByteArrayRandomAccess in = new ByteArrayRandomAccess(250);

        for (int i = 0; i < in.getLimit(); i++)
            in.writeByte(i);

        in.setOffs(0);

        int remaining = in.getLimit();
        SlideWindowByteArrayRandomAccess barai = new SlideWindowByteArrayRandomAccess(10, 5);
        int blockSize = 8;

        while (remaining > 0) {
            int delta = barai.slide();
            System.out.println("delta: " + delta);

            int read = barai.fill(in, Math.min(blockSize, remaining));

            if (read <= 0)
                break;

            remaining -= read;
        }


        int a = 0;
        a++;
    }


}
