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

package ru.olegcherednik.zip4jvm.compress.zstd;

import ru.olegcherednik.zip4jvm.compress.zstd.io.RandomAccess;

import java.io.DataOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * @author Oleg Cherednik
 * @since 01.01.2027
 */
@SuppressWarnings({ "PMD.UnusedLocalVariable", "PMD.UnusedAssignment" })
public class OutputStreamToOutAdapter extends FilterOutputStream implements Out {

    public OutputStreamToOutAdapter(OutputStream out) {
        super(new DataOutputStream(out));
    }

    // ---------- Out ----------

    @Override
    public int available() {
        return 0;
    }

    @Override
    public int getLimit() {
        return 0;
    }

    @Override
    public int getOffs() {
        return 0;
    }

    @Override
    public void writeByte(int x) {
        int a = 0;
        a++;
    }

    @Override
    public void writeWord(int x) {
        int a = 0;
        a++;
    }

    @Override
    public void writeDword(long x) {
        int a = 0;
        a++;
    }

    @Override
    public void copyMemory(RandomAccess rao, int size) throws IOException {
        int a = 0;
        a++;
    }
}
