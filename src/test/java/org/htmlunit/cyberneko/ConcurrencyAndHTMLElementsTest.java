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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.ByteArrayInputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.io.FastSingleByteReader;
import org.htmlunit.cyberneko.parsers.DOMFragmentParser;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.parsers.SAXParser;
import org.htmlunit.cyberneko.util.NameSymbolTable;
import org.htmlunit.cyberneko.xerces.util.StandardEncodingTranslator;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentFragment;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Concurrency and {@link HTMLElements#setElement(HTMLElements.Element)} isolation tests.
 */
public class ConcurrencyAndHTMLElementsTest {

    private static final String SAMPLE_HTML =
            "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>Test</title></head>"
            + "<body><div id=\"main\" class=\"box\" data-x=\"1\">"
            + "<p>Hello &amp; <b>world <i>nested</b> text</i></p>"
            + "<a href=\"/1\">one<div><a href=\"/2\">two</a></div></a>"
            + "<table><tr><td>A</td><td>B</td></tr></table>"
            + "<custom-widget attr=\"val\">body</custom-widget>"
            + "</div></body></html>";

    @Test
    public void setElementIsolationAndCustomParents() {
        final HTMLElements defaultElements = new HTMLElements();
        final HTMLElements customElements = new HTMLElements();

        final short customCode = (short) (HTMLElements.UNKNOWN + 1);
        final HTMLElements.Element custom = new HTMLElements.Element(
                customCode, "MYCUSTOM", HTMLElements.Element.INLINE, HTMLElements.BODY, null);
        customElements.setElement(custom);

        assertSame(custom, customElements.getElement("mycustom"));
        assertSame(custom, customElements.getElement("MYCUSTOM"));
        assertSame(custom, customElements.getElement("MyCustom"));
        assertNotNull(custom.parent);
        assertEquals(1, custom.parent.length);
        assertEquals(HTMLElements.BODY, custom.parent[0].code);

        // Default instance must remain unaffected
        assertEquals(HTMLElements.UNKNOWN, defaultElements.getElement("mycustom").code);
        assertNotSame(custom, defaultElements.getElement("mycustom"));

        // Overriding an existing element must only affect the customized instance
        final HTMLElements.Element customDiv = new HTMLElements.Element(
                HTMLElements.DIV, "DIV", HTMLElements.Element.CONTAINER, HTMLElements.BODY, null);
        customElements.setElement(customDiv);
        assertSame(customDiv, customElements.getElement("div"));
        assertNotSame(customDiv, defaultElements.getElement("div"));
    }

    @Test
    public void concurrentParsingSharingDefaultAndCustomHtmlElements() throws Exception {
        final HTMLElements sharedDefault = new HTMLElements();
        final HTMLElements sharedCustom = new HTMLElements();
        sharedCustom.setElement(new HTMLElements.Element(
                (short) (HTMLElements.UNKNOWN + 1), "CUSTOM-WIDGET",
                HTMLElements.Element.INLINE, HTMLElements.BODY, null));

        final String expectedDom = serializeTree(parseDom(sharedDefault, SAMPLE_HTML));
        final String expectedCustomDom = serializeTree(parseDom(sharedCustom, SAMPLE_HTML));
        final String expectedFragment = serializeTree(parseFragment(sharedDefault, SAMPLE_HTML));
        final int expectedSaxCount = countSaxElements(sharedDefault, SAMPLE_HTML);

        final int threads = 8;
        final int iterations = 150;
        final ExecutorService pool = Executors.newFixedThreadPool(threads);
        final CountDownLatch startLatch = new CountDownLatch(1);
        final List<Future<Void>> futures = new ArrayList<>();

        try {
            for (int t = 0; t < threads; t++) {
                final int threadId = t;
                futures.add(pool.submit(() -> {
                    startLatch.await();
                    for (int i = 0; i < iterations; i++) {
                        if ((threadId + i) % 3 == 0) {
                            final Document doc = parseDom(sharedDefault, SAMPLE_HTML);
                            assertEquals(expectedDom, serializeTree(doc));
                        }
                        else if ((threadId + i) % 3 == 1) {
                            final Document doc = parseDom(sharedCustom, SAMPLE_HTML);
                            assertEquals(expectedCustomDom, serializeTree(doc));
                        }
                        else {
                            final DocumentFragment frag = parseFragment(sharedDefault, SAMPLE_HTML);
                            assertEquals(expectedFragment, serializeTree(frag));
                        }
                        assertEquals(expectedSaxCount, countSaxElements(sharedDefault, SAMPLE_HTML));
                    }
                    return null;
                }));
            }

            startLatch.countDown();
            for (final Future<Void> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        }
        finally {
            pool.shutdownNow();
            pool.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    @Test
    public void concurrentSetElementPublicationAndSharedStatics() throws Exception {
        final HTMLElements shared = new HTMLElements();
        final int threads = 8;
        final int iterations = 500;
        final ExecutorService pool = Executors.newFixedThreadPool(threads);
        final CountDownLatch startLatch = new CountDownLatch(1);
        final List<Future<Void>> futures = new ArrayList<>();

        try {
            // One writer repeatedly calling setElement(), readers concurrently querying getElement()
            futures.add(pool.submit(() -> {
                startLatch.await();
                for (int i = 0; i < iterations; i++) {
                    final HTMLElements.Element custom = new HTMLElements.Element(
                            (short) (HTMLElements.UNKNOWN + 1), "X-TAG",
                            HTMLElements.Element.INLINE, HTMLElements.BODY, null);
                    shared.setElement(custom);
                }
                return null;
            }));

            for (int t = 1; t < threads; t++) {
                futures.add(pool.submit(() -> {
                    startLatch.await();
                    final NameSymbolTable localTable = new NameSymbolTable();
                    final char[] divChars = "div".toCharArray();
                    final int divHash = "div".hashCode();
                    for (int i = 0; i < iterations; i++) {
                        // Read from concurrently-updated HTMLElements via volatile map
                        final HTMLElements.Element div = shared.getElement("div");
                        assertEquals(HTMLElements.DIV, div.code);
                        final HTMLElements.Element mixed = shared.getElement("DiV");
                        assertEquals(HTMLElements.DIV, mixed.code);

                        // Static tables: HTMLDocumentImpl, StandardEncodingTranslator, FastSingleByteReader, NameSymbolTable
                        final HTMLDocumentImpl doc = new HTMLDocumentImpl();
                        final String tag = i % 2 == 0 ? "div" : "DiV";
                        final Element el = doc.createElement(tag);
                        assertEquals("HTMLDivElementImpl", el.getClass().getSimpleName());
                        assertEquals("href", doc.createAttribute("HREF").getName());

                        assertEquals("utf-8", StandardEncodingTranslator.INSTANCE.encodingNameFromLabel("utf-8"));
                        assertEquals("windows-1252",
                                StandardEncodingTranslator.INSTANCE.encodingNameFromLabel("  ISO-8859-1 "));

                        assertEquals("div", localTable.internName(divChars, 0, 3, divHash));

                        try (Reader r = FastSingleByteReader.forEncoding(
                                new ByteArrayInputStream(new byte[] {(byte) 0x80}), "Windows-1252")) {
                            assertEquals('\u20AC', r.read());
                        }
                    }
                    return null;
                }));
            }

            startLatch.countDown();
            for (final Future<Void> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        }
        finally {
            pool.shutdownNow();
            pool.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private static int countSaxElements(final HTMLElements elements, final String html) throws Exception {
        final SAXParser sax = new SAXParser(new HTMLElements.HTMLElementsWithCache(elements));
        final int[] count = {0};
        sax.setContentHandler(new DefaultHandler() {
            @Override
            public void startElement(final String uri, final String localName,
                    final String qName, final Attributes attributes) {
                count[0]++;
            }
        });
        sax.parse(new InputSource(new StringReader(html)));
        return count[0];
    }

    private static Document parseDom(final HTMLElements elements, final String html) throws Exception {
        final DOMParser parser = new DOMParser(new HTMLElements.HTMLElementsWithCache(elements),
                HTMLDocumentImpl.class);
        parser.parse(new InputSource(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8))));
        return parser.getDocument();
    }

    private static DocumentFragment parseFragment(final HTMLElements elements, final String html) throws Exception {
        final DOMFragmentParser parser = new DOMFragmentParser(new HTMLElements.HTMLElementsWithCache(elements));
        final HTMLDocumentImpl doc = new HTMLDocumentImpl();
        final DocumentFragment frag = doc.createDocumentFragment();
        parser.parse(new InputSource(new StringReader(html)), frag);
        return frag;
    }

    private static String serializeTree(final Node node) {
        final StringBuilder sb = new StringBuilder();
        appendNode(node, sb);
        return sb.toString();
    }

    private static void appendNode(final Node node, final StringBuilder sb) {
        sb.append('(').append(node.getNodeType()).append(':').append(node.getNodeName());
        if (node.getNodeValue() != null) {
            sb.append('=').append(node.getNodeValue());
        }
        if (node.hasAttributes()) {
            for (int i = 0; i < node.getAttributes().getLength(); i++) {
                final Node attr = node.getAttributes().item(i);
                sb.append('[').append(attr.getNodeName()).append('=').append(attr.getNodeValue()).append(']');
            }
        }
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            appendNode(child, sb);
        }
        sb.append(')');
    }
}
