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
package org.htmlunit.cyberneko.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link NameSymbolTable}.
 */
public class NameSymbolTableTest {

    private static int hash(final char[] buf, final int off, final int len) {
        int h = 0;
        for (int i = off; i < off + len; i++) {
            h = 31 * h + buf[i];
        }
        return h;
    }

    private static String intern(final NameSymbolTable table, final String s) {
        final char[] buf = s.toCharArray();
        return table.internName(buf, 0, buf.length, hash(buf, 0, buf.length));
    }

    @Test
    public void emptyName() {
        final NameSymbolTable table = new NameSymbolTable();
        assertSame("", table.internName(new char[0], 0, 0, 0));
        assertSame("", table.internShortValue(new char[0], 0, 0));
    }

    @Test
    public void staticHitsAndSharedIdentity() {
        final NameSymbolTable t1 = new NameSymbolTable();
        final NameSymbolTable t2 = new NameSymbolTable();

        final String div1 = intern(t1, "div");
        final String div2 = intern(t2, "div");
        assertEquals("div", div1);
        assertSame(div1, div2);

        final String divUpper1 = intern(t1, "DIV");
        final String divUpper2 = intern(t2, "DIV");
        assertEquals("DIV", divUpper1);
        assertSame(divUpper1, divUpper2);

        final String href1 = intern(t1, "href");
        final String href2 = intern(t2, "href");
        assertEquals("href", href1);
        assertSame(href1, href2);

        final String clipPath1 = intern(t1, "clipPath");
        final String clipPath2 = intern(t2, "clipPath");
        assertEquals("clipPath", clipPath1);
        assertSame(clipPath1, clipPath2);
    }

    @Test
    public void dynamicNameCacheAndClear() {
        final NameSymbolTable table = new NameSymbolTable();
        final String custom = "x-custom-element-name";
        final String first = intern(table, custom);
        final String second = intern(table, custom);
        assertEquals(custom, first);
        assertSame(first, second);

        table.clear();
        final String afterClear = intern(table, custom);
        assertEquals(custom, afterClear);
        assertNotSame(first, afterClear);
    }

    @Test
    public void nameCollisionsAndSubRange() {
        final NameSymbolTable table = new NameSymbolTable();
        // "Aa" and "BB" share the exact same String.hashCode() (2112)
        final String aa = intern(table, "Aa");
        final String bb = intern(table, "BB");
        assertEquals("Aa", aa);
        assertEquals("BB", bb);
        assertNotSame(aa, bb);

        final char[] padded = "___div___".toCharArray();
        final String sub = table.internName(padded, 3, 3, hash(padded, 3, 3));
        assertEquals("div", sub);
        assertSame(intern(table, "div"), sub);
    }

    @Test
    public void nameExceedingMaxLengthNotCached() {
        final NameSymbolTable table = new NameSymbolTable();
        final String longName = "a".repeat(65);
        final String first = intern(table, longName);
        final String second = intern(table, longName);
        assertEquals(longName, first);
        assertEquals(longName, second);
        assertNotSame(first, second);

        final String exactMax = "b".repeat(64);
        assertSame(intern(table, exactMax), intern(table, exactMax));
    }

    @Test
    public void nonAsciiNames() {
        final NameSymbolTable table = new NameSymbolTable();
        final String unicode = "custom-\u00E9-\u4E2D";
        final String first = intern(table, unicode);
        final String second = intern(table, unicode);
        assertEquals(unicode, first);
        assertSame(first, second);
    }

    @Test
    public void shortValueCacheAndMaxLengthAndClear() {
        final NameSymbolTable table = new NameSymbolTable();
        final String val = "btn-primary";
        final char[] buf = val.toCharArray();
        final String first = table.internShortValue(buf, 0, buf.length);
        final String second = table.internShortValue(buf, 0, buf.length);
        assertEquals(val, first);
        assertSame(first, second);

        // Collision: "Aa" and "BB"
        final String v1 = table.internShortValue("Aa".toCharArray(), 0, 2);
        final String v2 = table.internShortValue("BB".toCharArray(), 0, 2);
        assertEquals("Aa", v1);
        assertEquals("BB", v2);

        // Max length boundary (32 cached, 33 not cached)
        final String max = "v".repeat(32);
        final char[] maxBuf = max.toCharArray();
        assertSame(table.internShortValue(maxBuf, 0, 32), table.internShortValue(maxBuf, 0, 32));

        final String over = "v".repeat(33);
        final char[] overBuf = over.toCharArray();
        assertNotSame(table.internShortValue(overBuf, 0, 33), table.internShortValue(overBuf, 0, 33));

        table.clear();
        assertNotSame(first, table.internShortValue(buf, 0, buf.length));
    }

    @Test
    public void dynamicCacheGrowthAndClear() {
        final NameSymbolTable table = new NameSymbolTable();
        final int count = 24;
        final String[] names = new String[count];
        final String[] values = new String[count];

        for (int i = 0; i < count; i++) {
            names[i] = intern(table, "x-dyn-tag-grow-" + i);
            final char[] valBuf = ("dyn-val-" + i).toCharArray();
            values[i] = table.internShortValue(valBuf, 0, valBuf.length);
        }

        for (int i = 0; i < count; i++) {
            assertSame(names[i], intern(table, "x-dyn-tag-grow-" + i));
            final char[] valBuf = ("dyn-val-" + i).toCharArray();
            assertSame(values[i], table.internShortValue(valBuf, 0, valBuf.length));
        }

        table.clear();
        final String afterName = intern(table, "x-dyn-tag-grow-0");
        assertEquals("x-dyn-tag-grow-0", afterName);
        assertNotSame(names[0], afterName);
        final char[] val0Buf = "dyn-val-0".toCharArray();
        final String afterVal = table.internShortValue(val0Buf, 0, val0Buf.length);
        assertEquals("dyn-val-0", afterVal);
        assertNotSame(values[0], afterVal);
    }
}
