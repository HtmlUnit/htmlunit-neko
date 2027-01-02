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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.htmlunit.cyberneko.filters.DefaultFilter;
import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.io.PlaybackInputStream;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.util.MiniStack;
import org.htmlunit.cyberneko.util.SystemIdResolver;
import org.htmlunit.cyberneko.xerces.dom.AttrImpl;
import org.htmlunit.cyberneko.xerces.dom.AttrNSImpl;
import org.htmlunit.cyberneko.xerces.dom.CoreDocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.DocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.NamedNodeMapImpl;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLDocumentFilter;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Attr;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

/**
 * Regression tests for edge cases uncovered during the final correctness review
 * of scanner buffer recycling, {@link MiniStack} reset/clear semantics,
 * {@link AttrImpl} DTD type side-table lifecycle, and {@link DOMParser} caching.
 */
public class OptimizationCorrectnessReviewTest {

    @Test
    public void reusedScannerIgnoresStaleDelimitersBeyondPartialReadLength() throws Exception {
        final List<String> chunks = new ArrayList<>();
        final HTMLConfiguration config = new HTMLConfiguration();
        config.setProperty("http://cyberneko.org/html/properties/filters",
                new XMLDocumentFilter[] {
                    new DefaultFilter() {
                        @Override
                        public void characters(final XMLString text, final Augmentations augs) {
                            chunks.add(text.toString());
                        }
                    }
                });

        // Parse 1 leaves '<' at buf[2] and '&' at buf[4] in the recycled 616-char buffer
        config.parse(new XMLInputSource(null, null, null,
                new StringReader("  <a>&amp;</a>"), null));
        chunks.clear();

        // Parse 2 supplies a partial first read of 2 chars ("He") followed by "llo world":
        // neither buf[2] == '<' nor buf[4] == '&' from Parse 1 may split the text run.
        try (Reader partialReader = new PartialChunkReader("Hello world", new int[] {2, 2, 7})) {
            config.parse(new XMLInputSource(null, null, null, partialReader, null));
        }
        assertEquals(List.of("Hello world"), chunks);

        // Also verify byte-stream BOM pushback partial read (2-byte pushback on UTF-8 stream)
        config.parse(new XMLInputSource(null, null, null,
                new StringReader("  <p>x</p>"), null));
        chunks.clear();
        config.parse(new XMLInputSource(null, null, null,
                new ByteArrayInputStream("Hello world".getBytes(StandardCharsets.UTF_8)), "UTF-8"));
        assertEquals(List.of("Hello world"), chunks);
    }

    @Test
    public void miniStackClearDropsReferencesAfterReset() throws Exception {
        final MiniStack<Object> stack = new MiniStack<>();
        stack.push(new Object());
        stack.push(new Object());
        stack.push(new Object());

        // reset() leaves backing slots populated for fast reuse, then clear() must wipe them
        stack.reset();
        stack.push(new Object());
        stack.clear();

        final Field elementsField = MiniStack.class.getDeclaredField("elements_");
        elementsField.setAccessible(true);
        final Object[] backing = (Object[]) elementsField.get(stack);
        for (int i = 0; i < backing.length; i++) {
            assertNull(backing[i], "slot " + i + " should be null after clear()");
        }
    }

    @Test
    public void attrTypePreservedAcrossCloneAdoptAndRename() {
        final CoreDocumentImpl doc1 = new DocumentImpl();
        final Element root = doc1.createElement("section");
        final Element el = doc1.createElement("div");
        root.appendChild(el);
        final AttrImpl attr = (AttrImpl) doc1.createAttribute("id");
        attr.setValue("main");
        attr.setType("ID");
        el.setAttributeNode(attr);

        assertEquals("ID", attr.getSchemaTypeInfo().getTypeName());
        assertEquals("http://www.w3.org/TR/REC-xml", attr.getSchemaTypeInfo().getTypeNamespace());

        // 1. cloneNode preserves DTD type
        final AttrImpl cloned = (AttrImpl) attr.cloneNode(true);
        assertEquals("ID", cloned.getSchemaTypeInfo().getTypeName());

        // 2. adoptNode of ancestor subtree into a second document migrates DTD type
        final CoreDocumentImpl doc2 = new DocumentImpl();
        doc2.adoptNode(root);
        assertEquals(doc2, attr.getOwnerDocument());
        assertEquals("ID", attr.getSchemaTypeInfo().getTypeName());

        // 3. renameNode to a namespaced attribute transfers DTD type to replacement AttrNSImpl
        final Attr renamed = (Attr) doc2.renameNode(attr, "urn:test", "p:id");
        assertInstanceOf(AttrNSImpl.class, renamed);
        assertEquals("ID", renamed.getSchemaTypeInfo().getTypeName());
        assertNull(attr.getSchemaTypeInfo().getTypeName());
    }

    @Test
    public void directProtectedDocumentClassReassignmentInvalidatesCachedCtor() throws Exception {
        final SwitchableDomParser parser = new SwitchableDomParser();
        parser.parse(new InputSource(new StringReader("<p>one</p>")));
        assertEquals(CustomDocumentSubClass.class, parser.getDocument().getClass());

        parser.switchToPlainDocumentImplDirectly();
        parser.parse(new InputSource(new StringReader("<p>two</p>")));
        final Document second = parser.getDocument();
        assertEquals(DocumentImpl.class, second.getClass());
    }

    @Test
    public void cdataCoalescingIgnoresEmptyIntermediateChunks() throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.reset();
        parser.startDocument(null, "UTF-8", null, null);
        parser.startElement(new QName(null, "DIV", "DIV", null),
                new org.htmlunit.cyberneko.xerces.util.XMLAttributesImpl(), null);
        parser.startCDATA(null);
        parser.characters(new XMLString("hel".toCharArray(), 0, 3), null);
        parser.characters(new XMLString(new char[0], 0, 0), null);
        parser.characters(new XMLString("lo".toCharArray(), 0, 2), null);
        parser.endCDATA(null);
        parser.endElement(new QName(null, "DIV", "DIV", null), null);
        parser.endDocument(null);

        final Element div = (Element) parser.getDocument().getFirstChild();
        final CDATASection cdata = assertInstanceOf(CDATASection.class, div.getFirstChild());
        assertEquals("hello", cdata.getData());
    }

    @Test
    public void unclosedMultiChunkCdataPreservedAcrossEndElements() throws Exception {
        final DOMParser parser = new DOMParser(DocumentImpl.class);
        parser.reset();
        parser.startDocument(null, "UTF-8", null, null);
        final QName htmlQName = new QName(null, "html", "html", null);
        final QName bodyQName = new QName(null, "body", "body", null);
        final QName divQName = new QName(null, "div", "div", null);
        final QName spanQName = new QName(null, "span", "span", null);
        final QName bQName = new QName(null, "b", "b", null);
        final org.htmlunit.cyberneko.xerces.util.XMLAttributesImpl emptyAttrs =
                new org.htmlunit.cyberneko.xerces.util.XMLAttributesImpl();

        parser.startElement(htmlQName, emptyAttrs, null);
        parser.startElement(bodyQName, emptyAttrs, null);
        parser.startElement(divQName, emptyAttrs, null);
        parser.startCDATA(null);
        parser.characters(new XMLString("chunk1-".toCharArray(), 0, 7), null);
        parser.characters(new XMLString("chunk2".toCharArray(), 0, 6), null);
        // Omit endCDATA() before closing elements and opening a sibling
        parser.endElement(divQName, null);

        parser.startElement(spanQName, emptyAttrs, null);
        // Omit endCDATA() before comment, processingInstruction, back-to-back startCDATA, and child startElement
        parser.startCDATA(null);
        parser.characters(new XMLString("c1-".toCharArray(), 0, 3), null);
        parser.characters(new XMLString("c2".toCharArray(), 0, 2), null);
        parser.comment(new XMLString("note".toCharArray(), 0, 4), null);
        parser.startCDATA(null);
        parser.characters(new XMLString("p1-".toCharArray(), 0, 3), null);
        parser.characters(new XMLString("p2".toCharArray(), 0, 2), null);
        parser.processingInstruction("pi", new XMLString("data".toCharArray(), 0, 4), null);
        parser.startCDATA(null);
        parser.characters(new XMLString("s1-".toCharArray(), 0, 3), null);
        parser.characters(new XMLString("s2".toCharArray(), 0, 2), null);
        parser.startCDATA(null);
        parser.characters(new XMLString("e1-".toCharArray(), 0, 3), null);
        parser.characters(new XMLString("e2".toCharArray(), 0, 2), null);
        parser.startElement(bQName, emptyAttrs, null);
        parser.endElement(bQName, null);
        parser.endElement(spanQName, null);
        parser.endElement(bodyQName, null);
        parser.endElement(htmlQName, null);
        parser.endDocument(null);

        final Element body = (Element) parser.getDocument().getDocumentElement().getFirstChild();
        final Element div = (Element) body.getFirstChild();
        final CDATASection cdata = assertInstanceOf(CDATASection.class, div.getFirstChild());
        assertEquals("chunk1-chunk2", cdata.getData());

        final Element span = assertInstanceOf(Element.class, div.getNextSibling());
        assertEquals("span", span.getNodeName());
        assertEquals("c1-c2", assertInstanceOf(CDATASection.class, span.getChildNodes().item(0)).getData());
        assertEquals("note", span.getChildNodes().item(1).getNodeValue());
        assertEquals("p1-p2", assertInstanceOf(CDATASection.class, span.getChildNodes().item(2)).getData());
        assertEquals("pi", span.getChildNodes().item(3).getNodeName());
        assertEquals("s1-s2", assertInstanceOf(CDATASection.class, span.getChildNodes().item(4)).getData());
        assertEquals("e1-e2", assertInstanceOf(CDATASection.class, span.getChildNodes().item(5)).getData());
        assertEquals("b", span.getChildNodes().item(6).getNodeName());
    }

    @Test
    public void cloneContentFromEmptyMapClearsPopulatedDestinationMap() {
        final DocumentImpl doc = new DocumentImpl();
        final Element srcEl = doc.createElement("src");
        final Element dstEl = doc.createElement("dst");
        dstEl.setAttribute("a", "1");
        dstEl.setAttribute("b", "2");

        final ExposedNamedNodeMap emptySrc = new ExposedNamedNodeMap(doc);
        final ExposedNamedNodeMap populatedDst = new ExposedNamedNodeMap(doc);
        populatedDst.setNamedItem(doc.createAttribute("x"));
        populatedDst.setNamedItem(doc.createAttribute("y"));
        assertEquals(2, populatedDst.getLength());

        populatedDst.copyFrom(emptySrc);
        assertEquals(0, populatedDst.getLength());
        assertNull(populatedDst.getNamedItem("x"));
        assertEquals(0, srcEl.getAttributes().getLength());
    }

    @Test
    public void setElementOrderIndependentCustomParentsAndBuiltinParentOverride() {
        final HTMLElements defaultElements = new HTMLElements();
        final HTMLElements customElements = new HTMLElements();

        // 1. Register custom child referencing custom parent BEFORE custom parent is registered
        final short parentCode = (short) (HTMLElements.UNKNOWN + 10);
        final short childCode = (short) (HTMLElements.UNKNOWN + 11);
        final HTMLElements.Element customChild = new HTMLElements.Element(
                childCode, "X-CHILD", HTMLElements.Element.INLINE, parentCode, null);
        final HTMLElements.Element customParent = new HTMLElements.Element(
                parentCode, "X-PARENT", HTMLElements.Element.CONTAINER, HTMLElements.BODY, null);

        customElements.setElement(customChild);
        // Before customParent is registered, isParent must return false rather than throw NPE
        assertFalse(customChild.isParent(customParent));
        assertSame(customChild, customElements.getElement("x-child"));

        customElements.setElement(customParent);
        assertSame(customParent, customElements.getElement("x-parent"));
        assertSame(customParent, customChild.parent[0]);
        assertTrue(customChild.isParent(customParent));

        // 2. Override built-in container elements (UL and BODY) and verify dependent children
        //    and unknown elements rebind to the overridden instances without mutating defaults
        final HTMLElements.Element defaultUl = defaultElements.getElement("ul");
        final HTMLElements.Element defaultBody = defaultElements.getElement("body");

        final HTMLElements.Element customUl = new HTMLElements.Element(
                HTMLElements.UL, "UL", HTMLElements.Element.CONTAINER, HTMLElements.BODY, null);
        final HTMLElements.Element customBody = new HTMLElements.Element(
                HTMLElements.BODY, "BODY", HTMLElements.Element.CONTAINER, HTMLElements.HTML, null);

        customElements.setElement(customUl);
        customElements.setElement(customBody);

        assertSame(customUl, customElements.getElement("ul"));
        assertSame(customBody, customElements.getElement("li").parent[0]);
        assertSame(customUl, customElements.getElement("li").parent[1]);
        assertSame(customBody, customElements.getElement("ul").parent[0]);
        assertSame(customBody, customElements.getElement("div").parent[0]);
        assertSame(customBody, customElements.getElement("unknown-widget").parent[0]);

        // Default HTMLElements instance must remain completely untouched
        assertSame(defaultBody, defaultElements.getElement("li").parent[0]);
        assertSame(defaultUl, defaultElements.getElement("li").parent[1]);
        assertSame(defaultBody, defaultElements.getElement("div").parent[0]);
        assertSame(defaultBody, defaultElements.getElement("unknown-widget").parent[0]);
    }

    @Test
    public void playbackInputStreamAndFastCharsetReadersEnforceReadBoundsContract() throws Exception {
        final byte[] htmlBytes = "<html>".getBytes(StandardCharsets.UTF_8);
        try (PlaybackInputStream pis = new PlaybackInputStream(new ByteArrayInputStream(htmlBytes))) {
            pis.detectBomEncoding(new String[2]);
            assertTrue(pis.canPlayback());

            assertThrows(NullPointerException.class, () -> pis.read(null, 0, 0));
            assertThrows(NullPointerException.class, () -> pis.read(null, 0, 1));
            assertThrows(IndexOutOfBoundsException.class, () -> pis.read(new byte[4], -1, 0));
            assertThrows(IndexOutOfBoundsException.class, () -> pis.read(new byte[4], 5, 0));
            assertThrows(IndexOutOfBoundsException.class, () -> pis.read(new byte[4], 0, -1));
            assertThrows(IndexOutOfBoundsException.class, () -> pis.read(new byte[4], 2, 3));

            // Pending BOM-probe bytes and playback capability must remain intact after rejected reads
            assertTrue(pis.canPlayback());
            final byte[] out = new byte[6];
            assertEquals(0, pis.read(out, 6, 0));
            final int n = pis.read(out, 0, out.length);
            assertEquals(6, n);
            assertEquals("<html>", new String(out, StandardCharsets.UTF_8));
            assertTrue(pis.canPlayback());
        }

        final String[] encodings = {
            "ISO-8859-1", "US-ASCII", "Windows-1252", "UTF-8", "UnicodeBigUnmarked", "UnicodeLittleUnmarked"
        };
        for (final String enc : encodings) {
            final byte[] sample = enc.contains("Big")
                    ? new byte[] {0, 'O', 0, 'K'}
                    : enc.contains("Little")
                        ? new byte[] {'O', 0, 'K', 0}
                        : new byte[] {'O', 'K'};
            try (Reader reader = FastCharsetReaders.tryCreate(new ByteArrayInputStream(sample), enc, null)) {
                assertThrows(NullPointerException.class, () -> reader.read(null, 0, 0), enc);
                assertThrows(NullPointerException.class, () -> reader.read(null, 0, -1), enc);
                assertThrows(IndexOutOfBoundsException.class, () -> reader.read(new char[4], -1, 0), enc);
                assertThrows(IndexOutOfBoundsException.class, () -> reader.read(new char[4], 5, 0), enc);
                assertThrows(IndexOutOfBoundsException.class, () -> reader.read(new char[4], 0, -1), enc);
                assertThrows(IndexOutOfBoundsException.class, () -> reader.read(new char[4], 2, 3), enc);

                final char[] cbuf = new char[4];
                assertEquals(0, reader.read(cbuf, 4, 0), enc);
                assertEquals(2, reader.read(cbuf, 0, cbuf.length), enc);
                assertEquals("OK", new String(cbuf, 0, 2), enc);
            }
        }
    }

    @Test
    public void systemIdResolverFastPathNormalizesUserDirDotSegments() {
        final String origUserDir = System.getProperty("user.dir");
        try {
            System.setProperty("user.dir", origUserDir + "/nested/..");
            final String fastParentDot = SystemIdResolver.expandSystemId("simple.html", null);
            final String slowParentDot = SystemIdResolver.expandSystemId("a/../simple.html", null);
            assertEquals(slowParentDot, fastParentDot);
            assertFalse(fastParentDot.contains("/nested/.."), fastParentDot);

            System.setProperty("user.dir", origUserDir + "/.");
            final String fastSingleDot = SystemIdResolver.expandSystemId("simple.html", null);
            final String slowSingleDot = SystemIdResolver.expandSystemId("./simple.html", null);
            assertEquals(slowSingleDot, fastSingleDot);
            assertFalse(fastSingleDot.contains("/./"), fastSingleDot);
        }
        finally {
            System.setProperty("user.dir", origUserDir);
            SystemIdResolver.expandSystemId("restore.html", null);
        }
    }

    public static final class CustomDocumentSubClass extends DocumentImpl {
        public CustomDocumentSubClass() {
            super();
        }
    }

    private static final class SwitchableDomParser extends DOMParser {
        SwitchableDomParser() {
            super(CustomDocumentSubClass.class);
        }

        void switchToPlainDocumentImplDirectly() {
            // Mutates protected field directly without calling setDocumentClass(...)
            fDocumentClass = DocumentImpl.class;
        }
    }

    private static final class ExposedNamedNodeMap extends NamedNodeMapImpl {
        ExposedNamedNodeMap(final CoreDocumentImpl owner) {
            super(owner);
        }

        void copyFrom(final NamedNodeMapImpl src) {
            cloneContent(src);
        }
    }

    private static final class PartialChunkReader extends Reader {
        private final String data_;
        private final int[] stepSizes_;
        private int pos_;
        private int stepIdx_;

        PartialChunkReader(final String data, final int[] stepSizes) {
            data_ = data;
            stepSizes_ = stepSizes;
        }

        @Override
        public int read(final char[] cbuf, final int off, final int len) {
            if (pos_ >= data_.length()) {
                return -1;
            }
            final int maxStep = stepIdx_ < stepSizes_.length ? stepSizes_[stepIdx_++] : len;
            final int n = Math.min(Math.min(len, maxStep), data_.length() - pos_);
            data_.getChars(pos_, pos_ + n, cbuf, off);
            pos_ += n;
            return n;
        }

        @Override
        public void close() throws IOException {
            // nothing to close
        }
    }
}
