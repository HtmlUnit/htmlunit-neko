/*
 * Copyright (c) 2017-2026 Ronald Brill
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.htmlunit.cyberneko.io;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.Objects;

/**
 * Lightweight, unsynchronized {@link Reader} for ISO-8859-1 and Windows-1252 byte streams.
 */
public final class FastSingleByteReader extends Reader {

    private static final int BUFFER_SIZE = 2048;

    /** Mapping for Windows-1252 bytes 0x80..0xFF, initialized from the JDK charset. */
    private static final char[] WINDOWS_1252_HIGH = buildHighMap("Windows-1252");

    private final InputStream in_;
    private final char[] highMap_;
    private final byte[] bbuf_ = new byte[BUFFER_SIZE];
    private int bpos_;
    private int blen_;
    private boolean eof_;

    /**
     * Creates a reader for the given byte stream.
     *
     * @param in      the underlying byte stream
     * @param highMap optional 128-entry mapping for bytes 0x80..0xFF, or {@code null} for ISO-8859-1
     */
    private FastSingleByteReader(final InputStream in, final char[] highMap) {
        in_ = in;
        highMap_ = highMap;
    }

    /**
     * Returns a fast reader if {@code javaEncoding} is UTF-8, Windows-1252, or ISO-8859-1;
     * otherwise returns {@code null}.
     *
     * @param in           the underlying byte stream
     * @param javaEncoding the Java encoding name
     * @return a fast unsynchronized reader, or {@code null} if unsupported
     */
    public static Reader forEncoding(final InputStream in, final String javaEncoding) {
        if (javaEncoding == null) {
            return null;
        }
        if ("UTF-8".equals(javaEncoding) || "UTF8".equals(javaEncoding)) {
            return new FastUtf8Reader(in);
        }
        if ("Cp1252".equals(javaEncoding) || "Windows-1252".equals(javaEncoding)) {
            return new FastSingleByteReader(in, WINDOWS_1252_HIGH);
        }
        if ("ISO8859_1".equals(javaEncoding) || "ISO-8859-1".equals(javaEncoding)
                || "ISO8859-1".equals(javaEncoding)) {
            return new FastSingleByteReader(in, null);
        }
        if ("UTF-8".equalsIgnoreCase(javaEncoding) || "UTF8".equalsIgnoreCase(javaEncoding)) {
            return new FastUtf8Reader(in);
        }
        if ("Windows-1252".equalsIgnoreCase(javaEncoding) || "Cp1252".equalsIgnoreCase(javaEncoding)) {
            return new FastSingleByteReader(in, WINDOWS_1252_HIGH);
        }
        if ("ISO-8859-1".equalsIgnoreCase(javaEncoding)
                || "ISO8859_1".equalsIgnoreCase(javaEncoding)
                || "ISO8859-1".equalsIgnoreCase(javaEncoding)) {
            return new FastSingleByteReader(in, null);
        }
        return null;
    }

    private static char[] buildHighMap(final String charsetName) {
        final byte[] high = new byte[128];
        for (int i = 0; i < 128; i++) {
            high[i] = (byte) (0x80 + i);
        }
        final String decoded = new String(high, Charset.forName(charsetName));
        return decoded.toCharArray();
    }

    @Override
    public int read() throws IOException {
        if (bpos_ == blen_) {
            if (!fill()) {
                return -1;
            }
        }
        final byte b = bbuf_[bpos_++];
        if (b >= 0) {
            return b;
        }
        return highMap_ == null ? (b & 0xFF) : highMap_[b & 0x7F];
    }

    @Override
    public int read(final char[] cbuf, final int off, final int len) throws IOException {
        Objects.checkFromIndexSize(off, len, cbuf.length);
        if (len == 0) {
            return 0;
        }

        if (bpos_ == blen_) {
            if (!fill()) {
                return -1;
            }
        }

        int bp = bpos_;
        final int count = Math.min(len, blen_ - bp);
        final int end = off + count;
        final char[] map = highMap_;
        if (map == null) {
            for (int i = off; i < end; i++) {
                cbuf[i] = (char) (bbuf_[bp++] & 0xFF);
            }
        }
        else {
            for (int i = off; i < end; i++) {
                final byte b = bbuf_[bp++];
                cbuf[i] = b >= 0 ? (char) b : map[b & 0x7F];
            }
        }
        bpos_ = bp;
        return count;
    }

    private boolean fill() throws IOException {
        if (eof_) {
            return false;
        }
        int n;
        do {
            n = in_.read(bbuf_, 0, BUFFER_SIZE);
        }
        while (n == 0);
        if (n == -1) {
            eof_ = true;
            bpos_ = 0;
            blen_ = 0;
            return false;
        }
        bpos_ = 0;
        blen_ = n;
        return true;
    }

    @Override
    public void close() throws IOException {
        in_.close();
    }
}
