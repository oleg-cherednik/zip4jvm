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
package ru.olegcherednik.zip4jvm.compress.zstd.seq;

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import ru.olegcherednik.zip4jvm.compress.zstd.Out;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.mode.FseCompressedTableCompute;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.mode.PredefinedTableCompute;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.mode.RepeatTableCompute;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.mode.RleTableCompute;
import ru.olegcherednik.zip4jvm.compress.zstd.compress.mode.TableCompute;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

import static ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameDecompressor.DEFAULT_LITERALS_LENGTH_TABLE;
import static ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameDecompressor.DEFAULT_MATCH_LENGTH_TABLE;
import static ru.olegcherednik.zip4jvm.compress.zstd.compress.ZstdFrameDecompressor.DEFAULT_OFFSET_CODES_TABLE;

/**
 * see: 3.1.1.3.2.1.
 *
 * @author Oleg Cherednik
 * @since 16.11.2026
 */
@Getter
@Setter
public class SequenceHeader {

    private static final int SEQ_1_BYTE = 127;
    private static final int LONG_NUMBER_OF_SEQUENCES = 0x7F00;

    private int sequenceCount;
    private CompressionMode literalsLengthCompressionMode;
    private CompressionMode offsetCompressionMode;
    private CompressionMode matchLengthCompressionMode;

    @SuppressWarnings("PMD.AvoidLiteralsInIfCondition")
    public static SequenceHeader decode(In in) {
        int b0 = in.readByte();

        SequenceHeader sequenceHeader = new SequenceHeader();
        sequenceHeader.sequenceCount = b0;

        if (b0 != 0) {
            if (b0 == 255)
                sequenceHeader.sequenceCount = in.readWord() + LONG_NUMBER_OF_SEQUENCES;
            else if (b0 > 127)
                sequenceHeader.sequenceCount = ((b0 - 128) << 8) + in.readByte();

            int b = in.readByte();

            sequenceHeader.literalsLengthCompressionMode = CompressionMode.parseId((b & 0xFF) >>> 6);
            sequenceHeader.offsetCompressionMode = CompressionMode.parseId((b >>> 4) & 0b11);
            sequenceHeader.matchLengthCompressionMode = CompressionMode.parseId((b >>> 2) & 0b11);
        }

        return sequenceHeader;
    }

    public void encode(Out out) {
        encodeSequenceCount(out);
        encodeCompressionMode(out);
    }

    private void encodeSequenceCount(Out out) {
        if (sequenceCount <= SEQ_1_BYTE)
            out.writeByte((byte) sequenceCount);
        else if (sequenceCount <= LONG_NUMBER_OF_SEQUENCES) {
            out.writeByte((byte) (sequenceCount >>> 8 | 0x80));
            out.writeByte((byte) sequenceCount);
        } else {
            out.writeByte((byte) 0xFF);
            out.writeWord((short) (sequenceCount - LONG_NUMBER_OF_SEQUENCES));
        }
    }

    private void encodeCompressionMode(Out out) {
        if (literalsLengthCompressionMode != null
                && offsetCompressionMode != null
                && matchLengthCompressionMode != null) {
            out.writeByte((byte) ((literalsLengthCompressionMode.id << 6)
                    | (offsetCompressionMode.id << 4)
                    | (matchLengthCompressionMode.id << 2)));
        }
    }

    public int getHeaderSize() {
        int size = sequenceCount > 0 ? 1 : 0;

        if (sequenceCount <= SEQ_1_BYTE)
            return size + 1;
        if (sequenceCount <= LONG_NUMBER_OF_SEQUENCES)
            return size + 2;

        return size + 3;
    }

    @Getter
    @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
    public enum CompressionMode {
        /**
         * A predefined FSE (see Section 4.1) distribution table is used,
         * as defined in Section 3.1.1.3.2.2. No distribution table will be present.
         */
        PREDEFINED(0) {
            @Override
            public TableCompute getTableCompute(In in, long inputLimit) {
                return new PredefinedTableCompute(DEFAULT_LITERALS_LENGTH_TABLE,
                                                  DEFAULT_OFFSET_CODES_TABLE,
                                                  DEFAULT_MATCH_LENGTH_TABLE);
            }
        },
        /**
         * The table description consists of a single byte, which contains the
         * symbol's value. This symbol will be used for all sequences.
         */
        RLE(1) {
            @Override
            public TableCompute getTableCompute(In in, long inputLimit) {
                return new RleTableCompute(in);
            }
        },
        /**
         * Standard FSE compression. A distribution table will be present.
         * The format of this distribution table is described in Section 4.1.1.
         * Note that the maximum allowed accuracy log for literals length code and
         * match length code tables is 9, and the maximum accuracy log for the
         * offset code table is 8. This mode must not be used when only one symbol
         * is present; RLE_Mode should be used instead (although any other mode
         * will work).
         */
        FSE_COMPRESSED(2) {
            @Override
            public TableCompute getTableCompute(In in, long inputLimit) {
                return new FseCompressedTableCompute(in, inputLimit);
            }
        },
        /**
         * The table used in the previous Compressed_Block with
         * Number_Of_Sequences > 0 will be used again, or if this is the first
         * block, the table in the dictionary will be used. Note that this includes
         * RLE_Mode, so if Repeat_Mode follows RLE_Mode, the same symbol will be
         * repeated. It also includes Predefined_Mode, in which case Repeat_Mode
         * will have the same outcome as Predefined_Mode. No distribution table
         * will be present. If this mode is used without any previous sequence
         * table in the frame (or dictionary; see Section 5) to repeat, this
         * should be treated as corruption.
         */
        REPEAT(3) {
            @Override
            public TableCompute getTableCompute(In in, long inputLimit) {
                return new RepeatTableCompute();
            }
        };

        private final int id;

        public static CompressionMode parseId(int id) {
            for (CompressionMode compressionMode : values())
                if (compressionMode.id == id)
                    return compressionMode;

            throw new EnumConstantNotPresentException(CompressionMode.class, String.valueOf(id));
        }

        public abstract TableCompute getTableCompute(In in, long inputLimit);

    }

}
