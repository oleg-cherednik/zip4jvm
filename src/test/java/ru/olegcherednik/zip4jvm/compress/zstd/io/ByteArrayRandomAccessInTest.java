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
package ru.olegcherednik.zip4jvm.compress.zstd.io;

import org.testng.annotations.Test;

import java.io.IOException;

/**
 * @author Oleg Cherednik
 * @since 21.11.2026
 */
@Test
public class ByteArrayRandomAccessInTest {

    public void foo() throws IOException {
        ByteArrayRandomAccess in = new ByteArrayRandomAccess(250);

        for (int i = 0; i < in.getLimit(); i++)
            in.writeByte(i);

        in.setOffs(0);

        int remaining = in.getLimit();
        SlideWindowByteArrayRandomAccess barai = new SlideWindowByteArrayRandomAccess(10, 5);
        int blockSize = 8;

        while (remaining > 0) {
            int delta = barai.slide();
            System.out.println("delta: " + delta);

            int read = barai.fill(in, Math.min(blockSize, remaining));

            if (read <= 0)
                break;

            remaining -= read;
        }


        int a = 0;
        a++;
    }


}
