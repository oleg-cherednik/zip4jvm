/*
 * Copyright 2019 Oleg Cherednik (oleg.cherednik@gmail.com)
 *
 * Licensed under The Apache Software License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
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
