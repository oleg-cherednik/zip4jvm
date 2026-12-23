package io.airlift.compress.zstd.io;

import org.testng.annotations.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Oleg Cherednik
 * @since 23.12.2026
 */
@Test
public class BitBackwardWindowTest {

    public void foo() throws IOException {
        byte[] data = {
                (byte) 0b11010110,
                (byte) 0b11010101,
                (byte) 0b10101010,
                (byte) 0b10101011,
                (byte) 0b11011001
        };

        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data, 0, data.length));
        BitBackwardWindow bbw = new BitBackwardWindow(in);

        int val = bbw.peekBitsAsInt(3);

        int a = 0;
    }

}
