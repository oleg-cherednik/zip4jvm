package io.airlift.compress.zstd.io;

/**
 * @author Oleg Cherednik
 * @since 09.12.2026
 */
public interface ByteSupplier {

    byte get(int i);

}
