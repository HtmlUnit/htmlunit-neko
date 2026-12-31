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
package org.htmlunit.cyberneko.xerces.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.htmlunit.cyberneko.xerces.xni.QName;
import org.junit.jupiter.api.Test;

/**
 * The entries of {@link XMLAttributesImpl} are used again after
 * {@link XMLAttributesImpl#removeAllAttributes()}; nothing of the old attributes may be left.
 *
 * @author Ronald Brill
 */
public class XMLAttributesImplReuseTest {

    /** All parts of the attribute are replaced. */
    @Test
    public void nothingLeft() {
        final XMLAttributesImpl attributes = new XMLAttributesImpl();
        attributes.addAttribute(new QName("p", "a", "p:a", "urn:x"), "ID", "1", true);
        attributes.addAttribute(new QName("p", "b", "p:b", "urn:x"), "ID", "2", true);
        attributes.removeAllAttributes();
        assertEquals(0, attributes.getLength());
        assertNull(attributes.getValue("p:a"));

        attributes.addAttribute(new QName(null, "c", "c", null), "CDATA", "3", false);
        assertEquals(1, attributes.getLength());
        assertEquals("c", attributes.getQName(0));
        assertEquals("c", attributes.getLocalName(0));
        assertNull(attributes.getURI(0));
        assertNull(attributes.getName(0).getPrefix());
        assertEquals("CDATA", attributes.getType(0));
        assertEquals("3", attributes.getValue(0));
        assertEquals("3", attributes.getNonNormalizedValue(0));
        assertFalse(attributes.isSpecified(0));
    }

    /** Attributes with a separate plain value are not mixed up with the others. */
    @Test
    public void nonNormalizedValue() {
        final XMLAttributesImpl attributes = new XMLAttributesImpl();
        for (int i = 0; i < 3; i++) {
            attributes.addAttribute(new QName(null, "a", "a", null), "CDATA", "a&b", "a&amp;b", true);
            attributes.addAttribute(new QName(null, "b", "b", null), "CDATA", "x", true);
            assertEquals("a&amp;b", attributes.getNonNormalizedValue(0));
            assertEquals("x", attributes.getNonNormalizedValue(1));
            attributes.removeAllAttributes();
        }
    }

    /** A copy is independent. */
    @Test
    public void copyIsIndependent() {
        final XMLAttributesImpl attributes = new XMLAttributesImpl();
        attributes.addAttribute(new QName(null, "a", "a", null), "CDATA", "1", true);
        final XMLAttributesImpl copy = new XMLAttributesImpl(attributes);

        attributes.removeAllAttributes();
        attributes.addAttribute(new QName(null, "b", "b", null), "CDATA", "2", true);
        assertEquals("a", copy.getQName(0));
        assertEquals("1", copy.getValue(0));
    }

    /** More attributes than kept for reuse, with changing numbers. */
    @Test
    public void manyAttributes() {
        final XMLAttributesImpl attributes = new XMLAttributesImpl();
        for (final int count : new int[] {1, 100, 3, 0, 17, 16, 100, 2}) {
            attributes.removeAllAttributes();
            for (int i = 0; i < count; i++) {
                attributes.addAttribute(new QName(null, "a" + i, "a" + i, null), "CDATA", "v" + i, true);
            }
            assertEquals(count, attributes.getLength());
            for (int i = 0; i < count; i++) {
                assertEquals("a" + i, attributes.getQName(i));
                assertEquals("v" + i, attributes.getValue(i));
                assertTrue(attributes.isSpecified(i));
                assertEquals(i, attributes.getIndex("a" + i));
            }
        }
    }
}
