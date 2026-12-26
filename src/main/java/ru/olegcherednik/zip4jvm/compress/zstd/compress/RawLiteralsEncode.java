package ru.olegcherednik.zip4jvm.compress.zstd.compress;

import ru.olegcherednik.zip4jvm.compress.zstd.Out;
import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.model.LiteralsSectionHeader;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 13.11.2026
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class RawLiteralsEncode {

    public static void encode(Out out, RandomAccess in) throws IOException {
        LiteralsSectionHeader.RawRle header = LiteralsSectionHeader.createForRaw();
        header.withRegeneratedSize(in.available());

        if (header.getHeaderSize() + header.getRegeneratedSize() <= out.available()) {
            header.encode(out);
            out.copyMemory(in);
        }
    }

}
