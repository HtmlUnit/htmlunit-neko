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
import java.util.Objects;

/**
 * Lightweight, unsynchronized UTF-8 {@link Reader} with a fast ASCII path.
 * <p>
 * Decoding errors are replaced with U+FFFD following the maximal-subpart rule,
 * matching {@link java.nio.charset.StandardCharsets#UTF_8} with
 * {@link java.nio.charset.CodingErrorAction#REPLACE}.</p>
 */
public final class FastUtf8Reader extends Reader {

    private static final char REPLACEMENT = '\uFFFD';
    private static final int BUFFER_SIZE = 2048;

    private final InputStream in_;
    private final byte[] bbuf_ = new byte[BUFFER_SIZE];
    private int bpos_;
    private int blen_;
    private boolean eof_;
    private int pendingLow_ = -1;
    private char[] singleCharBuf_;

    /**
     * Creates a UTF-8 reader wrapping the given stream.
     *
     * @param in the underlying byte stream
     */
    public FastUtf8Reader(final InputStream in) {
        in_ = in;
    }

    @Override
    public int read() throws IOException {
        if (pendingLow_ != -1) {
            final int ch = pendingLow_;
            pendingLow_ = -1;
            return ch;
        }
        if (bpos_ < blen_) {
            final byte b = bbuf_[bpos_];
            if (b >= 0) {
                bpos_++;
                return b;
            }
        }
        if (singleCharBuf_ == null) {
            singleCharBuf_ = new char[1];
        }
        final int n = read(singleCharBuf_, 0, 1);
        return n == -1 ? -1 : singleCharBuf_[0];
    }

    @Override
    public int read(final char[] cbuf, final int off, final int len) throws IOException {
        Objects.checkFromIndexSize(off, len, cbuf.length);
        if (len == 0) {
            return 0;
        }

        int out = off;
        final int end = off + len;

        if (pendingLow_ != -1) {
            cbuf[out++] = (char) pendingLow_;
            pendingLow_ = -1;
            if (out == end) {
                return 1;
            }
        }

        final byte[] bb = bbuf_;
        while (out < end) {
            // Fast ASCII inner loop with a single remaining-count bound
            int bp = bpos_;
            final int bl = blen_;
            final int availBytes = bl - bp;
            final int availChars = end - out;
            final int max = availBytes < availChars ? availBytes : availChars;
            int i = 0;
            while (i < max) {
                final byte b = bb[bp + i];
                if (b < 0) {
                    break;
                }
                cbuf[out + i] = (char) b;
                i++;
            }
            bp += i;
            out += i;
            bpos_ = bp;

            if (out == end) {
                break;
            }

            if (bp == bl) {
                if (eof_) {
                    break;
                }
                if (!fill(0)) {
                    break;
                }
                continue;
            }

            // Multi-byte UTF-8 sequence starting at bbuf_[bp] (negative byte => >= 0x80)
            final int b0 = bbuf_[bp] & 0xFF;

            // Standalone continuation byte (0x80..0xBF) or invalid lead byte (0xC0..0xC1, 0xF5..0xFF)
            if (b0 < 0xC2 || b0 > 0xF4) {
                cbuf[out++] = REPLACEMENT;
                bpos_ = bp + 1;
                continue;
            }

            final int avail = bl - bp;

            if (b0 < 0xE0) {
                // 2-byte sequence: 0xC2..0xDF, 0x80..0xBF
                if (avail < 2) {
                    if (fill(avail)) {
                        continue;
                    }
                    // EOF with truncated lead byte
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = blen_;
                    continue;
                }
                final int b1 = bbuf_[bp + 1] & 0xFF;
                if ((b1 & 0xC0) != 0x80) {
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = bp + 1;
                    continue;
                }
                cbuf[out++] = (char) (((b0 & 0x1F) << 6) | (b1 & 0x3F));
                bpos_ = bp + 2;
            }
            else if (b0 < 0xF0) {
                // 3-byte sequence: 0xE0..0xEF
                if (avail < 2) {
                    if (fill(avail)) {
                        continue;
                    }
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = blen_;
                    continue;
                }
                final int b1 = bbuf_[bp + 1] & 0xFF;
                if (!isValidSecondByte3(b0, b1)) {
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = bp + 1;
                    continue;
                }
                if (avail < 3) {
                    if (fill(avail)) {
                        continue;
                    }
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = blen_;
                    continue;
                }
                final int b2 = bbuf_[bp + 2] & 0xFF;
                if ((b2 & 0xC0) != 0x80) {
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = bp + 2;
                    continue;
                }
                if (b0 == 0xED && b1 >= 0xA0) {
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = bp + 3;
                    continue;
                }
                cbuf[out++] = (char) (((b0 & 0x0F) << 12) | ((b1 & 0x3F) << 6) | (b2 & 0x3F));
                bpos_ = bp + 3;
            }
            else {
                // 4-byte sequence: 0xF0..0xF4
                if (avail < 2) {
                    if (fill(avail)) {
                        continue;
                    }
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = blen_;
                    continue;
                }
                final int b1 = bbuf_[bp + 1] & 0xFF;
                if (!isValidSecondByte4(b0, b1)) {
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = bp + 1;
                    continue;
                }
                if (avail < 3) {
                    if (fill(avail)) {
                        continue;
                    }
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = blen_;
                    continue;
                }
                final int b2 = bbuf_[bp + 2] & 0xFF;
                if ((b2 & 0xC0) != 0x80) {
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = bp + 2;
                    continue;
                }
                if (avail < 4) {
                    if (fill(avail)) {
                        continue;
                    }
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = blen_;
                    continue;
                }
                final int b3 = bbuf_[bp + 3] & 0xFF;
                if ((b3 & 0xC0) != 0x80) {
                    cbuf[out++] = REPLACEMENT;
                    bpos_ = bp + 3;
                    continue;
                }
                final int cp = ((b0 & 0x07) << 18) | ((b1 & 0x3F) << 12) | ((b2 & 0x3F) << 6) | (b3 & 0x3F);
                final char high = Character.highSurrogate(cp);
                final char low = Character.lowSurrogate(cp);
                cbuf[out++] = high;
                bpos_ = bp + 4;
                if (out < end) {
                    cbuf[out++] = low;
                }
                else {
                    pendingLow_ = low;
                }
            }
        }

        final int count = out - off;
        return count == 0 ? -1 : count;
    }

    private static boolean isValidSecondByte3(final int b0, final int b1) {
        if ((b1 & 0xC0) != 0x80) {
            return false;
        }
        return b0 != 0xE0 || b1 >= 0xA0;
    }

    private static boolean isValidSecondByte4(final int b0, final int b1) {
        if ((b1 & 0xC0) != 0x80) {
            return false;
        }
        if (b0 == 0xF0) {
            return b1 >= 0x90;
        }
        if (b0 == 0xF4) {
            return b1 <= 0x8F;
        }
        return true;
    }

    /**
     * Preserves {@code keep} trailing bytes starting at {@code bpos_} and reads more from {@code in_}.
     *
     * @return true if at least one new byte was read, false on EOF
     */
    private boolean fill(final int keep) throws IOException {
        if (eof_) {
            return false;
        }
        if (keep > 0) {
            System.arraycopy(bbuf_, bpos_, bbuf_, 0, keep);
        }
        bpos_ = 0;
        blen_ = keep;
        int n;
        do {
            n = in_.read(bbuf_, keep, BUFFER_SIZE - keep);
        }
        while (n == 0);
        if (n == -1) {
            eof_ = true;
            return false;
        }
        blen_ = keep + n;
        return true;
    }

    @Override
    public void close() throws IOException {
        in_.close();
    }
}
