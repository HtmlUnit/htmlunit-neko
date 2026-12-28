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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMFragmentParser;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.xerces.dom.CoreDocumentImpl;
import org.htmlunit.cyberneko.xerces.parsers.AbstractDOMParser;
import org.htmlunit.cyberneko.xerces.util.XMLAttributesImpl;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.junit.jupiter.api.Test;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentFragment;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/**
 * Unit tests covering edge cases in {@link XMLAttributesImpl}, {@link DOMFragmentParser},
 * {@link AbstractDOMParser}, {@link HTMLTagBalancer} pooling, and {@link XMLString}.
 */
public class ParserOptimizationEdgeCasesTest {

    @Test
    public void xmlAttributesPoolingCopyFromAndEmptyImplementation() {
        final XMLAttributesImpl src = new XMLAttributesImpl();
        // Exceed MAX_POOL_SIZE (32) and mix plain Attribute with AttributeExt (nonNormalizedValue)
        for (int i = 0; i < 40; i++) {
            if (i % 5 == 0) {
                src.addAttribute(new QName(null, "e" + i, "e" + i, null),
                        "CDATA", "v" + i, "raw-" + i, true);
            }
            else {
                src.addAttribute("a" + i, "CDATA", "v" + i, i % 2 == 0);
            }
        }
        assertEquals(40, src.getLength());

        // Self-copy must be a no-op
        src.copyFrom(src);
        assertEquals(40, src.getLength());
        assertEquals("raw-0", src.getNonNormalizedValue(0));

        // Copy into another instance, clear, and reuse pool
        final XMLAttributesImpl dst = new XMLAttributesImpl();
        dst.copyFrom(src);
        assertEquals(40, dst.getLength());
        for (int i = 0; i < 40; i++) {
            assertEquals(src.getQName(i), dst.getQName(i));
            assertEquals(src.getValue(i), dst.getValue(i));
            assertEquals(src.isSpecified(i), dst.isSpecified(i));
            if (i % 5 == 0) {
                assertEquals("raw-" + i, dst.getNonNormalizedValue(i));
            }
        }

        // Remove all -> fills pool -> re-add fewer attributes and ensure no stale state
        dst.removeAllAttributes();
        assertEquals(0, dst.getLength());
        dst.addAttribute("fresh", "ID", "123", false);
        assertEquals(1, dst.getLength());
        assertEquals("fresh", dst.getQName(0));
        assertEquals("fresh", dst.getLocalName(0));
        assertNull(dst.getName(0).getPrefix());
        assertNull(dst.getURI(0));
        assertEquals("ID", dst.getType(0));
        assertEquals("123", dst.getValue(0));
        assertFalse(dst.isSpecified(0));

        // EmptyXMLAttributesImpl rejects new mutation methods
        assertThrows(UnsupportedOperationException.class,
                () -> XMLAttributesImpl.EmptyXMLAttributesImpl.INSTANCE.addAttribute("x", "CDATA", "y", true));
        assertThrows(UnsupportedOperationException.class,
                () -> XMLAttributesImpl.EmptyXMLAttributesImpl.INSTANCE.copyFrom(src));
    }

    @Test
    public void domFragmentParserMultiChunkTextCdataAndErrorRecovery() throws Exception {
        final DOMFragmentParser parser = new DOMFragmentParser();
        final HTMLDocumentImpl doc = new HTMLDocumentImpl();

        // Pre-populated text node + multi-chunk text (> 4096 chars) + duplicate attrs
        final String longText = "x".repeat(5000);
        final DocumentFragment frag = doc.createDocumentFragment();
        frag.appendChild(doc.createTextNode("prefix-"));
        parser.parse(new InputSource(new StringReader(longText + "<div a=\"1\" a=\"2\" b=\"3\">ok</div>")), frag);

        assertEquals("prefix-" + longText, frag.getFirstChild().getNodeValue());
        final Element div = (Element) frag.getLastChild();
        assertEquals("1", div.getAttribute("a"));
        assertEquals("3", div.getAttribute("b"));
        assertTrue(doc.getStrictErrorChecking());

        // Strict error checking must be restored even when an IOException is thrown mid-parse
        final DocumentFragment failFrag = doc.createDocumentFragment();
        final Reader failingReader = new Reader() {
            private boolean sent;

            @Override
            public int read(final char[] cbuf, final int off, final int len) throws IOException {
                if (!sent) {
                    sent = true;
                    final String s = "<div>partial text";
                    s.getChars(0, s.length(), cbuf, off);
                    return s.length();
                }
                throw new IOException("simulated failure");
            }

            @Override
            public void close() {
            }
        };
        assertThrows(IOException.class, () -> parser.parse(new InputSource(failingReader), failFrag));
        assertTrue(doc.getStrictErrorChecking());
    }

    @Test
    public void abstractDomParserUnclosedMultiChunkCdataAndReuse() throws Exception {
        // Exercise AbstractDOMParser directly for multi-chunk CDATA without endCDATA()
        final DOMParser cdataParser = new DOMParser(org.htmlunit.cyberneko.xerces.dom.DocumentImpl.class);
        cdataParser.reset();
        cdataParser.startDocument(null, "UTF-8", null, null);
        cdataParser.startElement(new QName(null, "root", "root", null),
                XMLAttributesImpl.EmptyXMLAttributesImpl.INSTANCE, null);
        cdataParser.startCDATA(null);
        cdataParser.characters(new XMLString().append("chunk1-").append("a".repeat(1000)), null);
        cdataParser.characters(new XMLString().append("chunk2-").append("b".repeat(1000)), null);
        // Intentionally omit endCDATA() before endDocument()
        cdataParser.endDocument(null);

        final Document doc = cdataParser.getDocument();
        final Node cdata = doc.getDocumentElement().getFirstChild();
        assertNotNull(cdata);
        assertEquals(Node.CDATA_SECTION_NODE, cdata.getNodeType());
        assertEquals("chunk1-" + "a".repeat(1000) + "chunk2-" + "b".repeat(1000),
                ((CDATASection) cdata).getData());

        // Reuse a DOMParser(HTMLDocumentImpl.class) across multiple parses with heavy adoption agency / formatting
        final DOMParser domParser = new DOMParser(HTMLDocumentImpl.class);
        final String adoptionHtml =
                "<html><body><a href=\"1\" class=\"c1\"><b><i><div><a href=\"2\">inner</a></div></i></b></a></body></html>";
        domParser.parse(new InputSource(new StringReader(adoptionHtml)));
        final Document doc2 = domParser.getDocument();
        assertEquals(HTMLDocumentImpl.class, doc2.getClass());
        assertEquals(3, doc2.getElementsByTagName("a").getLength());
        assertEquals("1", doc2.getElementsByTagName("a").item(0).getAttributes().getNamedItem("href").getNodeValue());
        assertEquals("2", doc2.getElementsByTagName("a").item(2).getAttributes().getNamedItem("href").getNodeValue());

        // Parse a second document on the same parser to ensure pooled Info / XMLAttributesImpl have no stale state
        domParser.parse(new InputSource(new StringReader("<html><body><a title=\"clean\">ok</a></body></html>")));
        final Document doc3 = domParser.getDocument();
        final Element a3 = (Element) doc3.getElementsByTagName("a").item(0);
        assertEquals("clean", a3.getAttribute("title"));
        assertEquals("", a3.getAttribute("href"));
        assertEquals("", a3.getAttribute("class"));

        // Verify strictErrorChecking is re-enabled on CoreDocumentImpl after endDocument()
        assertTrue(((CoreDocumentImpl) doc3).getStrictErrorChecking());
    }

    @Test
    public void xmlStringShrinkEndsWithAndStartsWithLowerCase() {
        final XMLString xs = new XMLString();
        xs.append("x".repeat(20_000));
        assertEquals(20_000, xs.length());
        xs.shrinkIfOversized(8192);
        assertEquals(0, xs.length());
        xs.append("HelloWorld");
        assertTrue(xs.endsWith(""));
        assertTrue(xs.endsWith("World"));
        assertTrue(xs.endsWith("HelloWorld"));
        assertFalse(xs.endsWith("world"));
        assertFalse(xs.endsWith("TooLongHelloWorld"));

        assertTrue(xs.startsWithLowerCase("hello"));
        assertFalse(xs.startsWithLowerCase("hella"));
        assertFalse(xs.startsWithLowerCase("helloworld!"));

        xs.clear();
        xs.append("\u00C4BC"); // ÄBC
        assertTrue(xs.startsWithLowerCase("\u00E4bc")); // äbc
        assertFalse(xs.startsWithLowerCase("\u00F6bc")); // öbc
    }
}
