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
package ru.olegcherednik.zip4jvm.io.in;

import ru.olegcherednik.zip4jvm.io.in.file.random.RandomAccessDataInput;

import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/**
 * {@link DataInput} to {@link InputStream} adapter.
 *
 * @author Oleg Cherednik
 * @since 28.10.2026
 */
@RequiredArgsConstructor
public class DataInputToInputStreamAdapter extends InputStream {

    private static final String MARKER = "DataInputToInputStreamDecorator_" + UUID.randomUUID();

    private final DataInput in;

    // ---------- InputStream ----------

    @Override
    public int read() throws IOException {
        return in.readByte();
    }

    @Override
    public int available() throws IOException {
        return (int) in.available();
    }

    @Override
    public boolean markSupported() {
        return in instanceof RandomAccessDataInput;
    }

    @Override
    public void mark(int readLimit) {
        if (markSupported())
            in.mark(MARKER);
        else
            super.mark(readLimit);
    }

    @Override
    public void reset() throws IOException {
        if (markSupported())
            ((RandomAccessDataInput) in).seek(MARKER);
        else
            super.reset();
    }

    // ---------- AutoCloseable ----------

    @Override
    public void close() throws IOException {
        in.close();
    }

}
