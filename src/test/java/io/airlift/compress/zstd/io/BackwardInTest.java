package io.airlift.compress.zstd.io;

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
        byte[] data = { 0x10, 0x21, 0x32, 0x43, 0x54, (byte) 0x80 };
        ByteArrayRandomAccess in = new ByteArrayRandomAccess(data, 2, data.length);

        BackwardIn decorator = new BackwardIn(BoundInDecorator.create(in, 3));

        assertThat(decorator.getTotalBytes()).isEqualTo(3);
        assertThat(decorator.getOffs()).isEqualTo(2);
        assertThat(in.getPos()).isEqualTo(5);
        assertThat(decorator.toString()).isEqualTo("offs: 2, total: 3");
    }

    public void shouldReadBytesFromTheEndTowardTheStart() throws IOException {
        byte[] data = { 0x11, 0x22, 0x33, (byte) 0x80 };
        BackwardIn decorator = new BackwardIn(BoundInDecorator.create(source(data), data.length));

        assertThat(decorator.getLastByte()).isEqualTo(0x80);
        assertThat(decorator.getOffs()).isEqualTo(data.length - 1);

        assertThat(decorator.getByte()).isEqualTo(0x80);
        assertThat(decorator.getByte()).isEqualTo(0x33);
        assertThat(decorator.getByte()).isEqualTo(0x22);
        assertThat(decorator.getByte()).isEqualTo(0x11);
        assertThat(decorator.getOffs()).isEqualTo(-1);
        // the end byte stays available after the cursor has moved
        assertThat(decorator.getLastByte()).isEqualTo(0x80);
    }

    public void shouldReadLongAsLittleEndianOfTheLastEightBytes() throws IOException {
        byte[] data = { 0x01, 0x02, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, (byte) 0x88 };
        BackwardIn bd = new BackwardIn(BoundInDecorator.create(source(data), data.length));

        // bytes [11 22 33 44 55 66 77 88], 0x88 in the high byte
        assertThat(bd.readQword()).isEqualTo(0x88_77_66_55_44_33_22_11L);
        assertThat(bd.getOffs()).isEqualTo(1);
        assertThat(bd.getByte()).isEqualTo(0x02);
        assertThat(bd.getByte()).isEqualTo(0x01);
    }

    public void shouldNotMoveCursorWhenCountingConsumedBits() throws IOException {
        byte[] data = { 0x11, 0x22, (byte) 0x80 };
        BackwardIn bd = new BackwardIn(BoundInDecorator.create(source(data), data.length));

        assertThat(bd.getOffs()).isEqualTo(data.length - 1);
        assertThat(bd.getByte()).isEqualTo(0x80);
    }

    private static ByteArrayRandomAccess source(byte[] data) {
        return new ByteArrayRandomAccess(data, 0, data.length);
    }

}
