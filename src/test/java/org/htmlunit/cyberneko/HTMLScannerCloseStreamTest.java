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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A stream opened by the parser (from the system id) has to be closed by the parser;
 * a stream provided by the caller is never closed.
 *
 * @author Ronald Brill
 */
public class HTMLScannerCloseStreamTest {

    private static final String PLAIN = "<html><body><p>x</p></body></html>";
    private static final String META = "<html><head><meta charset='iso-8859-1'></head><body>x</body></html>";
    private static final String META_REPLACEMENT =
            "<html><head><meta charset='iso-2022-kr'></head><body>x</body></html>";

    @TempDir
    private Path tempDir_;

    /** The file is closed after the parsing. */
    @Test
    public void systemId() throws Exception {
        assertFileClosed(PLAIN, null);
        assertFileClosed(PLAIN, "utf-8");
    }

    /** The file is closed if the encoding was changed by a meta tag. */
    @Test
    public void systemIdEncodingChanged() throws Exception {
        assertFileClosed(META, null);
    }

    /** The file is closed if the content is not read at all because of the replacement encoding. */
    @Test
    public void systemIdReplacementEncoding() throws Exception {
        assertFileClosed(PLAIN, "iso-2022-kr");
        assertFileClosed(META_REPLACEMENT, null);
    }

    /** The file is closed if the parsing does not start because of an unsupported encoding. */
    @Test
    public void systemIdUnsupportedEncoding() throws Exception {
        final Path file = write(PLAIN);
        assertThrows(UnsupportedEncodingException.class, () -> parseFile(file, "no-such-encoding"));
        assertClosed(file);
    }

    /** The stream of the caller stays open. */
    @Test
    public void byteStreamStaysOpen() throws Exception {
        for (final String html : new String[] {PLAIN, META, META_REPLACEMENT}) {
            assertStreamStaysOpen(html, null);
            assertStreamStaysOpen(html, "utf-8");
            assertStreamStaysOpen(html, "iso-2022-kr");
        }
    }

    /** The scanner closes the stream of the caller only if requested. */
    @Test
    public void scannerCleanup() throws Exception {
        for (final String encoding : new String[] {null, "utf-8", "iso-2022-kr"}) {
            final TrackingInputStream stream = new TrackingInputStream(PLAIN);
            final HTMLConfiguration config = new HTMLConfiguration();
            final HTMLScanner scanner = new HTMLScanner(config);
            scanner.reset(config);
            scanner.setInputSource(new XMLInputSource(null, "test", null, stream, encoding));

            scanner.cleanup(false);
            assertEquals(0, stream.closed_);

            scanner.cleanup(true);
            assertEquals(1, stream.closed_);
        }
    }

    private void assertFileClosed(final String html, final String encoding) throws IOException {
        final Path file = write(html);
        parseFile(file, encoding);
        assertClosed(file);
    }

    private static void assertStreamStaysOpen(final String html, final String encoding) throws IOException {
        final TrackingInputStream stream = new TrackingInputStream(html);
        new HTMLConfiguration().parse(new XMLInputSource(null, "test", null, stream, encoding));
        assertEquals(0, stream.closed_);
    }

    private Path write(final String html) throws IOException {
        final Path file = Files.createTempFile(tempDir_, "close", ".html");
        Files.write(file, html.getBytes(StandardCharsets.US_ASCII));
        return file;
    }

    private static void parseFile(final Path file, final String encoding) throws IOException {
        final XMLInputSource source = new XMLInputSource(null, file.toUri().toString(), null);
        source.setEncoding(encoding);
        new HTMLConfiguration().parse(source);
    }

    /**
     * Linux lists the open files of the process; Windows refuses to delete an open file.
     */
    private static void assertClosed(final Path file) throws IOException {
        final Path openFiles = Paths.get("/proc/self/fd");
        if (Files.isDirectory(openFiles)) {
            final Path expected = file.toRealPath();
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(openFiles)) {
                for (final Path openFile : stream) {
                    assertFalse(expected.equals(readLink(openFile)), "File is still open");
                }
            }
        }
        assertTrue(Files.deleteIfExists(file));
    }

    private static Path readLink(final Path link) {
        try {
            return Files.readSymbolicLink(link);
        }
        catch (final IOException e) {
            // closed in the meantime
            return null;
        }
    }

    private static final class TrackingInputStream extends ByteArrayInputStream {
        private int closed_;

        TrackingInputStream(final String content) {
            super(content.getBytes(StandardCharsets.US_ASCII));
        }

        @Override
        public void close() {
            closed_++;
        }
    }
}
