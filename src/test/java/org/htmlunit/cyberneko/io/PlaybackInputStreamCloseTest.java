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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import org.htmlunit.cyberneko.HTMLConfiguration;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests that {@link PlaybackInputStream#close()} closes the wrapped stream,
 * including through {@link FastUtf8Reader}, {@link FastSingleByteReader}, and
 * {@link HTMLConfiguration} parsing a file URI.
 */
public class PlaybackInputStreamCloseTest {

    @Test
    public void closeDelegatesToWrappedStream() throws IOException {
        final TrackingInputStream inner = new TrackingInputStream("<html></html>");
        final PlaybackInputStream pbis = new PlaybackInputStream(inner);
        assertEquals(0, inner.closeCount_.get());
        pbis.close();
        assertEquals(1, inner.closeCount_.get());
    }

    @Test
    public void closePropagatesThroughFastReaders() throws IOException {
        final TrackingInputStream utf8Inner = new TrackingInputStream("<html><body>ok</body></html>");
        try (Reader r = FastSingleByteReader.forEncoding(new PlaybackInputStream(utf8Inner), "UTF-8")) {
            assertTrue(r.read() != -1);
        }
        assertEquals(1, utf8Inner.closeCount_.get());

        final TrackingInputStream cp1252Inner = new TrackingInputStream("<html><body>ok</body></html>");
        try (Reader r = FastSingleByteReader.forEncoding(new PlaybackInputStream(cp1252Inner), "Windows-1252")) {
            assertTrue(r.read() != -1);
        }
        assertEquals(1, cp1252Inner.closeCount_.get());
    }

    @Test
    public void configurationParseFileUriClosesStream(@TempDir final Path tempDir) throws Exception {
        final Path file = tempDir.resolve("sample.html");
        Files.writeString(file, "<!DOCTYPE html><html><head><meta charset='utf-8'></head><body>hi</body></html>",
                StandardCharsets.UTF_8);

        final HTMLConfiguration config = new HTMLConfiguration();
        config.parse(new XMLInputSource(null, file.toUri().toString(), null));
        // Confirm the file is freely deletable/readable after parse cleanup
        Files.delete(file);
    }

    private static final class TrackingInputStream extends InputStream {
        private final ByteArrayInputStream delegate_;
        final AtomicInteger closeCount_ = new AtomicInteger();

        TrackingInputStream(final String content) {
            delegate_ = new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public int read() {
            return delegate_.read();
        }

        @Override
        public int read(final byte[] b, final int off, final int len) {
            return delegate_.read(b, off, len);
        }

        @Override
        public void close() throws IOException {
            closeCount_.incrementAndGet();
            delegate_.close();
        }
    }
}
