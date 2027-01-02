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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/**
 * Differential verification tests for {@link FastCharsetReaders} against the JDK
 * {@link CharsetDecoder} with replacement semantics.
 */
public class FastCharsetReadersTest {

    @Test
    public void fastUtf8ReaderMatchesJdkReplacementDecoderAcrossChunkSizes() throws Exception {
        final ByteArrayOutputStream raw = new ByteArrayOutputStream();
        // Valid ASCII, 2-byte, 3-byte, 4-byte supplementary code points, plus Unicode Table 3-7
        // ill-formed sequences (overlongs, lone continuations, UTF-16 surrogates, > U+10FFFF, truncated).
        raw.write("<div>Hello ".getBytes(StandardCharsets.UTF_8));
        raw.write("© € 😀 ".getBytes(StandardCharsets.UTF_8));
        raw.write(new byte[] {(byte) 0x80, '<'});
        raw.write(new byte[] {(byte) 0xC0, (byte) 0xAF, '<'});
        raw.write(new byte[] {(byte) 0xC2, '<'});
        raw.write(new byte[] {(byte) 0xE0, (byte) 0x80, (byte) 0xAF, '<'});
        raw.write(new byte[] {(byte) 0xE2, (byte) 0x82, '<'});
        raw.write(new byte[] {(byte) 0xED, (byte) 0xA0, (byte) 0x80, '<'});
        raw.write(new byte[] {(byte) 0xED, (byte) 0xA0, '<'});
        raw.write(new byte[] {(byte) 0xF0, (byte) 0x80, (byte) 0x80, (byte) 0xAF, '<'});
        raw.write(new byte[] {(byte) 0xF0, (byte) 0x9F, (byte) 0x98, '<'});
        raw.write(new byte[] {(byte) 0xF4, (byte) 0x90, (byte) 0x80, (byte) 0x80, '<'});
        raw.write("</div>".getBytes(StandardCharsets.UTF_8));
        // Truncated 3-byte prefix at EOF
        raw.write(new byte[] {(byte) 0xE2, (byte) 0x82});
        final byte[] data = raw.toByteArray();

        final String expected = decodeWithJdk(data, StandardCharsets.UTF_8);

        for (final int streamStep : new int[] {1, 2, 3, 7, 64, 4096}) {
            for (final int readStep : new int[] {1, 2, 3, 5, 32, 1024}) {
                try (Reader r = FastCharsetReaders.tryCreate(
                        new TrickleInputStream(data, streamStep), "UTF-8", new byte[16])) {
                    assertNotNull(r);
                    assertEquals(expected, readAll(r, readStep),
                            "Mismatch for streamStep=" + streamStep + ", readStep=" + readStep);
                }
            }
        }
    }

    @Test
    public void fastSingleByteReadersMatchJdkAll256ByteValues() throws Exception {
        final byte[] allBytes = new byte[256];
        for (int i = 0; i < 256; i++) {
            allBytes[i] = (byte) i;
        }
        for (final String enc : new String[] {"Cp1252", "Windows-1252", "ISO-8859-1", "ISO-8859-15", "US-ASCII"}) {
            final String expected = decodeWithJdk(allBytes, Charset.forName(enc));
            try (Reader r = FastCharsetReaders.tryCreate(new ByteArrayInputStream(allBytes), enc, new byte[64])) {
                assertNotNull(r, "Expected fast reader for " + enc);
                assertEquals(expected, readAll(r, 17), "Mismatch for " + enc);
            }
        }
    }

    @Test
    public void fastUtf16ReadersMatchJdkAcrossChunkSizesAndSurrogates() throws Exception {
        final String text = "<div>Übersicht € 🚀🔥🧪 東京</div>";
        for (final boolean be : new boolean[] {true, false}) {
            final Charset cs = be ? StandardCharsets.UTF_16BE : StandardCharsets.UTF_16LE;
            final String name = be ? "UnicodeBigUnmarked" : "UnicodeLittleUnmarked";
            final ByteArrayOutputStream raw = new ByteArrayOutputStream();
            raw.write(text.getBytes(cs));
            // Unpaired low surrogate (0xDC00), unpaired high surrogate (0xD800) before '<', and odd EOF byte
            if (be) {
                raw.write(new byte[] {(byte) 0xDC, 0x00, (byte) 0xD8, 0x00, 0x00, '<', 0x41});
            }
            else {
                raw.write(new byte[] {0x00, (byte) 0xDC, 0x00, (byte) 0xD8, '<', 0x00, 0x41});
            }
            final byte[] data = raw.toByteArray();
            final String expected = decodeWithJdk(data, cs);
            for (final int streamStep : new int[] {1, 2, 3, 7, 64}) {
                for (final int readStep : new int[] {1, 2, 5, 32}) {
                    try (Reader r = FastCharsetReaders.tryCreate(
                            new TrickleInputStream(data, streamStep), name, new byte[16])) {
                        assertNotNull(r);
                        assertEquals(expected, readAll(r, readStep),
                                "UTF-16 mismatch be=" + be + " streamStep=" + streamStep + " readStep=" + readStep);
                    }
                }
            }
        }
    }

    private static String decodeWithJdk(final byte[] bytes, final Charset cs) throws IOException {
        final CharsetDecoder decoder = cs.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE);
        try (Reader r = new InputStreamReader(new ByteArrayInputStream(bytes), decoder)) {
            return readAll(r, 64);
        }
    }

    private static String readAll(final Reader r, final int chunkSize) throws IOException {
        final StringBuilder sb = new StringBuilder();
        final char[] buf = new char[chunkSize];
        int n;
        while ((n = r.read(buf, 0, buf.length)) != -1) {
            sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    private static final class TrickleInputStream extends InputStream {
        private final byte[] data_;
        private final int maxChunk_;
        private int pos_;

        TrickleInputStream(final byte[] data, final int maxChunk) {
            data_ = data;
            maxChunk_ = maxChunk;
        }

        @Override
        public int available() {
            return Math.min(maxChunk_, data_.length - pos_);
        }

        @Override
        public int read() {
            return pos_ < data_.length ? (data_[pos_++] & 0xFF) : -1;
        }

        @Override
        public int read(final byte[] b, final int off, final int len) {
            if (pos_ >= data_.length) {
                return -1;
            }
            final int take = Math.min(Math.min(len, maxChunk_), data_.length - pos_);
            System.arraycopy(data_, pos_, b, off, take);
            pos_ += take;
            return take;
        }
    }
}
