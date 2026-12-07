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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.io.PlaybackInputStream;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLErrorHandler;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLParseException;
import org.junit.jupiter.api.Test;

/**
 * Tests for the property {@link HTMLScanner#MAX_PLAYBACK_BYTES}: how much of a byte stream is
 * kept so that a {@code <meta>} charset can change the encoding.
 *
 * @author Ronald Brill
 */
public class HTMLScannerPlaybackLimitTest {

    private static final String TEXT = "ä";

    /** A {@code <meta>} charset inside the limit changes the encoding. */
    @Test
    public void metaInsideLimit() throws Exception {
        final byte[] html = html(50);
        assertEquals(TEXT, parse(html, 1000, null));
        assertEquals(TEXT, parse(html, PlaybackInputStream.DEFAULT_MAX_PLAYBACK_BYTES, null));
    }

    /** A {@code <meta>} charset after the limit is ignored and reported. */
    @Test
    public void metaAfterLimit() throws Exception {
        final byte[] html = html(20_000);
        final List<String> errors = new ArrayList<>();
        // the default encoding windows-1252 decodes the two UTF-8 bytes
        assertEquals("Ã¤", parse(html, 10_000, errors));
        assertTrue(errors.contains("HTML1018"), errors.toString());
    }

    /** Without limit a late {@code <meta>} charset still changes the encoding. */
    @Test
    public void metaAfterLimitUnlimited() throws Exception {
        assertEquals(TEXT, parse(html(200_000), Integer.MAX_VALUE, null));
    }

    /** The default is 64 KB. */
    @Test
    public void defaultLimit() throws Exception {
        assertEquals(TEXT, parse(html(60_000), null, null));
        assertEquals("Ã¤", parse(html(80_000), null, null));
    }

    /** A char stream is not recorded, the limit does not change anything. */
    @Test
    public void charStream() throws Exception {
        final String html = new String(html(20_000), StandardCharsets.UTF_8);
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setProperty(HTMLScanner.MAX_PLAYBACK_BYTES, 100);
        parser.parse(new XMLInputSource(null, "test", null, new StringReader(html), null));
        assertEquals(TEXT, parser.getDocument().getElementsByTagName("p").item(0).getTextContent());
    }

    /** A {@code <meta>} charset after the head is ignored. */
    @Test
    public void metaAfterHead() throws Exception {
        assertEquals("\u00c3\u00a4", parse(("<html><head><!--" + "x".repeat(2000) + "--></head><body>"
                + "<meta charset='utf-8'><p>" + TEXT + "</p></body></html>").getBytes(StandardCharsets.UTF_8),
                null, null));
        assertEquals("\u00c3\u00a4", parse(("<html><head></head><body><!--" + "x".repeat(2000) + "-->"
                + "<meta charset='utf-8'><p>" + TEXT + "</p></body></html>").getBytes(StandardCharsets.UTF_8),
                null, null));
        // text ends the head
        assertEquals("\u00c3\u00a4", parse(("<html><head>text<!--" + "x".repeat(2000) + "-->"
                + "<meta charset='utf-8'><p>" + TEXT + "</p></body></html>").getBytes(StandardCharsets.UTF_8),
                null, null));
    }

    /**
     * A {@code <meta>} charset after the head is ignored also in the first 1024 bytes:
     * the body content was already reported, a replay would duplicate it.
     */
    @Test
    public void metaAfterHeadInPrescanWindow() throws Exception {
        assertEquals("\u00c3\u00a4", parse(("<html><head></head><body><div>x</div>"
                + "<meta charset='utf-8'><p>" + TEXT + "</p></body></html>").getBytes(StandardCharsets.UTF_8),
                null, null));
    }

    /** {@code </head>} does not end the head, a {@code <meta>} after it is processed like in the head. */
    @Test
    public void metaAfterHeadEndTag() throws Exception {
        assertEquals(TEXT, parse(("<html><head><!--" + "x".repeat(2000) + "--></head>"
                + "<meta charset='utf-8'><body><p>" + TEXT + "</p></body></html>").getBytes(StandardCharsets.UTF_8),
                null, null));
    }

    /** With ignore-specified-charset a {@code <meta>} charset never changes the encoding. */
    @Test
    public void ignoreSpecifiedCharset() throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setFeature(HTMLScanner.IGNORE_SPECIFIED_CHARSET, true);
        parser.parse(new XMLInputSource(null, "test", null, new ByteArrayInputStream(html(10)), "windows-1252"));
        assertEquals("\u00c3\u00a4", parser.getDocument().getElementsByTagName("p").item(0).getTextContent());
    }

    // a comment of the given size in the head, then <meta charset=utf-8> and the UTF-8 text
    private static byte[] html(final int commentSize) {
        return ("<html><head><!--" + "x".repeat(commentSize) + "--><meta charset='utf-8'></head>"
                + "<body><p>" + TEXT + "</p></body></html>").getBytes(StandardCharsets.UTF_8);
    }

    private static String parse(final byte[] html, final Integer limit, final List<String> errors) throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        if (limit != null) {
            parser.setProperty(HTMLScanner.MAX_PLAYBACK_BYTES, limit);
        }
        if (errors != null) {
            parser.setFeature(HTMLScanner.REPORT_ERRORS, true);
            ((HTMLConfiguration) parser.getXMLParserConfiguration()).setErrorHandler(new XMLErrorHandler() {
                @Override
                public void warning(final String domain, final String key, final XMLParseException exception) {
                    errors.add(key);
                }

                @Override
                public void error(final String domain, final String key, final XMLParseException exception) {
                    errors.add(key);
                }

                @Override
                public void fatalError(final String domain, final String key, final XMLParseException exception) {
                    errors.add(key);
                }
            });
        }
        parser.parse(new XMLInputSource(null, "test", null, new ByteArrayInputStream(html), null));
        return parser.getDocument().getElementsByTagName("p").item(0).getTextContent();
    }
}
