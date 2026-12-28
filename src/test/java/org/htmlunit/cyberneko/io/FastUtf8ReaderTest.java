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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/**
 * Unit tests verifying byte-for-byte decoding parity of {@link FastUtf8Reader}
 * against {@link InputStreamReader} with {@link StandardCharsets#UTF_8}.
 */
public class FastUtf8ReaderTest {

    private static final int[] CHUNK_SIZES = {1, 2, 3, 7, 616};

    private static String readAll(final Reader reader, final int chunkSize) throws IOException {
        final StringBuilder sb = new StringBuilder();
        final char[] buf = new char[chunkSize];
        int n;
        while ((n = reader.read(buf, 0, buf.length)) != -1) {
            sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    private static void assertMatchesJdk(final byte[] bytes, final String label) throws IOException {
        final String expected;
        try (Reader r = new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            expected = readAll(r, 616);
        }
        for (final int chunk : CHUNK_SIZES) {
            final String actual;
            try (Reader r = new FastUtf8Reader(new ByteArrayInputStream(bytes))) {
                actual = readAll(r, chunk);
            }
            assertEquals(expected, actual, label + " (chunk=" + chunk + ")");
        }
        // Also test single-char read()
        final StringBuilder single = new StringBuilder();
        try (Reader r = new FastUtf8Reader(new ByteArrayInputStream(bytes))) {
            int ch;
            while ((ch = r.read()) != -1) {
                single.append((char) ch);
            }
        }
        assertEquals(expected, single.toString(), label + " (single read())");
    }

    @Test
    public void asciiAndMultibyteAndSurrogates() throws IOException {
        final String input = "Hello, world!\n"
                + "2-byte: \u00A0\u00E9\u00FF\u0100\u07FF\n"
                + "3-byte: \u0800\u20AC\u4E2D\uD7FF\uE000\uFFFD\uFFFF\n"
                + "4-byte: \uD800\uDC00\uD83D\uDE00\uD83C\uDDE9\uD83C\uDDEA\uDBFF\uDFFF\n"
                + "tail";
        assertMatchesJdk(input.getBytes(StandardCharsets.UTF_8), "valid-utf8");
    }

    @Test
    public void bufferBoundarySequences() throws IOException {
        // Place 2-, 3-, and 4-byte characters across the 2048-byte internal buffer boundary
        for (int pad = 2043; pad <= 2050; pad++) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (int i = 0; i < pad; i++) {
                out.write('a');
            }
            out.write("\u00E9\u20AC\uD83D\uDE00XYZ".getBytes(StandardCharsets.UTF_8));
            assertMatchesJdk(out.toByteArray(), "boundary-pad-" + pad);
        }
    }

    @Test
    public void invalidOverlongSurrogatesAndMaximalSubpart() throws IOException {
        final byte[][] cases = {
            // Standalone continuations
            {(byte) 0x80, 'a'},
            {(byte) 0xBF, (byte) 0x80, 'b'},
            // Invalid lead bytes
            {(byte) 0xC0, (byte) 0xAF, 'c'},
            {(byte) 0xC1, (byte) 0xBF, 'd'},
            {(byte) 0xF5, (byte) 0x80, (byte) 0x80, (byte) 0x80, 'e'},
            {(byte) 0xFE, (byte) 0xFF, 'f'},
            // Overlong 3-byte (E0 80..9F)
            {(byte) 0xE0, (byte) 0x80, (byte) 0xAF, 'g'},
            {(byte) 0xE0, (byte) 0x9F, (byte) 0xBF, 'h'},
            // UTF-16 surrogates encoded in UTF-8 (ED A0..BF)
            {(byte) 0xED, (byte) 0xA0, (byte) 0x80, 'i'},
            {(byte) 0xED, (byte) 0xBF, (byte) 0xBF, 'j'},
            {(byte) 0xED, (byte) 0xA0, 'x'},
            {(byte) 0xED, (byte) 0xA0},
            // Overlong / out-of-range 4-byte (F0 80..8F, F4 90..BF)
            {(byte) 0xF0, (byte) 0x80, (byte) 0x80, (byte) 0xAF, 'k'},
            {(byte) 0xF4, (byte) 0x90, (byte) 0x80, (byte) 0x80, 'l'},
            // Truncated by non-continuation byte (maximal subpart)
            {(byte) 0xC2, 'X'},
            {(byte) 0xE2, (byte) 0x82, 'Y'},
            {(byte) 0xE2, 'Z'},
            {(byte) 0xF0, (byte) 0x9F, (byte) 0x98, 'W'},
            {(byte) 0xF0, (byte) 0x9F, 'V'},
            {(byte) 0xF0, 'U'},
            // EOF truncation
            {(byte) 0xC2},
            {(byte) 0xE2},
            {(byte) 0xE2, (byte) 0x82},
            {(byte) 0xF0},
            {(byte) 0xF0, (byte) 0x9F},
            {(byte) 0xF0, (byte) 0x9F, (byte) 0x98},
        };
        for (int i = 0; i < cases.length; i++) {
            assertMatchesJdk(cases[i], "invalid-case-" + i);
        }
    }

    @Test
    public void emptyStreamAndZeroLengthRead() throws IOException {
        try (Reader r = new FastUtf8Reader(new ByteArrayInputStream(new byte[0]))) {
            assertEquals(0, r.read(new char[4], 0, 0));
            assertEquals(-1, r.read(new char[4], 0, 4));
            assertEquals(-1, r.read());
        }
    }
}
