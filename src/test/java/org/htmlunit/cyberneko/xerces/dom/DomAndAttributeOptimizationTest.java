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
package org.htmlunit.cyberneko.xerces.dom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Unit tests covering DOM optimizations in {@link AttrImpl}, {@link AttrNSImpl},
 * {@link CoreDocumentImpl}, {@link AttributeMap}, and {@link NamedNodeMapImpl}.
 */
public class DomAndAttributeOptimizationTest {

    @Test
    public void attrTypeStorageCloneAndAdoptNode() {
        final CoreDocumentImpl doc1 = new CoreDocumentImpl();
        final CoreDocumentImpl doc2 = new CoreDocumentImpl();

        final AttrImpl attr = (AttrImpl) doc1.createAttribute("id");
        assertNull(attr.getTypeName());

        attr.setType("ID");
        assertEquals("ID", attr.getTypeName());

        // Cloning preserves DTD type
        final AttrImpl clone = (AttrImpl) attr.cloneNode(true);
        assertEquals("ID", clone.getTypeName());

        // Adopting into another document migrates the DTD type and removes it from doc1
        doc2.adoptNode(attr);
        assertSame(doc2, attr.getOwnerDocument());
        assertEquals("ID", attr.getTypeName());
        assertNull(doc1.getAttrType(attr));

        // Clearing type with null removes the entry
        attr.setType(null);
        assertNull(attr.getTypeName());
        assertNull(doc2.getAttrType(attr));
    }

    @Test
    public void attrNSLocalNamePrefixAndMultiColonParity() {
        final CoreDocumentImpl doc = new CoreDocumentImpl();

        // Standard prefixed attribute
        final AttrNSImpl prefixed = new AttrNSImpl(doc, "http://example.com/ns", "ns:href");
        assertEquals("ns", prefixed.getPrefix());
        assertEquals("href", prefixed.getLocalName());
        assertEquals("ns:href", prefixed.getName());

        prefixed.setPrefix("xlink");
        assertEquals("xlink", prefixed.getPrefix());
        assertEquals("href", prefixed.getLocalName());
        assertEquals("xlink:href", prefixed.getName());

        prefixed.setPrefix(null);
        assertNull(prefixed.getPrefix());
        assertEquals("href", prefixed.getLocalName());
        assertEquals("href", prefixed.getName());

        // Unprefixed attribute
        final AttrNSImpl unprefixed = new AttrNSImpl(doc, "http://example.com/ns", "lang");
        assertNull(unprefixed.getPrefix());
        assertEquals("lang", unprefixed.getLocalName());

        // Multi-colon malformed name via 4-arg constructor matches QName.splitQName() (first colon)
        final AttrNSImpl multiColon = new AttrNSImpl(doc, "http://example.com/ns", "a:b:c", "b:c");
        assertEquals("a", multiColon.getPrefix());
        assertEquals("b:c", multiColon.getLocalName());
    }

    @Test
    public void attributeMapAddParsedAttributeOrderingDuplicatesAndCloning() {
        final CoreDocumentImpl doc = new CoreDocumentImpl();
        final ElementImpl elem = (ElementImpl) doc.createElement("div");

        elem.ensureAttributeCapacity(3);

        // Append in sorted order, then out-of-order, then grow past initial capacity
        final AttrImpl a = (AttrImpl) doc.createAttribute("a");
        a.initValueAndSpecified("1", true);
        final AttrImpl d = (AttrImpl) doc.createAttribute("d");
        d.initValueAndSpecified("4", true);
        final AttrImpl b = (AttrImpl) doc.createAttribute("b");
        b.initValueAndSpecified("2", true);
        final AttrImpl c = (AttrImpl) doc.createAttribute("c");
        c.initValueAndSpecified("3", true);
        final AttrImpl e = (AttrImpl) doc.createAttribute("e");
        e.initValueAndSpecified("5", true);

        elem.addParsedAttribute(a);
        elem.addParsedAttribute(d);
        elem.addParsedAttribute(b);
        elem.addParsedAttribute(c);
        elem.addParsedAttribute(e);

        final AttributeMap map = (AttributeMap) elem.getAttributes();
        assertEquals(5, map.getLength());
        assertEquals("a", map.item(0).getNodeName());
        assertEquals("b", map.item(1).getNodeName());
        assertEquals("c", map.item(2).getNodeName());
        assertEquals("d", map.item(3).getNodeName());
        assertEquals("e", map.item(4).getNodeName());

        // Duplicate replacement detaches previous attribute properly
        final AttrImpl bReplacement = (AttrImpl) doc.createAttribute("b");
        bReplacement.initValueAndSpecified("2-new", true);
        elem.addParsedAttribute(bReplacement);

        assertEquals(5, map.getLength());
        assertEquals("2-new", elem.getAttribute("b"));
        assertSame(doc, b.ownerNode_);
        assertFalse(b.isOwned());
        assertTrue(b.isSpecified());
        assertSame(elem, bReplacement.ownerNode_);
        assertTrue(bReplacement.isOwned());

        // Clone into another element and removeAll
        final ElementImpl cloned = (ElementImpl) elem.cloneNode(true);
        assertEquals(5, cloned.getAttributes().getLength());
        assertEquals("2-new", cloned.getAttribute("b"));

        map.removeNamedItem("c");
        assertEquals(4, map.getLength());
        assertNull(map.getNamedItem("c"));

        map.removeAll();
        assertEquals(0, map.getLength());
        assertNull(map.item(0));
    }
}
