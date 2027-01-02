/*
 * Copyright (c) 2002-2009 Andy Clark, Marc Guillemot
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

import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import org.htmlunit.cyberneko.filters.DefaultFilter;
import org.htmlunit.cyberneko.filters.HTMLWriterFilter;
import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMFragmentParser;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLDocumentFilter;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;
import org.w3c.dom.DocumentFragment;
import org.w3c.dom.ProcessingInstruction;
import org.xml.sax.InputSource;

/**
 * Tests for processing instructions without using files; the tests of the browsers are part of {@link Html5LibTest}.
 *
 * @author Ronald Brill
 */
public class HTMLScannerProcessingInstructionTest {

    /** With and without question mark at the end. */
    @Test
    public void end() throws Exception {
        assertEvents("?[a][]", "<?a>", "<?a?>", "<?a >", "<?a \r\n\t\f?>");
        assertEvents("?[a][b]", "<?a b>", "<?a b?>", "<?a\r\rb?>", "<?a \n b?>");
        assertEvents("?[a][b/]", "<?a b/>");
        assertEvents("?[a][b?]", "<?a b??>");
        assertEvents("?[a][?b ? c ]", "<?a ?b ? c ?>");
        assertEvents("?[a][?b]", "<?a?b>");
        assertEvents("?[a][b\n\nc\n]", "<?a b\r\n\rc\n>");
        assertEvents("?[a][\uFFFD\uD83D\uDE00]", "<?a \u0000\uD83D\uDE00>");
        // only the whitespace of html is removed
        assertEvents("?[a][\u2003b]", "<?a \u2003b>");
    }

    @Test
    public void target() throws Exception {
        assertEvents("?[Some-Target_1][b]", "<?Some-Target_1 b>");
        assertEvents("?[_][]", "<?_>");
        assertEvents("?[php][echo \"1\";]", "<?php echo \"1\";?>");
        assertEvents("?[xmlx][]", "<?xmlx>");
    }

    /** An invalid target. */
    @Test
    public void comment() throws Exception {
        assertEvents("#[?]", "<?>");
        assertEvents("#[??]", "<??>");
        assertEvents("#[? a ?]", "<? a ?>");
        assertEvents("#[?9 ?]", "<?9 ?>");
        assertEvents("#[?=1\n2]", "<?=1\r\n2>");
        assertEvents("#[?a\uFFFDb]", "<?a\u0000b>");
        assertEvents("#[?xml:namespace prefix = o /]", "<?xml:namespace prefix = o />");
        assertEvents("#[?XML-Stylesheet href='a'?]", "<?XML-Stylesheet href='a'?>");
    }

    /** An xml declaration is only possible at the start. */
    @Test
    public void xmlDeclaration() throws Exception {
        assertEquals("", events("<?xml version='1.0'?><p>", 2048));
        assertEquals("#[?xml version='1.0'?]", events("<p><?xml version='1.0'?>", 2048));
    }

    /** A processing instruction without an end is ignored. */
    @Test
    public void endOfFile() throws Exception {
        assertEvents("", "<?", "<?a", "<?a ", "<?a\r", "<?a?", "<?a b", "<?a b?", "<?a b\r");
        assertEvents("#[?9]", "<?9");
        assertEvents("#[?a:]", "<?a:");
    }

    @Test
    public void fragmentParser() throws Exception {
        final DocumentFragment fragment = new HTMLDocumentImpl().createDocumentFragment();
        final DOMFragmentParser parser = new DOMFragmentParser();
        parser.parse(new InputSource(new StringReader("<?marker name='a b'?>")), fragment);

        final ProcessingInstruction pi = (ProcessingInstruction) fragment.getFirstChild();
        assertEquals("marker", pi.getTarget());
        assertEquals("name='a b'", pi.getData());
    }

    @Test
    public void writer() throws Exception {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final HTMLConfiguration config = new HTMLConfiguration();
        config.setProperty("http://cyberneko.org/html/properties/filters",
                new XMLDocumentFilter[] {new HTMLWriterFilter(out, "UTF-8")});
        parse(config, "<html><head></head><body><?a b < c><p>1</p></body></html>");
        assertEquals("<html><head></head><body><?a b < c?><p>1</p></body></html>",
                out.toString(StandardCharsets.UTF_8).trim());
    }

    private static void assertEvents(final String expected, final String... htmls) throws Exception {
        for (final String html : htmls) {
            for (int size = 4; size < 12; size++) {
                assertEquals(expected, events("<p>" + html, size), html + " buffer size " + size);
            }
            assertEquals(expected, events("<p>" + html, 2048), html);
        }
    }

    private static String events(final String html, final int bufferSize) throws Exception {
        final StringBuilder result = new StringBuilder();
        final HTMLConfiguration config = new HTMLConfiguration();
        config.setProperty(HTMLScanner.READER_BUFFER_SIZE, bufferSize);
        config.setDocumentHandler(new DefaultFilter() {
            @Override
            public void processingInstruction(final String target, final XMLString data, final Augmentations augs) {
                result.append("?[").append(target).append("][").append(data).append(']');
            }

            @Override
            public void comment(final XMLString text, final Augmentations augs) {
                result.append("#[").append(text).append(']');
            }

            @Override
            public void characters(final XMLString text, final Augmentations augs) {
                result.append("text[").append(text).append(']');
            }
        });
        parse(config, html);
        return result.toString();
    }

    private static void parse(final HTMLConfiguration config, final String html) throws Exception {
        config.parse(new XMLInputSource(null, "test", null, new StringReader(html), null));
    }
}
