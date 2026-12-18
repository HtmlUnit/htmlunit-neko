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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;

/**
 * Byte streams around the BOM detection: short inputs, partial and complete BOMs. Every
 * input is parsed with and without {@link HTMLScanner#IGNORE_SPECIFIED_CHARSET}; the
 * bytes read for the BOM detection must be played back in both cases.
 *
 * @author Ronald Brill
 */
public class HTMLScannerByteStreamTest {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final byte[] UTF16LE_BOM = {(byte) 0xFF, (byte) 0xFE};
    private static final byte[] UTF16BE_BOM = {(byte) 0xFE, (byte) 0xFF};
    private static final String TEXT = "ä€x";

    /** An empty stream gives an empty body. */
    @Test
    public void empty() throws Exception {
        assertBody("", new byte[0], null);
        assertBody("", new byte[0], "utf-8");
    }

    /** Inputs shorter than the BOM detection reads are played back completely. */
    @Test
    public void shorterThanBomDetection() throws Exception {
        assertBody("a", ascii("a"), null);
        assertBody("ab", ascii("ab"), "utf-8");
        assertBody("abc", ascii("abc"), "utf-8");
        assertBody("abcd", ascii("abcd"), "utf-8");
        assertBody("abcde", ascii("abcde"), "utf-8");
    }

    /** The first bytes of a UTF-8 BOM followed by other bytes are content. */
    @Test
    public void partialUtf8Bom() throws Exception {
        assertBody("\u00EFx", bytes(new byte[] {(byte) 0xEF}, ascii("x")), "iso-8859-1");
        assertBody("\u00EF\u00BBx", bytes(new byte[] {(byte) 0xEF, (byte) 0xBB}, ascii("x")), "iso-8859-1");
    }

    /** The first byte of a UTF-16 BOM followed by other bytes is content. */
    @Test
    public void partialUtf16Bom() throws Exception {
        assertBody("\u00FEx", bytes(new byte[] {(byte) 0xFE}, ascii("x")), "iso-8859-1");
        assertBody("\u00FFx", bytes(new byte[] {(byte) 0xFF}, ascii("x")), "iso-8859-1");
    }

    /** A BOM without content gives an empty body. */
    @Test
    public void bomOnly() throws Exception {
        assertBody("", UTF8_BOM, "iso-8859-1");
        assertBody("", UTF16LE_BOM, "utf-8");
        assertBody("", UTF16BE_BOM, "utf-8");
    }

    /** A BOM is skipped and wins over the given encoding. */
    @Test
    public void bomWinsOverGivenEncoding() throws Exception {
        assertBody("x", bytes(UTF8_BOM, ascii("x")), "iso-8859-1");
        assertBody(TEXT, bytes(UTF8_BOM, TEXT.getBytes(StandardCharsets.UTF_8)), "iso-8859-1");
        assertBody(TEXT, bytes(UTF16LE_BOM, TEXT.getBytes(StandardCharsets.UTF_16LE)), "utf-8");
        assertBody(TEXT, bytes(UTF16BE_BOM, TEXT.getBytes(StandardCharsets.UTF_16BE)), "utf-8");
    }

    /** A BOM wins over a {@code <meta>} charset too. */
    @Test
    public void bomWinsOverMeta() throws Exception {
        final String html = "<meta charset='utf-16'><p>" + TEXT;
        assertBody(TEXT, bytes(UTF8_BOM, html.getBytes(StandardCharsets.UTF_8)), "utf-8");
        assertBody(TEXT, bytes(UTF16LE_BOM, html.getBytes(StandardCharsets.UTF_16LE)), "utf-8");
    }

    /** Without a BOM the given encoding is used for content after the detected bytes. */
    @Test
    public void noBom() throws Exception {
        assertBody(TEXT, TEXT.getBytes(StandardCharsets.UTF_8), "utf-8");
        assertBody(TEXT, TEXT.getBytes(StandardCharsets.UTF_16LE), "utf-16le");
        assertBody("\u00E4x", "\u00E4x".getBytes(StandardCharsets.ISO_8859_1), "iso-8859-1");
    }

    /** Content longer than the default playback buffer of 8 KB. */
    @Test
    public void longContent() throws Exception {
        final String text = "a".repeat(20_000) + TEXT;
        assertBody(text, bytes(UTF8_BOM, text.getBytes(StandardCharsets.UTF_8)), "iso-8859-1");
        assertBody(text, text.getBytes(StandardCharsets.UTF_8), "utf-8");
    }

    private static void assertBody(final String expected, final byte[] html, final String encoding)
            throws Exception {
        assertEquals(expected, body(html, encoding, false), "ignore-specified-charset=false");
        assertEquals(expected, body(html, encoding, true), "ignore-specified-charset=true");
    }

    private static String body(final byte[] html, final String encoding, final boolean ignoreSpecifiedCharset)
            throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setFeature(HTMLScanner.IGNORE_SPECIFIED_CHARSET, ignoreSpecifiedCharset);
        parser.parse(new XMLInputSource(null, "test", null, new ByteArrayInputStream(html), encoding));
        return ((HTMLDocumentImpl) parser.getDocument()).getBody().getTextContent();
    }

    private static byte[] ascii(final String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] bytes(final byte[]... parts) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (final byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }
}
