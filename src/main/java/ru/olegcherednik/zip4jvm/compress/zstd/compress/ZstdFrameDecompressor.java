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

import ru.olegcherednik.zip4jvm.compress.zstd.In;
import ru.olegcherednik.zip4jvm.compress.zstd.huffman.HuffmanDecompressor;
import ru.olegcherednik.zip4jvm.compress.zstd.huffman.Table;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BackwardIn;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BitBackwardWindow;
import ru.olegcherednik.zip4jvm.compress.zstd.io.BoundInDecorator;
import ru.olegcherednik.zip4jvm.compress.zstd.io.ByteArrayRandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.model.BlockHeader;
import ru.olegcherednik.zip4jvm.compress.zstd.model.FrameHeader;
import ru.olegcherednik.zip4jvm.compress.zstd.model.LiteralsSectionHeader;
import ru.olegcherednik.zip4jvm.compress.zstd.model.SlideWindow;
import ru.olegcherednik.zip4jvm.compress.zstd.seq.SequenceHeader;

import lombok.RequiredArgsConstructor;
import org.apache.commons.io.IOUtils;

import java.io.IOException;
import java.util.Arrays;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.LITERALS_LENGTH_BITS;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAGIC_NUMBER;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MATCH_LENGTH_BITS;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAX_BLOCK_SIZE;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.SIZE_OF_QWORD;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Util.verify;

@RequiredArgsConstructor
public class ZstdFrameDecompressor implements AutoCloseable {

    private static final int V07_MAGIC_NUMBER = 0xFD2FB527;
    private static final String INPUT_CORRUPTED = "Input is corrupted";

    private static final int[] LITERALS_LENGTH_BASE = {
            0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15,
            16, 18, 20, 22, 24, 28, 32, 40, 48, 64, 0x80, 0x100, 0x200, 0x400, 0x800, 0x1000,
            0x2000, 0x4000, 0x8000, 0x10000 };

    private static final int[] MATCH_LENGTH_BASE = {
            3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18,
            19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34,
            35, 37, 39, 41, 43, 47, 51, 59, 67, 83, 99, 0x83, 0x103, 0x203, 0x403, 0x803,
            0x1003, 0x2003, 0x4003, 0x8003, 0x10003 };

    private static final int[] OFFSET_CODES_BASE = {
            0, 1, 1, 5, 0xD, 0x1D, 0x3D, 0x7D,
            0xFD, 0x1FD, 0x3FD, 0x7FD, 0xFFD, 0x1FFD, 0x3FFD, 0x7FFD,
            0xFFFD, 0x1FFFD, 0x3FFFD, 0x7FFFD, 0xFFFFD, 0x1FFFFD, 0x3FFFFD, 0x7FFFFD,
            0xFFFFFD, 0x1FFFFFD, 0x3FFFFFD, 0x7FFFFFD, 0xFFFFFFD };

    public static final Table DEFAULT_LITERALS_LENGTH_TABLE = new Table(
            6,
            new int[] {
                    0, 16, 32, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 32, 0, 0, 0, 0, 32, 0, 0, 32, 0, 32, 0, 32, 0,
                    0, 32, 0, 32, 0, 32, 0, 0, 16, 32, 0, 0, 48, 16, 32, 32, 32,
                    32, 32, 32, 32, 32, 0, 32, 32, 32, 32, 32, 32, 0, 0, 0, 0 },
            new byte[] {
                    0, 0, 1, 3, 4, 6, 7, 9, 10, 12, 14, 16, 18, 19, 21, 22, 24, 25, 26, 27, 29, 31, 0, 1, 2, 4, 5, 7, 8,
                    10, 11, 13, 16, 17, 19, 20, 22, 23, 25, 25, 26, 28, 30, 0,
                    1, 2, 3, 5, 6, 8, 9, 11, 12, 15, 17, 18, 20, 21, 23, 24, 35, 34, 33, 32 },
            new byte[] {
                    4, 4, 5, 5, 5, 5, 5, 5, 5, 5, 6, 5, 5, 5, 5, 5, 5, 5, 5, 6, 6, 6, 4, 4, 5, 5, 5, 5, 5, 5, 5, 6, 5,
                    5, 5, 5, 5, 5, 4, 4, 5, 6, 6, 4, 4, 5, 5, 5, 5, 5, 5, 5, 5,
                    6, 5, 5, 5, 5, 5, 5, 6, 6, 6, 6 });

    public static final Table DEFAULT_OFFSET_CODES_TABLE = new Table(
            5,
            new int[] { 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 16, 0, 0, 0, 0, 16, 0, 0, 0, 16, 0, 0, 0, 0, 0, 0,
                    0 },
            new byte[] { 0, 6, 9, 15, 21, 3, 7, 12, 18, 23, 5, 8, 14, 20, 2, 7, 11, 17, 22, 4, 8, 13, 19, 1, 6, 10, 16,
                    28, 27, 26, 25, 24 },
            new byte[] { 5, 4, 5, 5, 5, 5, 4, 5, 5, 5, 5, 4, 5, 5, 5, 4, 5, 5, 5, 5, 4, 5, 5, 5, 4, 5, 5, 5, 5, 5, 5,
                    5 });

    public static final Table DEFAULT_MATCH_LENGTH_TABLE = new Table(
            6,
            new int[] {
                    0, 0, 32, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 16, 0, 32, 0, 32, 0, 0, 0, 0, 0,
                    0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 32, 48, 16, 32, 32, 32, 32,
                    0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0 },
            new byte[] {
                    0, 1, 2, 3, 5, 6, 8, 10, 13, 16, 19, 22, 25, 28, 31, 33, 35, 37, 39, 41, 43, 45, 1, 2, 3, 4, 6, 7,
                    9, 12, 15, 18, 21, 24, 27, 30, 32, 34, 36, 38, 40, 42, 44, 1,
                    1, 2, 4, 5, 7, 8, 11, 14, 17, 20, 23, 26, 29, 52, 51, 50, 49, 48, 47, 46 },
            new byte[] {
                    6, 4, 5, 5, 5, 5, 5, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 4, 4, 5, 5, 5, 5, 6, 6, 6, 6, 6,
                    6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 4, 4, 4, 5, 5, 5, 5, 6, 6, 6,
                    6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6 });

    // extra space to allow for long-at-a-time copy
    private final byte[] literals = new byte[MAX_BLOCK_SIZE + SIZE_OF_QWORD];

    // current buffer containing literals
    private byte[] literalsBase;
    private int literalsLimit;

    private final int[] prevOffs = new int[3];
    private final TableSet ts = TableSet.createEmpty();
    private final TableSet curTs = TableSet.createNull();

    private final In in;
    private final HuffmanDecompressor huffmanDecompressor = new HuffmanDecompressor();

    private boolean eof;
    private boolean doInitFrame = true;
    private FrameHeader frameHeader;
    private final XXHash64 checksum = new XXHash64();

    public int readNextDataBlock(SlideWindow slideWindow) throws IOException {
        if (eof || in.available() <= 0) {
            eof = true;
            return IOUtils.EOF;
        }

        if (doInitFrame)
            initFrame(slideWindow);

        slideWindow.slide();
        slideWindow.markBlockStart();
        BlockHeader blockHeader = decodeDataBlock(slideWindow);
        int decodedSize = slideWindow.getDecodedSize();

        checksum.update(slideWindow.getBuf(), slideWindow.getBlockStart(), decodedSize);

        if (blockHeader.isLastBlock()) {
            if (frameHeader.isHasChecksum()) {
                int expected = (int) in.readDword();
                int actual = (int) checksum.getValue();

                if (expected != actual) {
                    throw new RuntimeException(String.format("Bad checksum. Expected: %s, actual: %s",
                                                             Integer.toHexString(expected),
                                                             Integer.toHexString(actual)));
                }
            }

            // the next frame (if any) starts right after the last block (and the optional checksum)
            doInitFrame = true;
        }

        return decodedSize;
    }

    private void initFrame(SlideWindow slideWindow) {
        reset();

        /*
         * Magic_Number
         * Frame_Header
         * Data_Block
         * [More data blocks]
         * [Content_Checksum]
         */
        verifyMagic();
        frameHeader = FrameHeader.decode(in);
        slideWindow.init(frameHeader.getWindowSize(), frameHeader.getFrameContentSize());
        doInitFrame = false;
    }

    private BlockHeader decodeDataBlock(SlideWindow slideWindow) throws IOException {
        /*
         * Block_Header (3 bytes)
         * Block_Content (n bytes)
         */
        BlockHeader blockHeader = BlockHeader.decode(in);

        if (blockHeader.isRawBlock())
            // this is an uncompressed block. Block_Content contains Block_Size bytes
            decodeRawBlock(blockHeader.getBlockSize(), slideWindow);
        else if (blockHeader.isRleBlock())
            /*
             * this is a single byte, repeated Block_Size times. Block_Content
             * consists of a single byte. On the decompression side, this byte
             * must be repeated Block_Size times
             */
            decodeRleBlock(blockHeader.getBlockSize(), slideWindow);
        else if (blockHeader.isCompressedBlock())
            /*
             * this is a Zstandard compressed block, explained later on.
             * Block_Size is the length of Block_Content, the compressed data.
             * The decompressed size is not known, but its maximum possible
             * value is guaranteed
             */
            decodeCompressedBlock(blockHeader.getBlockSize(), slideWindow);
        else
            throw new RuntimeException("Invalid block type");

        return blockHeader;
    }

    private void reset() {
        prevOffs[0] = 1;
        prevOffs[1] = 4;
        prevOffs[2] = 8;

        curTs.reset();

        // frames are independent: a treeless literals block cannot reuse a Huffman table of the previous frame
        huffmanDecompressor.reset();

        checksum.reset();
    }

    private void decodeRawBlock(int blockSize, SlideWindow slideWindow) throws IOException {
        int pos = slideWindow.getPos();
        verify(pos + blockSize <= slideWindow.getBlockOutputLimit(), INPUT_CORRUPTED);

        // empty block (e.g. empty frame): read() returns EOF for zero length
        if (blockSize == 0)
            return;

        int nowRead = in.read(slideWindow.getBuf(), pos, blockSize);
        verify(nowRead == blockSize, INPUT_CORRUPTED);
        slideWindow.incPos(blockSize);
    }

    private void decodeRleBlock(int blockSize, SlideWindow slideWindow) {
        int pos = slideWindow.getPos();
        verify(pos + blockSize <= slideWindow.getBlockOutputLimit(), INPUT_CORRUPTED);
        Arrays.fill(slideWindow.getBuf(), pos, pos + blockSize, (byte) in.readByte());
        slideWindow.incPos(blockSize);
    }

    private void decodeCompressedBlock(int blockSize, SlideWindow slideWindow) throws IOException {
        // Block_Size of a compressed block is the size of its compressed content, it cannot exceed Block_Maximum_Size
        // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.2.3
        verify(blockSize <= slideWindow.getBlockMaxSize(), "Compressed block is too big");

        long inputLimit = in.getPos() + blockSize;

        // decode literals
        LiteralsSectionHeader header = LiteralsSectionHeader.decode(in);

        if (header.isRawBlock())
            decodeRawLiteralsBlock(header);
        else if (header.isRleBlock())
            decodeRleLiteralsBlock(header);
        else {
            if (header.isTreelessBlock())
                verify(huffmanDecompressor.isLoaded(), "Dictionary is corrupted");

            decodeCompressedLiteralsBlock((LiteralsSectionHeader.CompressedTreeless) header);
        }

        decompressSequences(inputLimit, slideWindow);
    }

    /**
     * Decodes the Sequences_Section of a compressed block and executes every sequence, i.e. combines the literals
     * (already decoded into {@link #literalsBase}) with the match copies into {@code slideWindow} starting from its
     * current position.
     * <pre>
     *     Sequences_Section_Header
     *         [Literals_Length_Table]
     *         [Offset_Table]
     *         [Match_Length_Table]
     *         bitStream
     * </pre>
     * Before the call {@code in} must point to the first byte of the Sequences_Section and its input limit must be
     * set to the end of the block (Sequences_Section_Size = Block_Size - Literals_Section_Header -
     * Literals_Section_Content).
     *
     * @see <a href="https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2">RFC 8878, 3.1.1.3.2.
     *         Sequences_Section</a>
     * @see <a href="https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.4">RFC 8878, 3.1.1.4. Sequence
     *         Execution</a>
     */
    @SuppressWarnings({
            "checkstyle:VariableDeclarationUsageDistance",
            "checkstyle:MethodLength",
            "PMD.CognitiveComplexity",
            "PMD.AvoidLiteralsInIfCondition",
            "PMD.VariableDeclarationUsageDistance" })
    private void decompressSequences(long inputLimit, SlideWindow slideWindow) throws IOException {
        final int outputLimit = slideWindow.getBlockOutputLimit();
        final byte[] windowBuf = slideWindow.getBuf();

        int curOutOffs = slideWindow.getPos();
        // current read position in the decoded literals (Literals_Section content)
        int literalsAddress = 0;

        SequenceHeader sequenceHeader = SequenceHeader.decode(in);

        if (sequenceHeader.getSequenceCount() != 0) {
            // optional FSE tables follow the header in exactly this order:
            // Literals_Length_Table, Offset_Table, Match_Length_Table
            // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2
            // Predefined_Mode uses default distributions:
            // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.2
            // FSE_Compressed_Mode reads the distribution table:
            // https://www.rfc-editor.org/rfc/rfc8878.html#section-4.1.1

            sequenceHeader.getLiteralsLengthCompressionMode().getTableCompute(in, inputLimit)
                          .computeLiteralsTable(ts, curTs);
            sequenceHeader.getOffsetCompressionMode().getTableCompute(in, inputLimit)
                          .computeOffsetsTable(ts, curTs);
            sequenceHeader.getMatchLengthCompressionMode().getTableCompute(in, inputLimit)
                          .computeMatchLengthTable(ts, curTs);

            // bitStream: it is read backward, i.e. from the last byte of the block towards the tables. The last byte
            // contains the padding: up to 7 zero bits followed by a single 1 bit that must be skipped.
            // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.2
            // https://www.rfc-editor.org/rfc/rfc8878.html#section-4.1
            BackwardIn bi = new BackwardIn(BoundInDecorator.create(in, (int) (inputLimit - in.getPos())));
            BitBackwardWindow bbw = new BitBackwardWindow(bi);
            verify(bbw.readBitsAsInt(1) == 1, "SequenceREader stream highest bit should be 1");

            // initial FSE states, each uses Accuracy_Log bits of its table, in order:
            // Literals_Length_State, Offset_State, Match_Length_State
            // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.2
            int literalsLengthState = bbw.readBitsAsInt(curTs.literalsLength.logSize);
            int offsetCodesState = bbw.readBitsAsInt(curTs.offsetCodes.logSize);
            int matchLengthState = bbw.readBitsAsInt(curTs.matchLength.logSize);
            int sequenceCount = sequenceHeader.getSequenceCount();

            // sequences are decoded in order from first to last, Number_of_Sequences times
            // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.2
            while (sequenceCount > 0) {
                sequenceCount--;

                // current FSE states give the codes (symbols) of the sequence
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.1

                // Number_of_Bits for the code (Table 16, Table 17)
                int literalsLengthCode = curTs.literalsLength.symbol[literalsLengthState];
                int literalsLengthBits = LITERALS_LENGTH_BITS[literalsLengthCode];

                int matchLengthCode = curTs.matchLength.symbol[matchLengthState];
                int matchLengthBits = MATCH_LENGTH_BITS[matchLengthCode];


                // additional bits are read in order: Offset, Match_Length, Literals_Length
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.2

                // Offset: offsetCode is also the number of additional bits
                //   Offset_Value = (1 << offsetCode) + readNBits(offsetCode)
                //   if (Offset_Value > 3) Offset = Offset_Value - 3
                // OFFSET_CODES_BASE[offsetCode] already includes '-3' for offsetCode >= 2, so 'offset' is the real
                // offset for them. For offsetCode 0 and 1 (Offset_Value 1..3 - repeat codes) 'offset' is
                // Offset_Value - 1, i.e. the index of Repeated_Offset: 0, 1 or 2.
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.1
                int offsetCode = curTs.offsetCodes.symbol[offsetCodesState];
                int offset = OFFSET_CODES_BASE[offsetCode];
                if (offsetCode > 0) {
                    offset += bbw.readBitsAsInt(offsetCode);
                }

                // Repeat Offsets; prevOffs = {Repeated_Offset1, Repeated_Offset2, Repeated_Offset3}
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.5
                if (offsetCode <= 1) {
                    // literals_length == 0 (Literals_Length_Code 0 is the only code for length 0): repeated offsets
                    // are shifted by 1: 1 -> Repeated_Offset2, 2 -> Repeated_Offset3, 3 -> Repeated_Offset1 - 1
                    if (literalsLengthCode == 0) {
                        offset++;
                    }

                    if (offset != 0) {
                        int temp = offset == 3 ? prevOffs[0] - 1 : prevOffs[offset];

                        // offset 0 is invalid (corrupted data); the same guard as in the reference implementation
                        if (temp == 0)
                            temp = 1;

                        // update the offset history:
                        // offset == 1 (Repeated_Offset2): swap Repeated_Offset1 and Repeated_Offset2
                        // offset == 2 (Repeated_Offset3): rotate, i.e. Repeated_Offset3 becomes the first one
                        // offset == 3 (Repeated_Offset1 - 1): not a repeat offset; shift all back and push new value
                        if (offset != 1)
                            prevOffs[2] = prevOffs[1];

                        prevOffs[1] = prevOffs[0];
                        prevOffs[0] = temp;

                        offset = temp;
                    } else {
                        // Repeated_Offset1 is used; the offset history does not change
                        offset = prevOffs[0];
                    }
                } else {
                    // Offset_Value > 3 is not a repeat offset: Repeated_Offsets are shifted back one and
                    // Repeated_Offset1 takes the value of the offset that was just used
                    prevOffs[2] = prevOffs[1];
                    prevOffs[1] = prevOffs[0];
                    prevOffs[0] = offset;
                }

                // Match_Length = Baseline + readNBits(Number_of_Bits); codes 0-31 have no additional bits (Table 17)
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.1
                int matchLength = MATCH_LENGTH_BASE[matchLengthCode];
                if (matchLengthCode > 31) {
                    matchLength += bbw.readBitsAsInt(matchLengthBits);
                }

                // Literals_Length = Baseline + readNBits(Number_of_Bits); codes 0-15 have no additional bits (Table 16)
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.1
                int literalsLength = LITERALS_LENGTH_BASE[literalsLengthCode];
                if (literalsLengthCode > 15) {
                    literalsLength += bbw.readBitsAsInt(literalsLengthBits);
                }

                // update FSE states in order: Literals_Length_State, Match_Length_State, Offset_State
                // newState = Baseline (newStates[state]) + readNBits(Number_of_Bits)
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2.1.2
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-4.1
                // NOTE: the spec does it only if it is not the last sequence; here states are updated always (values
                // are not used after the last sequence), and it is not verified that the bitstream is fully consumed
                int numberOfBits;


                numberOfBits = curTs.literalsLength.numberOfBits[literalsLengthState];
                literalsLengthState = curTs.literalsLength.newState[literalsLengthState]
                        + bbw.readBitsAsInt(numberOfBits); // <= 9 bits

                numberOfBits = curTs.matchLength.numberOfBits[matchLengthState];
                matchLengthState = curTs.matchLength.newState[matchLengthState]
                        + bbw.readBitsAsInt(numberOfBits); // <= 9 bits

                numberOfBits = curTs.offsetCodes.numberOfBits[offsetCodesState];
                offsetCodesState = curTs.offsetCodes.newState[offsetCodesState]
                        + bbw.readBitsAsInt(numberOfBits); // <= 8 bits

                // Sequence Execution: (literals_length, offset, match_length)
                // 1. copy literals_length bytes from the decoded literals to the output
                // 2. copy match_length bytes from 'offset' bytes back (counted from the position after literals);
                //    the source may overlap the destination when offset < match_length
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.4
                final int literalOutputLimit = curOutOffs + literalsLength;
                final int matchOutputLimit = literalOutputLimit + matchLength;

                int literalEnd = literalsAddress + literalsLength;
                verify(literalEnd <= literalsLimit, INPUT_CORRUPTED);
                verify(matchOutputLimit <= outputLimit, INPUT_CORRUPTED);

                // NOTE: offset is checked only against the start of the window, i.e. the oldest kept byte; it could
                // be a bit more than Window_Size until the window is slid
                // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.1.1
                int matchAddress = literalOutputLimit - offset;
                verify(offset > 0 && matchAddress >= 0, INPUT_CORRUPTED);

                System.arraycopy(literalsBase, literalsAddress, windowBuf, curOutOffs, literalsLength);
                slideWindow.copyMatch(matchAddress, literalOutputLimit, matchLength);

                curOutOffs = matchOutputLimit;
                literalsAddress = literalEnd;
            }
        }

        // when all sequences are decoded, the literals left in the Literals_Section are added at the end of the block
        // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.3.2
        // https://www.rfc-editor.org/rfc/rfc8878.html#section-3.1.1.4
        int lastLiteralsLength = literalsLimit - literalsAddress;
        verify(curOutOffs + lastLiteralsLength <= outputLimit, INPUT_CORRUPTED);
        System.arraycopy(literalsBase, literalsAddress, windowBuf, curOutOffs, lastLiteralsLength);
        slideWindow.setPos(curOutOffs + lastLiteralsLength);
    }

    // ---------- Closeable ----------

    @Override
    public void close() throws IOException {
        in.close();
    }

    @SuppressWarnings({ "checkstyle:VariableDeclarationUsageDistance", "PMD.CloseResource" })
    private void decodeCompressedLiteralsBlock(LiteralsSectionHeader.CompressedTreeless header) throws IOException {
        assert header.isCompressedBlock() || header.isTreelessBlock();

        long inputLimit = in.getPos() + header.getCompressedSize();

        // 3.1.1.3.1.5. Huffman_Tree_Description
        if (!header.isTreelessBlock()) {
            huffmanDecompressor.reset();
            huffmanDecompressor.readTable(in);
        }

        literalsBase = literals;
        literalsLimit = header.getRegeneratedSize();

        ByteArrayRandomAccess out = new ByteArrayRandomAccess(literalsBase, 0, literalsLimit);
        In boundIn = BoundInDecorator.create(in, inputLimit - in.getPos());

        if (header.isSingleStream())
            huffmanDecompressor.decodeSingleStream(boundIn, out);
        else
            huffmanDecompressor.decode4Streams(boundIn, out);
    }

    private void decodeRleLiteralsBlock(LiteralsSectionHeader header) {
        byte b = (byte) in.readByte();
        literalsBase = new byte[header.getRegeneratedSize()];
        Arrays.fill(literalsBase, 0, header.getRegeneratedSize(), b);
        literalsLimit = header.getRegeneratedSize();
    }

    private void decodeRawLiteralsBlock(LiteralsSectionHeader header) throws IOException {
        literalsBase = new byte[header.getRegeneratedSize()];
        in.read(literalsBase);
        literalsLimit = header.getRegeneratedSize();
    }

    private void verifyMagic() {
        // readDword is unsigned. Casting to int sign-extends 0xFD2FB528 and it no longer matches MAGIC_NUMBER.
        long magic = in.readDword() & 0xFFFF_FFFFL;

        if (magic != MAGIC_NUMBER) {
            if (magic == (V07_MAGIC_NUMBER & 0xFFFF_FFFFL))
                throw new RuntimeException("Data encoded in unsupported ZSTD v0.7 format");

            throw new RuntimeException("Invalid magic prefix: " + Long.toHexString(magic));
        }
    }

}
