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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link FastSingleByteReader} and {@link Reader} contract bounds checks.
 */
public class FastSingleByteReaderTest {

    private static final int[] CHUNK_SIZES = {1, 2, 7, 616, 2048, 2049};

    private static String readAll(final Reader reader, final int chunkSize) throws IOException {
        final StringBuilder sb = new StringBuilder();
        final char[] buf = new char[chunkSize];
        int n;
        while ((n = reader.read(buf, 0, buf.length)) != -1) {
            sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    private static void assertMatchesJdk(final byte[] bytes, final String javaEncoding,
            final Charset jdkCharset) throws IOException {
        final String expected;
        try (Reader r = new InputStreamReader(new ByteArrayInputStream(bytes), jdkCharset)) {
            expected = readAll(r, 616);
        }
        for (final int chunk : CHUNK_SIZES) {
            final String actual;
            try (Reader r = FastSingleByteReader.forEncoding(new ByteArrayInputStream(bytes), javaEncoding)) {
                actual = readAll(r, chunk);
            }
            assertEquals(expected, actual, javaEncoding + " (chunk=" + chunk + ")");
        }
        final StringBuilder single = new StringBuilder();
        try (Reader r = FastSingleByteReader.forEncoding(new ByteArrayInputStream(bytes), javaEncoding)) {
            int ch;
            while ((ch = r.read()) != -1) {
                single.append((char) ch);
            }
            // Repeated read at EOF continues to return -1
            assertEquals(-1, r.read());
            assertEquals(-1, r.read(new char[4], 0, 4));
        }
        assertEquals(expected, single.toString(), javaEncoding + " (single read())");
    }

    @Test
    public void allBytesWindows1252() throws IOException {
        final byte[] all = new byte[256];
        for (int i = 0; i < 256; i++) {
            all[i] = (byte) i;
        }
        assertMatchesJdk(all, "Windows-1252", Charset.forName("Windows-1252"));
        assertMatchesJdk(all, "Cp1252", Charset.forName("Windows-1252"));
    }

    @Test
    public void allBytesIso88591() throws IOException {
        final byte[] all = new byte[256];
        for (int i = 0; i < 256; i++) {
            all[i] = (byte) i;
        }
        assertMatchesJdk(all, "ISO-8859-1", StandardCharsets.ISO_8859_1);
        assertMatchesJdk(all, "ISO8859_1", StandardCharsets.ISO_8859_1);
        assertMatchesJdk(all, "ISO8859-1", StandardCharsets.ISO_8859_1);
    }

    @Test
    public void multiBufferStreamAndEmptyStream() throws IOException {
        final byte[] large = new byte[5000];
        for (int i = 0; i < large.length; i++) {
            large[i] = (byte) (i & 0xFF);
        }
        assertMatchesJdk(large, "Windows-1252", Charset.forName("Windows-1252"));
        assertMatchesJdk(large, "ISO-8859-1", StandardCharsets.ISO_8859_1);
        assertMatchesJdk(new byte[0], "Windows-1252", Charset.forName("Windows-1252"));
        assertMatchesJdk(new byte[0], "ISO-8859-1", StandardCharsets.ISO_8859_1);
    }

    @Test
    public void forEncodingDispatch() throws IOException {
        final ByteArrayInputStream empty = new ByteArrayInputStream(new byte[0]);
        assertNull(FastSingleByteReader.forEncoding(empty, null));
        assertNull(FastSingleByteReader.forEncoding(empty, "Shift_JIS"));
        assertNull(FastSingleByteReader.forEncoding(empty, "UTF-16"));

        try (Reader r = FastSingleByteReader.forEncoding(empty, "UTF-8")) {
            assertInstanceOf(FastUtf8Reader.class, r);
        }
        try (Reader r = FastSingleByteReader.forEncoding(empty, "utf8")) {
            assertInstanceOf(FastUtf8Reader.class, r);
        }
        try (Reader r = FastSingleByteReader.forEncoding(empty, "windows-1252")) {
            assertInstanceOf(FastSingleByteReader.class, r);
        }
        try (Reader r = FastSingleByteReader.forEncoding(empty, "cp1252")) {
            assertInstanceOf(FastSingleByteReader.class, r);
        }
        try (Reader r = FastSingleByteReader.forEncoding(empty, "iso-8859-1")) {
            assertInstanceOf(FastSingleByteReader.class, r);
        }
        try (Reader r = FastSingleByteReader.forEncoding(empty, "iso8859_1")) {
            assertInstanceOf(FastSingleByteReader.class, r);
        }
    }

    @Test
    public void readerBoundsValidation() throws IOException {
        final byte[] data = "abc".getBytes(StandardCharsets.ISO_8859_1);
        final Reader[] readers = {
            FastSingleByteReader.forEncoding(new ByteArrayInputStream(data), "Windows-1252"),
            FastSingleByteReader.forEncoding(new ByteArrayInputStream(data), "ISO-8859-1"),
            new FastUtf8Reader(new ByteArrayInputStream(data))
        };

        for (final Reader r : readers) {
            try (r) {
                assertThrows(NullPointerException.class, () -> r.read(null, 0, 0));
                assertThrows(IndexOutOfBoundsException.class, () -> r.read(new char[2], -1, 0));
                assertThrows(IndexOutOfBoundsException.class, () -> r.read(new char[2], 0, -1));
                assertThrows(IndexOutOfBoundsException.class, () -> r.read(new char[2], 3, 0));
                assertThrows(IndexOutOfBoundsException.class, () -> r.read(new char[2], 1, 2));
                assertEquals(0, r.read(new char[2], 1, 0));
            }
        }
    }
}
