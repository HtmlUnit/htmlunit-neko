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
package org.htmlunit.cyberneko.parsers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.Locale;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.DocumentImpl;
import org.junit.jupiter.api.Test;
import org.w3c.dom.DocumentFragment;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/**
 * Text handling of the {@link DOMFragmentParser}.
 *
 * @author Ronald Brill
 */
public class DOMFragmentParserTextTest {

    /** A text with entities is one node. */
    @Test
    public void entities() throws Exception {
        final DocumentImpl doc = new HTMLDocumentImpl();
        assertEquals("#text(a & b < c)b(#text(d >))#text( e)", parse(doc, "a &amp; b &lt; c<b>d &gt;</b> e"));
        assertEquals("p(#text(a &)#comment(x)#text(& b))", parse(doc, "<p>a &amp;<!--x-->&amp; b</p>"));
    }

    /** Text and CDATA sections are different nodes. */
    @Test
    public void cdata() throws Exception {
        final DocumentImpl doc = new HTMLDocumentImpl();
        final DOMFragmentParser parser = new DOMFragmentParser();
        parser.setFeature("http://cyberneko.org/html/features/scanner/cdata-sections", true);
        final DocumentFragment fragment = doc.createDocumentFragment();
        parser.parse(new InputSource(new StringReader("a&amp;<![CDATA[b]]>c<![CDATA[d]]><![CDATA[e]]>")), fragment);
        assertEquals("#text(a&)#cdata-section(b)#text(c)#cdata-section(de)", dump(fragment));
    }

    /** The text continues a text that is already in the fragment. */
    @Test
    public void fragmentWithContent() throws Exception {
        final DocumentImpl doc = new HTMLDocumentImpl();
        final DocumentFragment fragment = doc.createDocumentFragment();
        fragment.appendChild(doc.createTextNode("a"));
        new DOMFragmentParser().parse(new InputSource(new StringReader("b&amp;<i>c</i>")), fragment);
        assertEquals("#text(ab&)i(#text(c))", dump(fragment));
    }

    /** If the reading fails the content so far is there, and the document checks for errors again. */
    @Test
    public void readerFails() throws Exception {
        final DocumentImpl doc = new HTMLDocumentImpl();
        final DocumentFragment fragment = doc.createDocumentFragment();
        final DOMFragmentParser parser = new DOMFragmentParser();
        final Reader reader = new Reader() {
            private boolean done_;

            @Override
            public int read(final char[] buffer, final int offset, final int length) throws IOException {
                if (done_) {
                    throw new IOException("test");
                }
                done_ = true;
                "<p>a&amp;b".getChars(0, 10, buffer, offset);
                return 10;
            }

            @Override
            public void close() {
                // nothing to do
            }
        };
        assertThrows(IOException.class, () -> parser.parse(new InputSource(reader), fragment));
        assertEquals("p(#text(a&))", dump(fragment));
        assertTrue(doc.getStrictErrorChecking());

        // nothing is left for the next one
        assertEquals("#text(x)", parse(doc, "x"));
    }

    /** The error checking of the document is not changed. */
    @Test
    public void strictErrorChecking() throws Exception {
        final DocumentImpl doc = new HTMLDocumentImpl();
        parse(doc, "<p>x</p>");
        assertTrue(doc.getStrictErrorChecking());

        doc.setStrictErrorChecking(false);
        parse(doc, "<p>x</p>");
        assertFalse(doc.getStrictErrorChecking());
    }

    private static String parse(final DocumentImpl doc, final String html) throws Exception {
        final DocumentFragment fragment = doc.createDocumentFragment();
        new DOMFragmentParser().parse(new InputSource(new StringReader(html)), fragment);
        return dump(fragment);
    }

    private static String dump(final Node parent) {
        final StringBuilder result = new StringBuilder();
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            result.append(child.getNodeName().toLowerCase(Locale.ROOT)).append('(')
                    .append(child.getNodeValue() == null ? dump(child) : child.getNodeValue()).append(')');
        }
        return result.toString();
    }
}
