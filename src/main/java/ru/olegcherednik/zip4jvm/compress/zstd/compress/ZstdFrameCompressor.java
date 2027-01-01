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
import ru.olegcherednik.zip4jvm.compress.zstd.Out;
import ru.olegcherednik.zip4jvm.compress.zstd.io.ByteArrayRandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.io.SlideWindowByteArrayRandomAccess;
import ru.olegcherednik.zip4jvm.compress.zstd.io.XXHash64In;
import ru.olegcherednik.zip4jvm.compress.zstd.model.BlockHeader;
import ru.olegcherednik.zip4jvm.compress.zstd.model.FrameHeader;
import ru.olegcherednik.zip4jvm.compress.zstd.seq.SequenceEncoder;

import java.io.IOException;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAGIC_NUMBER;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MIN_BLOCK_SIZE;

public class ZstdFrameCompressor {

    private final XXHash64In in;
    private final int compressionLevel;

    public ZstdFrameCompressor(In in, int compressionLevel) {
        this.in = new XXHash64In(in);
        this.compressionLevel = compressionLevel;
    }

    public void compress(Out out) throws IOException {
        int contentSize = in.available();
        CompressionParameters parameters = CompressionParameters.compute(compressionLevel, contentSize);

        writeMagic(out);
        FrameHeader frameHeader = writeFrameHeader(out, parameters, contentSize);
        compressFrame(out, parameters, contentSize);

        if (frameHeader.isHasChecksum())
            writeChecksum(out, in.getChecksum(), frameHeader);
    }

    @SuppressWarnings("PMD.CloseResource")
    private void compressFrame(Out out, CompressionParameters parameters, int contentSize) throws IOException {
        int remaining = contentSize;

        CompressionContext context = new CompressionContext(parameters, contentSize);
        BlockHeader blockHeader = new BlockHeader();
        // a block is compressed into this buffer first; it is copied to out only when the block is really compressed
        ByteArrayRandomAccess rao = new ByteArrayRandomAccess(parameters.getBlockSize());
        SlideWindowByteArrayRandomAccess rai = new SlideWindowByteArrayRandomAccess(parameters.getWindowSize(),
                                                                                    parameters.getBlockSize());
        while (remaining > 0) {
            int delta = rai.slide();
            if (delta > 0)
                context.blockCompressionState.rebase(delta);

            int read = rai.fill(in, Math.min(parameters.getBlockSize(), remaining));
            if (read <= 0)
                break;

            blockHeader.setLastBlock(read >= remaining);
            rao.reset();
            rao.setLimit(read);

            // matching moves offs through the window; the block still starts where fill left it
            int blockStart = rai.getOffs();
            boolean success = compressBlock(rao, context, rai);
            rai.setOffs(blockStart);

            if (success) {
                blockHeader.setBlockType(BlockHeader.BlockType.COMPRESSED_BLOCK);
                blockHeader.setBlockSize(rao.getOffs());
            } else {
                blockHeader.setBlockType(BlockHeader.BlockType.RAW_BLOCK);
                blockHeader.setBlockSize(read);
            }

            blockHeader.encode(out);

            if (success)
                out.copyMemory(rao.getOutForCopy());
            else
                out.copyMemory(rai, read);

            remaining -= read;
        }
    }

    private static void writeMagic(Out out) {
        out.writeDword(MAGIC_NUMBER);
    }

    private static FrameHeader writeFrameHeader(Out out, CompressionParameters parameters, int contentSize) {
        FrameHeader frameHeader = FrameHeader.createWith(parameters.getWindowSize(), contentSize);
        frameHeader.encode(out);
        return frameHeader;
    }

    private static void writeChecksum(Out out, long checksum, FrameHeader frameHeader) {
        if (frameHeader.isHasChecksum())
            out.writeDword((int) checksum);
    }

    private static boolean compressBlock(RandomAccess out, CompressionContext context, RandomAccess in)
            throws IOException {
        // block length, not the absolute start. The first block starts at offs 0 inside the window.
        int inputSize = in.available();

        if (inputSize < MIN_BLOCK_SIZE + BlockHeader.HEADER_SIZE + 1)
            //  don't even attempt compression below a certain input size
            return false;

        final int offs = out.getOffs();

        context.blockCompressionState.enforceMaxDistance(in.getLimit() - context.parameters.getWindowSize());
        context.sequenceStore.reset();

        int lastLiteralsSize = context.parameters.getStrategy().compressBlock(in, context);
        int lastLiteralsAddress = in.getLimit() - lastLiteralsSize;

        // append [lastLiteralsAddress .. lastLiteralsSize] to sequenceStore literals buffer
        context.sequenceStore.appendLiterals(in, lastLiteralsAddress, lastLiteralsSize);

        // convert length/offsets into codes
        context.sequenceStore.generateCodes();

        boolean success = EncodeLiterals.encodeLiterals(out, context);

        if (!success)
            return false;

        success = SequenceEncoder.compressSequences(out, context);

        if (!success)
            return false; // sequences section does not fit into the output

        // Check compressibility. in offs has moved while matching, so use the block length captured above.
        int maxCompressedSize = inputSize - context.calculateMinimumGain(inputSize);

        if (out.getOffs() - offs > maxCompressedSize)
            return false; // not compressed

        // confirm repeated offsets and entropy tables
        context.commit();
        return true;
    }

}
