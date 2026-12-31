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
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.xerces.util.EncodingMap;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLErrorHandler;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLParseException;
import org.junit.jupiter.api.Test;

/**
 * A document that declares UTF-16 in a {@code <meta>} tag (or in the xml declaration) is decoded
 * as UTF-8: if it were UTF-16, the declaration would not have been readable.
 *
 * @author Ronald Brill
 */
public class HTMLScannerUtf16DeclarationTest {

    private static final String TEXT = "\u00e4\u20ac";

    private final List<String> errors_ = new ArrayList<>();

    /** All labels of UTF-16. */
    @Test
    public void metaCharset() throws Exception {
        for (final String label : Arrays.asList("utf-16", "UTF-16", "utf-16le", "utf-16be", " utf-16 ", "unicode", "ucs-2")) {
            assertEquals(TEXT, parse(meta(label), StandardCharsets.UTF_8, null, false), label);
            assertEquals(Collections.emptyList(), errors_, label);
        }
    }

    /** The http-equiv variant. */
    @Test
    public void metaHttpEquiv() throws Exception {
        final String html = "<html><head><meta http-equiv='Content-Type' content='text/html; charset=utf-16'></head>"
                + "<body>" + TEXT + "</body></html>";
        assertEquals(TEXT, parse(html, StandardCharsets.UTF_8, null, false));
    }

    /** The encoding of the xml declaration. */
    @Test
    public void xmlDeclaration() throws Exception {
        final String html = "<?xml version='1.0' encoding='utf-16'?><html><body>" + TEXT + "</body></html>";
        assertEquals(TEXT, parse(html, StandardCharsets.UTF_8, null, false));
    }

    /** The given encoding is tentative, the declaration changes it. */
    @Test
    public void givenEncoding() throws Exception {
        assertEquals(TEXT, parse(meta("utf-16"), StandardCharsets.UTF_8, "iso-8859-1", false));
        assertEquals(TEXT, parse(meta("utf-16"), StandardCharsets.UTF_8, "utf-8", false));
        assertEquals(Collections.emptyList(), errors_);
    }

    /** A document that is already decoded as UTF-16 stays UTF-16. */
    @Test
    public void documentIsUtf16() throws Exception {
        assertEquals(TEXT, parse(meta("utf-16"), StandardCharsets.UTF_16LE, "utf-16le", false));
        assertEquals(TEXT, parse(meta("utf-16be"), StandardCharsets.UTF_16BE, "utf-16be", false));
        assertEquals(Collections.emptyList(), errors_);

        // BOM
        assertEquals(TEXT, parse("\uFEFF" + meta("utf-16"), StandardCharsets.UTF_16LE, null, false));
        assertEquals(TEXT, parse("\uFEFF" + meta("utf-16"), StandardCharsets.UTF_16BE, null, false));
        assertEquals(Collections.emptyList(), errors_);
    }

    /** The other translator uses the old java names (UnicodeLittle). */
    @Test
    public void encodingMapTranslator() throws Exception {
        for (final String label : Arrays.asList("utf-16", "utf-16le", "utf-16be")) {
            assertEquals(TEXT, parse(meta(label), StandardCharsets.UTF_8, null, true), label);
            assertEquals(Collections.emptyList(), errors_, label);
        }
    }

    private static String meta(final String charset) {
        return "<html><head><meta charset='" + charset + "'></head><body>" + TEXT + "</body></html>";
    }

    private String parse(final String html, final Charset charset, final String encoding,
            final boolean encodingMap) throws Exception {
        errors_.clear();
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        if (encodingMap) {
            parser.setProperty(HTMLScanner.ENCODING_TRANSLATOR, EncodingMap.INSTANCE);
        }
        parser.setFeature(HTMLScanner.REPORT_ERRORS, true);
        ((HTMLConfiguration) parser.getXMLParserConfiguration()).setErrorHandler(new XMLErrorHandler() {
            @Override
            public void warning(final String domain, final String key, final XMLParseException exception) {
                // the default encoding is used (HTML1000)
            }

            @Override
            public void error(final String domain, final String key, final XMLParseException exception) {
                if (!"HTML2000".equals(key)) {
                    errors_.add(key);
                }
            }

            @Override
            public void fatalError(final String domain, final String key, final XMLParseException exception) {
                errors_.add(key);
            }
        });
        parser.parse(new XMLInputSource(null, "test", null, new ByteArrayInputStream(html.getBytes(charset)), encoding));
        return parser.getDocument().getElementsByTagName("body").item(0).getTextContent();
    }
}
