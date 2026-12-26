package ru.olegcherednik.zip4jvm.compress.zstd.compress;

import ru.olegcherednik.zip4jvm.compress.zstd.Out;
import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.model.LiteralsSectionHeader;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * @author Oleg Cherednik
 * @since 12.11.2026
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class RleLiteralsEncode {

    public static void encode(Out out, RandomAccess in) {
        LiteralsSectionHeader.RawRle header = LiteralsSectionHeader.createForRle();
        header.withRegeneratedSize(in.available());

        if (header.getHeaderSize() + 1 <= out.available()) {
            header.encode(out);

            int offs = in.getOffs();
            in.setOffs(0);
            out.writeByte(in.readByte());
            in.setOffs(offs);
        }
    }

}
