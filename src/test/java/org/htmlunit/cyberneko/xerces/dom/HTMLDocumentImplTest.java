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
package org.htmlunit.cyberneko.xerces.dom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.Locale;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.html.HTMLElement;
import org.xml.sax.InputSource;

/**
 * Unit tests for {@link HTMLDocumentImpl}.
 *
 * @author Ronald Brill
 */
public class HTMLDocumentImplTest {

    @Test
    public void tagName() throws Exception {
        final String html = "<HTML><head></head>"
                + "<bODy>"
                + "<DIv>abc</DIv>"
                + "</bodY></HTML>";

        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.parse(new InputSource(new StringReader(html)));
        final Document doc = parser.getDocument();

        final Element htmlElem = doc.getDocumentElement();
        assertEquals("HTML", htmlElem.getTagName());

        final Element headElem = (Element) htmlElem.getChildNodes().item(0);
        assertEquals("head", headElem.getTagName());

        final Element bodyElem = (Element) htmlElem.getChildNodes().item(1);
        assertEquals("bODy", bodyElem.getTagName());

        final Element divElem = (Element) bodyElem.getChildNodes().item(0);
        assertEquals("DIv", divElem.getTagName());

        assertEquals(bodyElem, doc.getElementsByTagName("bODy").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("body").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("BODY").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("Body").item(0));

        assertEquals(divElem, doc.getElementsByTagName("DIv").item(0));
        assertEquals(divElem, doc.getElementsByTagName("div").item(0));
        assertEquals(divElem, doc.getElementsByTagName("DIV").item(0));
        assertEquals(divElem, doc.getElementsByTagName("diV").item(0));
    }

    @Test
    public void tagNameLower() throws Exception {
        final String html = "<HTML><head></head>"
                + "<bODy>"
                + "<DIv>abc</DIv>"
                + "</bodY></HTML>";

        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setProperty("http://cyberneko.org/html/properties/names/elems", "lower");

        parser.parse(new InputSource(new StringReader(html)));
        final Document doc = parser.getDocument();

        final Element htmlElem = doc.getDocumentElement();
        assertEquals("html", htmlElem.getTagName());

        final Element headElem = (Element) htmlElem.getChildNodes().item(0);
        assertEquals("head", headElem.getTagName());

        final Element bodyElem = (Element) htmlElem.getChildNodes().item(1);
        assertEquals("body", bodyElem.getTagName());

        final Element divElem = (Element) bodyElem.getChildNodes().item(0);
        assertEquals("div", divElem.getTagName());

        assertEquals(bodyElem, doc.getElementsByTagName("bODy").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("body").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("BODY").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("Body").item(0));

        assertEquals(divElem, doc.getElementsByTagName("DIv").item(0));
        assertEquals(divElem, doc.getElementsByTagName("div").item(0));
        assertEquals(divElem, doc.getElementsByTagName("DIV").item(0));
        assertEquals(divElem, doc.getElementsByTagName("diV").item(0));
    }

    @Test
    public void tagNameUpper() throws Exception {
        final String html = "<HTML><head></head>"
                + "<bODy>"
                + "<DIv>abc</DIv>"
                + "</bodY></HTML>";

        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setProperty("http://cyberneko.org/html/properties/names/elems", "upper");

        parser.parse(new InputSource(new StringReader(html)));
        final Document doc = parser.getDocument();

        final Element htmlElem = doc.getDocumentElement();
        assertEquals("HTML", htmlElem.getTagName());

        final Element headElem = (Element) htmlElem.getChildNodes().item(0);
        assertEquals("HEAD", headElem.getTagName());

        final Element bodyElem = (Element) htmlElem.getChildNodes().item(1);
        assertEquals("BODY", bodyElem.getTagName());

        final Element divElem = (Element) bodyElem.getChildNodes().item(0);
        assertEquals("DIV", divElem.getTagName());

        assertEquals(bodyElem, doc.getElementsByTagName("bODy").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("body").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("BODY").item(0));
        assertEquals(bodyElem, doc.getElementsByTagName("Body").item(0));

        assertEquals(divElem, doc.getElementsByTagName("DIv").item(0));
        assertEquals(divElem, doc.getElementsByTagName("div").item(0));
        assertEquals(divElem, doc.getElementsByTagName("DIV").item(0));
        assertEquals(divElem, doc.getElementsByTagName("diV").item(0));
    }

    /**
     * setBody() replaces the existing body (it was inserted before the head, the old body stayed).
     * @throws Exception on error
     */
    @Test
    public void setBodyReplacesBody() throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.parse(new InputSource(new StringReader("<html><head></head><body><p>old</p></body></html>")));
        final HTMLDocumentImpl doc = (HTMLDocumentImpl) parser.getDocument();

        final HTMLElement newBody = (HTMLElement) doc.createElement("BODY");
        newBody.appendChild(doc.createElement("SPAN"));
        doc.setBody(newBody);

        final Element html = doc.getDocumentElement();
        assertEquals(2, html.getChildNodes().getLength());
        assertEquals("head", ((Element) html.getFirstChild()).getTagName().toLowerCase(Locale.ROOT));
        assertSame(newBody, html.getLastChild());
        assertSame(newBody, doc.getBody());
        // the old body and its content are gone
        assertEquals(0, doc.getElementsByTagName("P").getLength());
        assertEquals(1, doc.getElementsByTagName("SPAN").getLength());
    }

    /**
     * setBody() with the body that is already there changes nothing.
     * @throws Exception on error
     */
    @Test
    public void setBodySameBody() throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.parse(new InputSource(new StringReader("<html><head></head><body><p>x</p></body></html>")));
        final HTMLDocumentImpl doc = (HTMLDocumentImpl) parser.getDocument();

        final HTMLElement body = doc.getBody();
        doc.setBody(body);
        assertSame(body, doc.getBody());
        assertEquals(2, doc.getDocumentElement().getChildNodes().getLength());
    }

    /**
     * isDefaultNamespace() for a prefixed element with an xmlns attribute.
     */
    @Test
    public void isDefaultNamespace() {
        final HTMLDocumentImpl doc = new HTMLDocumentImpl();
        final Element el = doc.createElementNS("urn:x", "p:el");
        el.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns", new String("urn:d"));
        assertTrue(el.isDefaultNamespace(new String("urn:d")));
        assertFalse(el.isDefaultNamespace(null));

        final Element noDefault = doc.createElementNS("urn:x", "p:el");
        noDefault.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns", "");
        assertTrue(noDefault.isDefaultNamespace(null));
        assertFalse(noDefault.isDefaultNamespace("urn:x"));
    }

    /**
     * Renaming to a name with the same element class keeps the element (F8).
     */
    @Test
    public void renameNodeSameClass() {
        assertRename("my-el", "your-el", true);
        assertRename("section", "x-custom", true);
        assertRename("b", "i", true);
    }

    /**
     * Renaming to a name with another element class replaces the element (F8).
     */
    @Test
    public void renameNodeOtherClass() {
        assertRename("p", "x-custom", false);
        assertRename("my-el", "div", false);
        assertRename("div", "p", false);
    }

    /**
     * Renaming into the SVG namespace and back (F8).
     */
    @Test
    public void renameNodeNamespace() {
        final String svg = "http://www.w3.org/2000/svg";
        final HTMLDocumentImpl doc = new HTMLDocumentImpl();
        final Element p = doc.createElement("p");
        doc.getBody().appendChild(p);

        final Node circle = doc.renameNode(p, svg, "circle");
        assertEquals(svg, circle.getNamespaceURI());
        assertSame(doc.getBody(), circle.getParentNode());

        final Node div = doc.renameNode(circle, null, "div");
        assertNull(div.getNamespaceURI());
        assertTrue(div instanceof HTMLElement);
        assertEquals("div", div.getNodeName());
        assertSame(doc.getBody(), div.getParentNode());
    }

    private static void assertRename(final String from, final String to, final boolean inPlace) {
        final HTMLDocumentImpl doc = new HTMLDocumentImpl();
        final Element element = doc.createElement(from);
        element.setAttribute("id", "a");
        element.appendChild(doc.createTextNode("text"));
        doc.getBody().appendChild(element);

        final Element renamed = (Element) doc.renameNode(element, null, to);

        assertEquals(to, renamed.getTagName());
        assertSame(doc.createElement(to).getClass(), renamed.getClass());
        if (inPlace) {
            assertSame(element, renamed);
        }
        else {
            assertNotSame(element, renamed);
        }
        assertEquals("a", renamed.getAttribute("id"));
        assertEquals("text", renamed.getFirstChild().getNodeValue());
        assertSame(doc.getBody(), renamed.getParentNode());
    }
}
