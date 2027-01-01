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
import ru.olegcherednik.zip4jvm.compress.zstd.io.SlideWindowByteArrayRandomAccessNew;
import ru.olegcherednik.zip4jvm.compress.zstd.io.XXHash64In;
import ru.olegcherednik.zip4jvm.compress.zstd.model.BlockHeader;
import ru.olegcherednik.zip4jvm.compress.zstd.model.FrameHeader;
import ru.olegcherednik.zip4jvm.compress.zstd.seq.SequenceEncoder;

import lombok.Getter;
import org.apache.commons.io.IOUtils;

import java.io.IOException;

import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MAGIC_NUMBER;
import static ru.olegcherednik.zip4jvm.compress.zstd.model.Constants.MIN_BLOCK_SIZE;

public class ZstdFrameCompressorNew implements AutoCloseable {

    private final Out out;
    @Getter
    private final CompressionParameters parameters;
    private final FrameHeader frameHeader;
    private final CompressionContext context;
    // a block is compressed into this buffer first; it is copied to out only when the block is really compressed
    private final ByteArrayRandomAccess rao;
    private final SlideWindowByteArrayRandomAccessNew rai;
    private boolean doInitFrame = true;

    public ZstdFrameCompressorNew(Out out,
                                  CompressionParameters parameters,
                                  SlideWindowByteArrayRandomAccessNew rai,
                                  CompressionContext context,
                                  long uncompressedSize) {
        this.out = out;
        this.parameters = parameters;
        this.rai = rai;
        this.context = context;
        frameHeader = FrameHeader.createWith(parameters.getWindowSize(), uncompressedSize);
        rao = new ByteArrayRandomAccess(parameters.getBlockSize());
    }

    public void close(XXHash64In in) {
        if (frameHeader.isHasChecksum())
            writeChecksum(in.getChecksum(), frameHeader);
    }

    private void writeMagic() {
        out.writeDword(MAGIC_NUMBER);
    }

    private void writeFrameHeader(FrameHeader frameHeader) {
        frameHeader.encode(out);
    }

    public void compress(In in) throws IOException {
        compressFrame(in);
    }

    private void compressFrame(In in) throws IOException {
        while (in.available() > 0) {
            if (in.available() >= parameters.getBlockSize()) {
                int nowRead = writeNextDataBlock(in);

                if (nowRead == IOUtils.EOF)
                    break;
            } else {
                writeTail(in);
                break;
            }
        }
    }

    private int writeNextDataBlock(In in) throws IOException {
        return writeNextDataBlock(in, parameters.getBlockSize(), false);
    }

    private int writeTail(In in) throws IOException {
        return writeNextDataBlock(in, in.available(), true);
    }

    private int writeNextDataBlock(In in, int want, boolean lastBlock) throws IOException {
        if (doInitFrame) {
            writeMagic();
            writeFrameHeader(frameHeader);
            doInitFrame = false;
        }

        int delta = rai.slide();
        if (delta > 0)
            context.blockCompressionState.rebase(delta);

        int read = rai.fill(in, want);

        if (read <= 0)
            return IOUtils.EOF;

        writeNext(read, lastBlock);

        return read;
    }

    private void writeNext(int size, boolean lastBlock) throws IOException {
        BlockHeader blockHeader = new BlockHeader();
        blockHeader.setLastBlock(lastBlock);
        rao.reset();
        rao.setLimit(size);

        // matching moves offs through the window; the block still starts where fill left it
        int blockStart = rai.getOffs();
        boolean success = compressBlock(rao, context, rai);
        rai.setOffs(blockStart);

        if (success) {
            blockHeader.setBlockType(BlockHeader.BlockType.COMPRESSED_BLOCK);
            blockHeader.setBlockSize(rao.getOffs());
        } else {
            blockHeader.setBlockType(BlockHeader.BlockType.RAW_BLOCK);
            blockHeader.setBlockSize(size);
        }

        blockHeader.encode(out);

        if (success)
            out.copyMemory(rao.getOutForCopy());
        else
            out.copyMemory(rai, size);
    }

    private void writeChecksum(long checksum, FrameHeader frameHeader) {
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

    // ---------- Closeable ----------

    @Override
    public void close() throws Exception {

    }
}
