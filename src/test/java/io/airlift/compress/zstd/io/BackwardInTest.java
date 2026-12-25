package io.airlift.compress.zstd.io;

import org.apache.commons.io.IOUtils;
import org.testng.annotations.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Oleg Cherednik
 * @since 07.12.2026
 */
@Test
public class BackwardInTest {

    public void shouldCopyTheRequestedRangeAndKeepItsStartPosition() throws IOException {
        byte[] data = { 0x01, 0x02, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77 };
        ByteArrayRandomAccess in = new ByteArrayRandomAccess(data, 2, data.length);
        BackwardIn bi = new BackwardIn(BoundInDecorator.create(in, 3));

        assertThat(bi.getTotalBytes()).isEqualTo(3);
        assertThat(bi.getOffs()).isEqualTo(2);
        assertThat(in.getPos()).isEqualTo(5);
        assertThat(bi.toString()).isEqualTo("offs: 2, total: 3");
    }

    public void shouldReadBytesFromTheEndTowardTheStart() throws IOException {
        byte[] data = { 0x11, 0x22, 0x33, 0x44 };
        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));

        assertThat(in.peekLastByte()).isEqualTo(0x44);
        assertThat(in.getOffs()).isEqualTo(3);

        assertThat(in.getByte()).isEqualTo(0x44);
        assertThat(in.getByte()).isEqualTo(0x33);
        assertThat(in.getByte()).isEqualTo(0x22);
        assertThat(in.getByte()).isEqualTo(0x11);
        assertThat(in.getOffs()).isEqualTo(-1);
        // the end byte stays available after the cursor has moved
        assertThat(in.peekLastByte()).isEqualTo(0x44);
    }

    public void shouldReadLongAsLittleEndianOfTheLastEightBytes() throws IOException {
        byte[] data = { 0x01, 0x02, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, (byte) 0x88 };
        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));

        // bytes [11 22 33 44 55 66 77 88], 0x88 in the high byte
        assertThat(in.readQword()).isEqualTo(0x88_77_66_55_44_33_22_11L);
        assertThat(in.getOffs()).isEqualTo(1);
        assertThat(in.getByte()).isEqualTo(0x02);
        assertThat(in.getByte()).isEqualTo(0x01);
    }

    public void shouldNotMoveCursorWhenCountingConsumedBits() throws IOException {
        byte[] data = { 0x11, 0x22, 0x70 };
        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));

        assertThat(in.getOffs()).isEqualTo(data.length - 1);
        assertThat(in.getByte()).isEqualTo(0x70);
    }

    public void shouldCorrectlyCountAvailableBytes() throws IOException {
        byte[] data = { 0x11, 0x22, 0x70 };
        BackwardIn in = new BackwardIn(new ByteArrayRandomAccess(data));

        assertThat(in.available()).isEqualTo(3);

        in.getByte();
        assertThat(in.available()).isEqualTo(2);

        in.getByte();
        assertThat(in.available()).isEqualTo(1);

        in.getByte();
        assertThat(in.available()).isEqualTo(0);
        assertThat(in.getByte()).isEqualTo(IOUtils.EOF);
    }

}
