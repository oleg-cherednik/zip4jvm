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
package ru.olegcherednik.zip4jvm.io.in.file.random;

import ru.olegcherednik.zip4jvm.model.src.SrcZip;

import lombok.Getter;

/**
 * The abstraction of random access regular file (or file). Source file details
 * can be read in the given {@code srcZip}. {@link SrcZip} means data on disc.
 *
 * @author Oleg Cherednik
 * @since 07.10.2026
 */
@Getter
public abstract class SrcZipRandomAccessDataInput extends BaseRandomAccessDataInput {

    protected final SrcZip srcZip;

    protected SrcZipRandomAccessDataInput(SrcZip srcZip) {
        super(srcZip.getSize(), srcZip.getByteOrder());
        this.srcZip = srcZip;
    }

}
