package io.airlift.compress.zstd.io;

import org.testng.annotations.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author Oleg Cherednik
 * @since 07.12.2026
 */
@Test
public class BackwardDecoratorTest {

    public void shouldCopyTheRequestedRangeAndKeepItsStartPosition() throws IOException {
        byte[] data = { 0x10, 0x21, 0x32, 0x43, 0x54, (byte) 0x80 };
        ByteArrayRandomAccess in = new ByteArrayRandomAccess(data, 2, data.length);

        BackwardDecorator decorator = new BackwardDecorator(in, 3);

        assertThat(decorator.getTotalBytes()).isEqualTo(3);
        assertThat(decorator.getOffs()).isEqualTo(2);
        assertThat(in.getPos()).isEqualTo(5);
        assertThat(decorator.toString()).isEqualTo("offs: 2, total: 3");
    }

    public void shouldReadBytesFromTheEndTowardTheStart() throws IOException {
        byte[] data = { 0x11, 0x22, 0x33, (byte) 0x80 };
        BackwardDecorator decorator = new BackwardDecorator(source(data), data.length);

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
        BackwardDecorator bd = new BackwardDecorator(source(data), data.length);

        // bytes [11 22 33 44 55 66 77 88], 0x88 in the high byte
        assertThat(bd.getLong()).isEqualTo(0x88_77_66_55_44_33_22_11L);
        assertThat(bd.getOffs()).isEqualTo(1);
        assertThat(bd.getByte()).isEqualTo(0x02);
        assertThat(bd.getByte()).isEqualTo(0x01);
    }

    public void shouldCountInitialBitsFromTheEndMark() throws IOException {
        assertThat(bitsConsumed(8, 0x01)).isEqualTo(8);
        assertThat(bitsConsumed(8, 0x10)).isEqualTo(4);
        assertThat(bitsConsumed(8, 0x80)).isEqualTo(1);
        assertThat(bitsConsumed(9, 0x80)).isEqualTo(1);
    }

    public void shouldCountPaddingWhenStreamIsShorterThanEightBytes() throws IOException {
        // one byte 0x01: 8 bits of that byte plus 7 bytes of high padding
        assertThat(bitsConsumed(1, 0x01)).isEqualTo(64);
        // three bytes, end mark in bit 7: 1 consumed bit plus 5 bytes of padding
        assertThat(bitsConsumed(3, 0x80)).isEqualTo(41);
        // seven bytes, highest set bit is bit 4: 4 consumed bits plus 1 byte of padding
        assertThat(bitsConsumed(7, 0x10)).isEqualTo(12);
    }

    public void shouldRejectStreamWhoseLastByteIsZero() throws IOException {
        byte[] data = { 0x11, 0x22, 0x00 };
        BackwardDecorator bd = new BackwardDecorator(source(data), data.length);

        assertThatThrownBy(bd::getBitsConsumed)
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Bitstream end mark not present");
    }

    public void shouldNotMoveCursorWhenCountingConsumedBits() throws IOException {
        byte[] data = { 0x11, 0x22, (byte) 0x80 };
        BackwardDecorator bd = new BackwardDecorator(source(data), data.length);

        assertThat(bd.getBitsConsumed()).isEqualTo(41);
        assertThat(bd.getOffs()).isEqualTo(data.length - 1);
        assertThat(bd.getByte()).isEqualTo(0x80);
        assertThat(bd.getBitsConsumed()).isEqualTo(41);
    }

    private static int bitsConsumed(int length, int lastByte) throws IOException {
        byte[] data = new byte[length];
        data[length - 1] = (byte) lastByte;
        return new BackwardDecorator(source(data), length).getBitsConsumed();
    }

    private static ByteArrayRandomAccess source(byte[] data) {
        return new ByteArrayRandomAccess(data, 0, data.length);
    }

}
