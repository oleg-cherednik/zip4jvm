package io.airlift.compress.zstd.compress;

import lombok.Getter;

import java.util.Arrays;

/**
 * @author Oleg Cherednik
 * @since 06.12.2026
 */
class Table {

    private final int[] data;
    @Getter
    private final int bits;

    public Table(int bits) {
        this.bits = bits;
        data = new int[1 << bits];
    }

    public int get(int offs) {
        return data[offs];
    }

    public void set(int offs, int val) {
        data[offs] = val;
    }

    public void reset() {
        Arrays.fill(data, 0);
    }

    public void rebase(int delta) {
        for (int i = 0; i < data.length; i++) {
            int v = data[i];
            data[i] = v >= delta ? v - delta : 0;
        }
    }

}
