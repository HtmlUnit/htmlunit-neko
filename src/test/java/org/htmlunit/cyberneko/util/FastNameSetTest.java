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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Tests for {@link FastNameSet}.
 *
 * @author Ronald Brill
 */
public class FastNameSetTest {

    @Test
    public void empty() {
        final FastNameSet set = new FastNameSet();
        assertEquals(0, set.size());
        assertFalse(set.contains("a"));
        assertFalse(set.contains(""));
    }

    @Test
    public void addOnce() {
        final FastNameSet set = new FastNameSet();
        assertTrue(set.add("href"));
        assertFalse(set.add("href"));
        assertTrue(set.add("title"));
        assertEquals(2, set.size());
        assertTrue(set.contains("href"));
        assertTrue(set.contains("title"));
        assertFalse(set.contains("id"));
    }

    @Test
    public void emptyName() {
        final FastNameSet set = new FastNameSet();
        assertTrue(set.add(""));
        assertFalse(set.add(""));
        assertTrue(set.contains(""));
        assertEquals(1, set.size());
    }

    @Test
    public void asciiCaseIgnored() {
        final FastNameSet set = new FastNameSet();
        assertTrue(set.add("HREF"));
        assertFalse(set.add("href"));
        assertFalse(set.add("Href"));
        assertTrue(set.contains("hReF"));
        assertEquals(1, set.size());
    }

    @Test
    public void nonAsciiCaseNotIgnored() {
        // the HTML tokenizer lower cases ASCII letters only
        final FastNameSet set = new FastNameSet();
        assertTrue(set.add("\u00c4"));
        assertTrue(set.add("\u00e4"));
        assertEquals(2, set.size());
    }

    @Test
    public void sameFingerprint() {
        // same length, first and last character: same fingerprint, different names
        final FastNameSet set = new FastNameSet();
        assertTrue(set.add("axb"));
        assertTrue(set.add("ayb"));
        assertTrue(set.add("AZB"));
        assertFalse(set.add("aYb"));
        assertEquals(3, set.size());
    }

    @Test
    public void clear() {
        final FastNameSet set = new FastNameSet();
        set.add("a");
        set.add("b");
        set.clear();
        assertEquals(0, set.size());
        assertFalse(set.contains("a"));
        assertTrue(set.add("a"));
        assertTrue(set.add("b"));
    }

    @Test
    public void linearLimitBoundary() {
        // around the switch from the array to the table
        for (int count = 14; count <= 20; count++) {
            final FastNameSet set = new FastNameSet();
            for (int i = 0; i < count; i++) {
                assertTrue(set.add("n" + i), "n" + i);
            }
            for (int i = 0; i < count; i++) {
                assertFalse(set.add("N" + i), "N" + i);
                assertTrue(set.contains("n" + i));
            }
            assertFalse(set.contains("n" + count));
            assertEquals(count, set.size());
        }
    }

    @Test
    public void manyNamesSameFingerprint() {
        // all names collide in the fingerprint mask, the table has to keep this linear
        final FastNameSet set = new FastNameSet();
        for (int i = 0; i < 20_000; i++) {
            assertTrue(set.add(String.format(Locale.ROOT, "a%05db", i)));
        }
        for (int i = 0; i < 20_000; i++) {
            assertFalse(set.add(String.format(Locale.ROOT, "A%05dB", i)));
        }
        assertEquals(20_000, set.size());
    }

    @Test
    public void reuseAfterLargeSet() {
        final FastNameSet set = new FastNameSet();
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 1000; i++) {
                assertTrue(set.add("x" + i));
            }
            set.clear();
            for (int i = 0; i < 30; i++) {
                assertTrue(set.add("y" + i));
            }
            assertFalse(set.contains("x1"));
            set.clear();
        }
    }

    @Test
    public void randomAgainstHashSet() {
        final Random random = new Random(42);
        final FastNameSet set = new FastNameSet();
        for (int round = 0; round < 2000; round++) {
            set.clear();
            final Set<String> expected = new HashSet<>();
            final int count = random.nextInt(round % 10 == 0 ? 200 : 25);
            for (int i = 0; i < count; i++) {
                final StringBuilder name = new StringBuilder();
                final int length = 1 + random.nextInt(4);
                for (int j = 0; j < length; j++) {
                    final char c = (char) ('a' + random.nextInt(4));
                    name.append(random.nextBoolean() ? Character.toUpperCase(c) : c);
                }
                final String n = name.toString();
                assertEquals(expected.add(n.toLowerCase(Locale.ROOT)), set.add(n), n);
            }
            assertEquals(expected.size(), set.size());
        }
    }

    @Test
    public void equalsIgnoreAsciiCase() {
        assertTrue(FastNameSet.equalsIgnoreAsciiCase("abc", "ABC"));
        assertTrue(FastNameSet.equalsIgnoreAsciiCase("", ""));
        assertFalse(FastNameSet.equalsIgnoreAsciiCase("abc", "abd"));
        assertFalse(FastNameSet.equalsIgnoreAsciiCase("abc", "abcd"));
        assertFalse(FastNameSet.equalsIgnoreAsciiCase("\u00e4", "\u00c4"));
        assertFalse(FastNameSet.equalsIgnoreAsciiCase("[", "{"));
    }
}
