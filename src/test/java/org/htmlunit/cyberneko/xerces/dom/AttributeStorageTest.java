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

import java.util.ArrayList;
import java.util.Random;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Attr;
import org.w3c.dom.NamedNodeMap;

/**
 * Tests for the storage of the attributes in {@link NamedNodeMapImpl}, {@link AttributeMap}
 * and {@link AttrNSImpl}.
 *
 * @author Ronald Brill
 */
public class AttributeStorageTest {

    /** Random changes, compared with a sorted map. */
    @Test
    public void addReplaceRemove() {
        final Random random = new Random(7);
        for (int round = 0; round < 50; round++) {
            final DocumentImpl doc = new DocumentImpl();
            final ElementImpl elem = new ElementImpl(doc, "elem");
            final TreeMap<String, String> expected = new TreeMap<>();
            for (int i = 0; i < 200; i++) {
                final String name = "a" + random.nextInt(25);
                if (random.nextInt(5) < 3) {
                    elem.setAttribute(name, "v" + i);
                    expected.put(name, "v" + i);
                }
                else {
                    elem.removeAttribute(name);
                    expected.remove(name);
                }
                assertAttributes(expected, elem);
            }
        }
    }

    private static void assertAttributes(final TreeMap<String, String> expected, final ElementImpl elem) {
        final NamedNodeMap map = elem.getAttributes();
        assertEquals(expected.size(), map.getLength());
        int i = 0;
        for (final String name : new ArrayList<>(expected.keySet())) {
            final Attr attr = (Attr) map.item(i++);
            assertEquals(name, attr.getName());
            assertEquals(expected.get(name), attr.getValue());
            assertSame(elem, attr.getOwnerElement());
            assertSame(attr, map.getNamedItem(name));
        }
        assertNull(map.item(i));
        assertNull(map.item(-1));
    }

    /** The clone has its own attributes. */
    @Test
    public void cloneIsIndependent() {
        final DocumentImpl doc = new DocumentImpl();
        final ElementImpl elem = new ElementImpl(doc, "elem");
        elem.setAttribute("a", "1");
        elem.setAttribute("b", "2");
        elem.setAttribute("c", "3");

        final ElementImpl clone = (ElementImpl) elem.cloneNode(false);
        assertNotSame(elem.getAttributeNode("a"), clone.getAttributeNode("a"));
        assertSame(clone, clone.getAttributeNode("a").getOwnerElement());

        clone.setAttribute("a", "x");
        clone.removeAttribute("b");
        clone.setAttribute("d", "4");
        assertEquals("1", elem.getAttribute("a"));
        assertEquals("2", elem.getAttribute("b"));
        assertFalse(elem.hasAttribute("d"));
        assertEquals(3, elem.getAttributes().getLength());
        assertEquals(3, clone.getAttributes().getLength());
    }

    /** Removed attributes have no owner and can be used again. */
    @Test
    public void removeAndAddAgain() {
        final DocumentImpl doc = new DocumentImpl();
        final ElementImpl elem = new ElementImpl(doc, "elem");
        elem.setAttribute("a", "1");
        final Attr attr = elem.removeAttributeNode(elem.getAttributeNode("a"));
        assertNull(attr.getOwnerElement());
        assertFalse(elem.hasAttributes());

        elem.setAttributeNode(attr);
        assertSame(elem, attr.getOwnerElement());
        assertEquals("1", elem.getAttribute("a"));
    }

    /** The local name is not stored but part of the name. */
    @Test
    public void localName() {
        final DocumentImpl doc = new DocumentImpl();
        final Attr attr = doc.createAttributeNS("urn:x", "p:name");
        assertEquals("p", attr.getPrefix());
        assertEquals("name", attr.getLocalName());

        attr.setPrefix("q");
        assertEquals("q:name", attr.getName());
        assertEquals("name", attr.getLocalName());

        attr.setPrefix(null);
        assertEquals("name", attr.getName());
        assertNull(attr.getPrefix());
        assertEquals("name", attr.getLocalName());

        final ElementImpl elem = new ElementImpl(doc, "elem");
        elem.setAttributeNS("urn:x", "p:name", "1");
        elem.setAttributeNS("urn:y", "q:name", "2");
        assertEquals("1", elem.getAttributeNS("urn:x", "name"));
        assertEquals("2", elem.getAttributeNS("urn:y", "name"));
        elem.setAttributeNS("urn:x", "other:name", "3");
        assertEquals(2, elem.getAttributes().getLength());
        assertEquals("3", elem.getAttribute("other:name"));

        assertEquals("name", ((AttrNSImpl) doc.createAttributeNS("urn:x", "p:name", "name")).getLocalName());
        // created without namespace support
        assertNull(doc.createAttribute("name").getLocalName());
    }
}
