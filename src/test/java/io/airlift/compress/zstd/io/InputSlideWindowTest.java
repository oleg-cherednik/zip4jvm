package io.airlift.compress.zstd.io;

import org.testng.annotations.Test;

import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 06.12.2026
 */
@Test
public class InputSlideWindowTest {

    public void foo() throws IOException {
        int windowSize = 20;
        int blockSize = 7;
        InputSlideWindow isw = new InputSlideWindow(windowSize, blockSize);

        ByteArrayRandomAccess in = new ByteArrayRandomAccess(250);

        for (int i = 0; i < in.getLimit(); i++)
            in.writeByte(i);

        in.setOffs(0);

        int remaining = in.getLimit();

        while (remaining > 0) {
            int delta = isw.slide();
            System.out.println("delta: " + delta);

            int read = isw.fill(in, Math.min(blockSize, remaining));

            if (read <= 0)
                break;

            remaining -= read;
        }


        int a = 0;
        a++;
    }

}
