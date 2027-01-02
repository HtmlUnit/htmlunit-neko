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
package org.htmlunit.cyberneko;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.util.Locale;
import java.util.Objects;

/**
 * Lock-free, zero-allocation {@link Reader} implementations for the dominant HTML character
 * encodings ({@code UTF-8}, {@code Windows-1252}/{@code Cp1252}, {@code ISO-8859-1},
 * {@code ISO-8859-15}, {@code US-ASCII}, and unmarked {@code UTF-16BE}/{@code UTF-16LE}).
 *
 * <p>Avoids {@link java.io.InputStreamReader}'s per-parse {@code 8 KiB} {@code StreamDecoder}
 * allocation, monitor synchronization on every read chunk, and {@link CharsetDecoder} buffer
 * indirection while matching Unicode Standard Table 3-7 / JDK replacement semantics
 * character-for-character.</p>
 */
final class FastCharsetReaders {

    static final int DEFAULT_BYTE_BUFFER_SIZE = 2048;

    private static final char REPLACEMENT_CHAR = '\uFFFD';
    private static final char[] CP1252_TABLE = buildSingleByteTable("Cp1252");
    private static final char[] ISO_8859_15_TABLE = buildSingleByteTable("ISO-8859-15");

    private FastCharsetReaders() {
        // utility class
    }

    /**
     * Returns a specialized lock-free {@link Reader} for {@code javaEncoding} backed by
     * {@code reusableBuffer}, or {@code null} when the encoding should fall back to
     * {@link java.io.InputStreamReader}.
     */
    static Reader tryCreate(final InputStream in, final String javaEncoding, final byte[] reusableBuffer) {
        if (javaEncoding == null) {
            return null;
        }
        // Fast path exact canonical names without allocating a lowercased String.
        switch (javaEncoding) {
            case "UTF-8":
            case "UTF8":
                return new Utf8Reader(in, reusableBuffer);
            case "Cp1252":
            case "Windows-1252":
            case "windows-1252":
                return new TableSingleByteReader(in, reusableBuffer, CP1252_TABLE);
            case "ISO8859_1":
            case "ISO-8859-1":
            case "ISO8859-1":
            case "iso-8859-1":
                return new Latin1Reader(in, reusableBuffer);
            case "ISO-8859-15":
            case "ISO8859_15":
            case "iso-8859-15":
                return new TableSingleByteReader(in, reusableBuffer, ISO_8859_15_TABLE);
            case "US-ASCII":
                return new AsciiReader(in, reusableBuffer);
            case "UnicodeBigUnmarked":
            case "UTF-16BE":
                return new Utf16UnmarkedReader(in, reusableBuffer, true);
            case "UnicodeLittleUnmarked":
            case "UTF-16LE":
                return new Utf16UnmarkedReader(in, reusableBuffer, false);
            default:
                break;
        }
        return switch (javaEncoding.toLowerCase(Locale.ROOT)) {
            case "utf-8", "utf8" -> new Utf8Reader(in, reusableBuffer);
            case "cp1252", "windows-1252" -> new TableSingleByteReader(in, reusableBuffer, CP1252_TABLE);
            case "iso-8859-1", "iso8859_1", "iso8859-1", "latin1" -> new Latin1Reader(in, reusableBuffer);
            case "iso-8859-15", "iso8859_15", "iso8859-15" ->
                new TableSingleByteReader(in, reusableBuffer, ISO_8859_15_TABLE);
            case "us-ascii", "ascii" -> new AsciiReader(in, reusableBuffer);
            case "unicodebigunmarked", "utf-16be", "utf_16be" ->
                new Utf16UnmarkedReader(in, reusableBuffer, true);
            case "unicodelittleunmarked", "utf-16le", "utf_16le" ->
                new Utf16UnmarkedReader(in, reusableBuffer, false);
            default -> null;
        };
    }

    private static char[] buildSingleByteTable(final String charsetName) {
        final char[] table = new char[256];
        final CharsetDecoder decoder = Charset.forName(charsetName).newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE);
        final byte[] inBytes = new byte[1];
        final ByteBuffer inBuf = ByteBuffer.wrap(inBytes);
        final CharBuffer outBuf = CharBuffer.allocate(2);
        for (int b = 0; b < 256; b++) {
            inBytes[0] = (byte) b;
            inBuf.clear();
            outBuf.clear();
            decoder.reset();
            decoder.decode(inBuf, outBuf, true);
            decoder.flush(outBuf);
            table[b] = outBuf.position() > 0 ? outBuf.get(0) : REPLACEMENT_CHAR;
        }
        return table;
    }

    /**
     * Direct {@code ISO-8859-1} reader widening bytes {@code 0x00..0xFF} directly to {@code U+0000..U+00FF}.
     */
    private static final class Latin1Reader extends Reader {
        private InputStream in_;
        private final byte[] buf_;
        private int pos_;
        private int limit_;

        Latin1Reader(final InputStream in, final byte[] buf) {
            in_ = in;
            buf_ = buf != null ? buf : new byte[DEFAULT_BYTE_BUFFER_SIZE];
        }

        @Override
        public int read(final char[] cbuf, final int off, final int len) throws IOException {
            Objects.checkFromIndexSize(off, len, cbuf.length);
            if (len == 0) {
                return 0;
            }
            if (pos_ >= limit_) {
                final int n = in_.read(buf_, 0, buf_.length);
                if (n <= 0) {
                    return n;
                }
                pos_ = 0;
                limit_ = n;
            }
            final int count = Math.min(len, limit_ - pos_);
            final byte[] src = buf_;
            int p = pos_;
            for (int i = 0; i < count; i++) {
                cbuf[off + i] = (char) (src[p++] & 0xFF);
            }
            pos_ = p;
            return count;
        }

        @Override
        public void close() throws IOException {
            if (in_ != null) {
                in_.close();
                in_ = null;
            }
        }
    }

    /**
     * Direct {@code US-ASCII} reader mapping {@code 0x00..0x7F} verbatim and {@code 0x80..0xFF} to {@code U+FFFD}.
     */
    private static final class AsciiReader extends Reader {
        private InputStream in_;
        private final byte[] buf_;
        private int pos_;
        private int limit_;

        AsciiReader(final InputStream in, final byte[] buf) {
            in_ = in;
            buf_ = buf != null ? buf : new byte[DEFAULT_BYTE_BUFFER_SIZE];
        }

        @Override
        public int read(final char[] cbuf, final int off, final int len) throws IOException {
            Objects.checkFromIndexSize(off, len, cbuf.length);
            if (len == 0) {
                return 0;
            }
            if (pos_ >= limit_) {
                final int n = in_.read(buf_, 0, buf_.length);
                if (n <= 0) {
                    return n;
                }
                pos_ = 0;
                limit_ = n;
            }
            final int count = Math.min(len, limit_ - pos_);
            final byte[] src = buf_;
            int p = pos_;
            for (int i = 0; i < count; i++) {
                final byte b = src[p++];
                cbuf[off + i] = b >= 0 ? (char) b : REPLACEMENT_CHAR;
            }
            pos_ = p;
            return count;
        }

        @Override
        public void close() throws IOException {
            if (in_ != null) {
                in_.close();
                in_ = null;
            }
        }
    }

    /**
     * Table-driven single-byte reader for {@code Windows-1252} and {@code ISO-8859-15}.
     */
    private static final class TableSingleByteReader extends Reader {
        private InputStream in_;
        private final byte[] buf_;
        private final char[] table_;
        private int pos_;
        private int limit_;

        TableSingleByteReader(final InputStream in, final byte[] buf, final char[] table) {
            in_ = in;
            buf_ = buf != null ? buf : new byte[DEFAULT_BYTE_BUFFER_SIZE];
            table_ = table;
        }

        @Override
        public int read(final char[] cbuf, final int off, final int len) throws IOException {
            Objects.checkFromIndexSize(off, len, cbuf.length);
            if (len == 0) {
                return 0;
            }
            if (pos_ >= limit_) {
                final int n = in_.read(buf_, 0, buf_.length);
                if (n <= 0) {
                    return n;
                }
                pos_ = 0;
                limit_ = n;
            }
            final int count = Math.min(len, limit_ - pos_);
            final byte[] src = buf_;
            final char[] tbl = table_;
            int p = pos_;
            for (int i = 0; i < count; i++) {
                cbuf[off + i] = tbl[src[p++] & 0xFF];
            }
            pos_ = p;
            return count;
        }

        @Override
        public void close() throws IOException {
            if (in_ != null) {
                in_.close();
                in_ = null;
            }
        }
    }

    /**
     * Bulk-ASCII + Unicode Standard Table 3-7 compliant {@code UTF-8} reader with exact
     * maximal-subpart {@code U+FFFD} replacement and supplementary surrogate-pair handling.
     */
    private static final class Utf8Reader extends Reader {
        private InputStream in_;
        private final byte[] buf_;
        private int pos_;
        private int limit_;
        private boolean eof_;
        private char pendingLowSurrogate_;

        Utf8Reader(final InputStream in, final byte[] buf) {
            in_ = in;
            buf_ = buf != null && buf.length >= 16 ? buf : new byte[DEFAULT_BYTE_BUFFER_SIZE];
        }

        @Override
        public int read(final char[] cbuf, final int off, final int len) throws IOException {
            Objects.checkFromIndexSize(off, len, cbuf.length);
            if (len == 0) {
                return 0;
            }
            int out = off;
            final int outEnd = off + len;

            if (pendingLowSurrogate_ != 0) {
                cbuf[out++] = pendingLowSurrogate_;
                pendingLowSurrogate_ = 0;
                if (out == outEnd) {
                    return len;
                }
            }

            final byte[] src = buf_;
            while (out < outEnd) {
                if (pos_ >= limit_) {
                    if (eof_ || !fillBuffer(out == off, outEnd - out)) {
                        break;
                    }
                }

                // Tight bulk ASCII inner loop.
                int p = pos_;
                final int maxAscii = Math.min(limit_ - p, outEnd - out);
                int i = 0;
                while (i < maxAscii) {
                    final byte b = src[p + i];
                    if (b < 0) {
                        break;
                    }
                    cbuf[out + i] = (char) b;
                    i++;
                }
                if (i > 0) {
                    p += i;
                    out += i;
                    pos_ = p;
                    if (out == outEnd || p >= limit_) {
                        continue;
                    }
                }

                // Multi-byte or malformed lead byte at src[pos_].
                final int b1 = src[pos_] & 0xFF;
                if (b1 >= 0xC2 && b1 <= 0xDF) {
                    if (!ensureBytes(2, out == off)) {
                        break;
                    }
                    if (limit_ - pos_ < 2) {
                        // Incomplete 2-byte sequence at EOF: 1-byte maximal subpart.
                        pos_++;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    final int b2 = src[pos_ + 1] & 0xFF;
                    if ((b2 & 0xC0) != 0x80) {
                        pos_++;
                        cbuf[out++] = REPLACEMENT_CHAR;
                    }
                    else {
                        pos_ += 2;
                        cbuf[out++] = (char) (((b1 & 0x1F) << 6) | (b2 & 0x3F));
                    }
                }
                else if (b1 >= 0xE0 && b1 <= 0xEF) {
                    if (!ensureBytes(3, out == off)) {
                        break;
                    }
                    final int avail = limit_ - pos_;
                    if (avail < 2) {
                        pos_++;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    final int b2 = src[pos_ + 1] & 0xFF;
                    if (!isValid3ByteSecond(b1, b2)) {
                        pos_++;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    if (avail < 3) {
                        // Valid 2-byte prefix truncated at EOF: 2-byte maximal subpart.
                        pos_ += 2;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    final int b3 = src[pos_ + 2] & 0xFF;
                    if ((b3 & 0xC0) != 0x80) {
                        pos_ += 2;
                        cbuf[out++] = REPLACEMENT_CHAR;
                    }
                    else {
                        pos_ += 3;
                        final char ch = (char) (((b1 & 0x0F) << 12) | ((b2 & 0x3F) << 6) | (b3 & 0x3F));
                        cbuf[out++] = Character.isSurrogate(ch) ? REPLACEMENT_CHAR : ch;
                    }
                }
                else if (b1 >= 0xF0 && b1 <= 0xF4) {
                    if (!ensureBytes(4, out == off)) {
                        break;
                    }
                    final int avail = limit_ - pos_;
                    if (avail < 2) {
                        pos_++;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    final int b2 = src[pos_ + 1] & 0xFF;
                    if (!isValid4ByteSecond(b1, b2)) {
                        pos_++;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    if (avail < 3) {
                        pos_ += 2;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    final int b3 = src[pos_ + 2] & 0xFF;
                    if ((b3 & 0xC0) != 0x80) {
                        pos_ += 2;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    if (avail < 4) {
                        pos_ += 3;
                        cbuf[out++] = REPLACEMENT_CHAR;
                        continue;
                    }
                    final int b4 = src[pos_ + 3] & 0xFF;
                    if ((b4 & 0xC0) != 0x80) {
                        pos_ += 3;
                        cbuf[out++] = REPLACEMENT_CHAR;
                    }
                    else {
                        pos_ += 4;
                        final int cp = ((b1 & 0x07) << 18) | ((b2 & 0x3F) << 12)
                                | ((b3 & 0x3F) << 6) | (b4 & 0x3F);
                        cbuf[out++] = (char) ((cp >>> 10) + 0xD7C0);
                        final char low = (char) ((cp & 0x3FF) + 0xDC00);
                        if (out < outEnd) {
                            cbuf[out++] = low;
                        }
                        else {
                            pendingLowSurrogate_ = low;
                        }
                    }
                }
                else {
                    // Invalid lead byte (0x80..0xC1 or 0xF5..0xFF).
                    pos_++;
                    cbuf[out++] = REPLACEMENT_CHAR;
                }
            }

            final int produced = out - off;
            return produced > 0 ? produced : -1;
        }

        private static boolean isValid3ByteSecond(final int b1, final int b2) {
            if (b1 == 0xE0) {
                return b2 >= 0xA0 && b2 <= 0xBF;
            }
            return (b2 & 0xC0) == 0x80;
        }

        private static boolean isValid4ByteSecond(final int b1, final int b2) {
            if (b1 == 0xF0) {
                return b2 >= 0x90 && b2 <= 0xBF;
            }
            if (b1 == 0xF4) {
                return b2 >= 0x80 && b2 <= 0x8F;
            }
            return (b2 & 0xC0) == 0x80;
        }

        private boolean fillBuffer(final boolean mustBlock, final int desiredChars) throws IOException {
            if (!mustBlock && in_.available() <= 0) {
                return false;
            }
            final int readLimit = Math.min(buf_.length, Math.max(16, desiredChars));
            final int n = in_.read(buf_, 0, readLimit);
            if (n < 0) {
                eof_ = true;
                return false;
            }
            if (n == 0) {
                if (!mustBlock) {
                    return false;
                }
                final int single = in_.read();
                if (single < 0) {
                    eof_ = true;
                    return false;
                }
                buf_[0] = (byte) single;
                pos_ = 0;
                limit_ = 1;
                return true;
            }
            pos_ = 0;
            limit_ = n;
            return true;
        }

        /**
         * Ensures at least {@code needed} bytes are buffered (unless EOF is reached). If fewer
         * bytes remain at the tail of {@link #buf_} and characters were already emitted during
         * this {@code read()} call ({@code !mustBlock}), compacts the partial multi-byte tail and
         * only tops up without blocking if {@link InputStream#available()} reports ready bytes.
         */
        private boolean ensureBytes(final int needed, final boolean mustBlock) throws IOException {
            final int avail = limit_ - pos_;
            if (avail >= needed || eof_) {
                return true;
            }
            if (pos_ > 0 && avail > 0) {
                System.arraycopy(buf_, pos_, buf_, 0, avail);
            }
            pos_ = 0;
            limit_ = avail;
            while (limit_ < needed) {
                if (!mustBlock && in_.available() <= 0) {
                    return false;
                }
                final int n = in_.read(buf_, limit_, buf_.length - limit_);
                if (n < 0) {
                    eof_ = true;
                    return true;
                }
                if (n == 0) {
                    if (!mustBlock) {
                        return false;
                    }
                    final int single = in_.read();
                    if (single < 0) {
                        eof_ = true;
                        return true;
                    }
                    buf_[limit_++] = (byte) single;
                    continue;
                }
                limit_ += n;
            }
            return true;
        }

        @Override
        public void close() throws IOException {
            if (in_ != null) {
                in_.close();
                in_ = null;
            }
        }
    }

    /**
     * Lock-free {@code UTF-16BE} / {@code UTF-16LE} unmarked reader matching JDK
     * {@code UnicodeBigUnmarked} / {@code UnicodeLittleUnmarked} replacement semantics.
     */
    private static final class Utf16UnmarkedReader extends Reader {
        private InputStream in_;
        private final byte[] buf_;
        private final boolean bigEndian_;
        private int pos_;
        private int limit_;
        private boolean eof_;
        private char pendingLowSurrogate_;

        Utf16UnmarkedReader(final InputStream in, final byte[] buf, final boolean bigEndian) {
            in_ = in;
            buf_ = buf != null && buf.length >= 16 ? buf : new byte[DEFAULT_BYTE_BUFFER_SIZE];
            bigEndian_ = bigEndian;
        }

        @Override
        public int read(final char[] cbuf, final int off, final int len) throws IOException {
            Objects.checkFromIndexSize(off, len, cbuf.length);
            if (len == 0) {
                return 0;
            }
            int out = off;
            final int outEnd = off + len;

            if (pendingLowSurrogate_ != 0) {
                cbuf[out++] = pendingLowSurrogate_;
                pendingLowSurrogate_ = 0;
                if (out == outEnd) {
                    return len;
                }
            }

            final byte[] src = buf_;
            final boolean be = bigEndian_;
            while (out < outEnd) {
                if (limit_ - pos_ < 2) {
                    if (!ensureBytes(2, out == off)) {
                        break;
                    }
                    if (limit_ - pos_ < 2) {
                        if (limit_ - pos_ == 1) {
                            pos_ = limit_;
                            cbuf[out++] = REPLACEMENT_CHAR;
                        }
                        break;
                    }
                }

                // Tight BMP inner loop while pairs of bytes decode to non-surrogates.
                int p = pos_;
                final int maxPairs = Math.min((limit_ - p) >>> 1, outEnd - out);
                int i = 0;
                if (be) {
                    while (i < maxPairs) {
                        final char ch = (char) (((src[p] & 0xFF) << 8) | (src[p + 1] & 0xFF));
                        if (Character.isSurrogate(ch)) {
                            break;
                        }
                        cbuf[out + i] = ch;
                        p += 2;
                        i++;
                    }
                }
                else {
                    while (i < maxPairs) {
                        final char ch = (char) ((src[p] & 0xFF) | ((src[p + 1] & 0xFF) << 8));
                        if (Character.isSurrogate(ch)) {
                            break;
                        }
                        cbuf[out + i] = ch;
                        p += 2;
                        i++;
                    }
                }
                if (i > 0) {
                    out += i;
                    pos_ = p;
                    if (out == outEnd || limit_ - p < 2) {
                        continue;
                    }
                }

                final char ch = decodeUnit(src, pos_, be);
                if (Character.isLowSurrogate(ch)) {
                    pos_ += 2;
                    cbuf[out++] = REPLACEMENT_CHAR;
                    continue;
                }
                // High surrogate: inspect following 16-bit code unit.
                if (!ensureBytes(4, out == off)) {
                    break;
                }
                final int avail = limit_ - pos_;
                if (avail < 4) {
                    pos_ += 2;
                    cbuf[out++] = REPLACEMENT_CHAR;
                    if (avail == 3) {
                        pos_ = limit_;
                        if (out < outEnd) {
                            cbuf[out++] = REPLACEMENT_CHAR;
                        }
                        else {
                            pendingLowSurrogate_ = REPLACEMENT_CHAR;
                        }
                    }
                    break;
                }
                final char low = decodeUnit(src, pos_ + 2, be);
                if (Character.isLowSurrogate(low)) {
                    pos_ += 4;
                    cbuf[out++] = ch;
                    if (out < outEnd) {
                        cbuf[out++] = low;
                    }
                    else {
                        pendingLowSurrogate_ = low;
                    }
                }
                else {
                    pos_ += 4;
                    cbuf[out++] = REPLACEMENT_CHAR;
                }
            }

            final int produced = out - off;
            return produced > 0 ? produced : -1;
        }

        private static char decodeUnit(final byte[] src, final int p, final boolean be) {
            return be
                    ? (char) (((src[p] & 0xFF) << 8) | (src[p + 1] & 0xFF))
                    : (char) ((src[p] & 0xFF) | ((src[p + 1] & 0xFF) << 8));
        }

        private boolean ensureBytes(final int needed, final boolean mustBlock) throws IOException {
            final int avail = limit_ - pos_;
            if (avail >= needed || eof_) {
                return true;
            }
            if (pos_ > 0 && avail > 0) {
                System.arraycopy(buf_, pos_, buf_, 0, avail);
            }
            pos_ = 0;
            limit_ = avail;
            while (limit_ < needed) {
                if (!mustBlock && in_.available() <= 0) {
                    return false;
                }
                final int n = in_.read(buf_, limit_, buf_.length - limit_);
                if (n < 0) {
                    eof_ = true;
                    return true;
                }
                if (n == 0) {
                    if (!mustBlock) {
                        return false;
                    }
                    final int single = in_.read();
                    if (single < 0) {
                        eof_ = true;
                        return true;
                    }
                    buf_[limit_++] = (byte) single;
                    continue;
                }
                limit_ += n;
            }
            return true;
        }

        @Override
        public void close() throws IOException {
            if (in_ != null) {
                in_.close();
                in_ = null;
            }
        }
    }
}
