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
import java.nio.charset.StandardCharsets;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;

/**
 * The encoding given with the {@link XMLInputSource} compared with a BOM and a {@code <meta>} charset.
 * Documents with a BOM and without a given encoding are covered by the files in testfiles/meta/bom.
 *
 * @author Ronald Brill
 */
public class HTMLScannerEncodingTest {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final String TEXT = "ä€";

    /** A BOM is certain and wins over the given encoding (HTML spec, encoding sniffing). */
    @Test
    public void bomWinsOverGivenEncoding() throws Exception {
        final byte[] html = withUtf8Bom("<p>" + TEXT + "</p>");
        assertEquals(TEXT, parse(html, "iso-8859-1", false));
        assertEquals(TEXT, parse(html, "windows-1252", false));
    }

    /** A BOM is certain, neither the given encoding nor a {@code <meta>} charset changes it. */
    @Test
    public void bomWinsOverGivenEncodingAndMeta() throws Exception {
        final byte[] html = withUtf8Bom("<meta charset='iso-8859-1'><p>" + TEXT + "</p>");
        assertEquals(TEXT, parse(html, "iso-8859-1", false));
        assertEquals(TEXT, parse(html, null, false));
    }

    /**
     * Without a BOM the given encoding is tentative, a {@code <meta>} charset still changes it.
     * HtmlUnit relies on this when its own sniffing was not certain.
     */
    @Test
    public void givenEncodingIsTentative() throws Exception {
        final byte[] html = ("<meta charset='iso-8859-1'><p>" + TEXT.charAt(0) + "</p>")
                                .getBytes(StandardCharsets.ISO_8859_1);
        assertEquals("ä", parse(html, "utf-8", false));
    }

    /** With ignore-specified-charset the given encoding is certain. */
    @Test
    public void givenEncodingIsCertainWithIgnoreSpecifiedCharset() throws Exception {
        final byte[] html = ("<meta charset='iso-8859-1'><p>" + TEXT + "</p>").getBytes(StandardCharsets.UTF_8);
        assertEquals(TEXT, parse(html, "utf-8", true));
    }

    /** A BOM still takes precedence when the given encoding is certain. */
    @Test
    public void bomWithIgnoreSpecifiedCharset() throws Exception {
        final byte[] html = withUtf8Bom("<p>" + TEXT + "</p>");
        assertEquals(TEXT, parse(html, "iso-8859-1", true));
    }

    /** The first {@code <meta>} charset makes the encoding certain, a second one is ignored. */
    @Test
    public void secondMetaIsIgnored() throws Exception {
        final byte[] html = ("<meta charset='utf-8'><meta charset='iso-8859-1'><p>" + TEXT + "</p>")
                                .getBytes(StandardCharsets.UTF_8);
        // the first one confirms the encoding
        assertEquals(TEXT, parse(html, "utf-8", false));
        // the first one changes the encoding
        assertEquals(TEXT, parse(html, "windows-1252", false));
        assertEquals(TEXT, parse(html, null, false));
    }

    /** The same with http-equiv. */
    @Test
    public void secondMetaHttpEquivIsIgnored() throws Exception {
        final byte[] html = ("<meta http-equiv='content-type' content='text/html; charset=utf-8'>"
                                + "<meta http-equiv='content-type' content='text/html; charset=iso-8859-1'>"
                                + "<p>" + TEXT + "</p>").getBytes(StandardCharsets.UTF_8);
        assertEquals(TEXT, parse(html, "utf-8", false));
        assertEquals(TEXT, parse(html, null, false));
    }

    /** A {@code <meta>} without a usable charset does not make the encoding certain. */
    @Test
    public void metaWithoutCharsetIsNotCertain() throws Exception {
        final byte[] html = ("<meta name='viewport' content='width=1'>"
                                + "<meta http-equiv='content-type' content='text/html'>"
                                + "<meta charset='utf-8'><p>" + TEXT + "</p>").getBytes(StandardCharsets.UTF_8);
        assertEquals(TEXT, parse(html, "windows-1252", false));
    }

    /** The encoding of the xml declaration is not certain, the {@code <meta>} charset wins. */
    @Test
    public void metaWinsOverSameEncodingInXmlDeclaration() throws Exception {
        final byte[] html = ("<?xml version='1.0' encoding='utf-8'?><html><head>"
                                + "<meta charset='iso-8859-1'></head><body><p>" + TEXT.charAt(0) + "</p></body></html>")
                                .getBytes(StandardCharsets.ISO_8859_1);
        assertEquals("ä", parse(html, "utf-8", false));
    }

    /** The charset attribute wins over http-equiv (HTML spec). */
    @Test
    public void metaCharsetWinsOverHttpEquiv() throws Exception {
        final byte[] html = ("<meta http-equiv='content-type' content='text/html; charset=iso-8859-1' charset='utf-8'>"
                                + "<p>" + TEXT + "</p>").getBytes(StandardCharsets.UTF_8);
        assertEquals(TEXT, parse(html, null, false));
    }

    /** All notations of the charset inside the content attribute. */
    @Test
    public void metaHttpEquivContent() throws Exception {
        for (final String content : new String[] {"text/html; charset=utf-8", "text/html;charset = utf-8;x=y",
            "text/html; charset='utf-8'", "charset utf charset=utf-8 x", "text/html; CHARSET=UTF-8"}) {
            final byte[] html = ("<meta http-equiv='content-type' content=\"" + content + "\"><p>" + TEXT + "</p>")
                                    .getBytes(StandardCharsets.UTF_8);
            assertEquals(TEXT, parse(html, null, false), content);
        }

        // a quote without its end
        final byte[] html = ("<meta http-equiv='content-type' content=\"charset='utf-8\"><p>\u00e4</p>")
                                .getBytes(StandardCharsets.ISO_8859_1);
        assertEquals("\u00e4", parse(html, null, false));
    }

    private static byte[] withUtf8Bom(final String html) {
        final byte[] content = html.getBytes(StandardCharsets.UTF_8);
        final byte[] bytes = new byte[UTF8_BOM.length + content.length];
        System.arraycopy(UTF8_BOM, 0, bytes, 0, UTF8_BOM.length);
        System.arraycopy(content, 0, bytes, UTF8_BOM.length, content.length);
        return bytes;
    }

    private static String parse(final byte[] html, final String encoding, final boolean ignoreSpecifiedCharset)
            throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setFeature(HTMLScanner.IGNORE_SPECIFIED_CHARSET, ignoreSpecifiedCharset);
        parser.parse(new XMLInputSource(null, "test", null, new ByteArrayInputStream(html), encoding));
        return parser.getDocument().getElementsByTagName("p").item(0).getTextContent();
    }
}
