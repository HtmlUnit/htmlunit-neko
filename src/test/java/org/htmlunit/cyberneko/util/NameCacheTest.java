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

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/**
 * Unit tests for {@link NameCache}.
 *
 * @author Ronald Brill
 */
public class NameCacheTest {

    /** The same name returns the same string, independent of the position in the buffer. */
    @Test
    public void sameName() {
        final NameCache cache = new NameCache();
        final String div = cache.get("<div>".toCharArray(), 1, 3);
        assertEquals("div", div);
        assertSame(div, cache.get("</div".toCharArray(), 2, 3));
        assertSame(div, cache.get("div".toCharArray(), 0, 3));

        assertEquals("a", cache.get("a".toCharArray(), 0, 1));
        assertEquals("", cache.get("div".toCharArray(), 1, 0));
    }

    /** Names that share the slot replace each other but are never mixed up. */
    @Test
    public void sameSlot() {
        final NameCache cache = new NameCache();
        // same length and same first, middle and last char
        for (int i = 0; i < 3; i++) {
            assertEquals("data-a-x", get(cache, "data-a-x"));
            assertEquals("dbta-a-x", get(cache, "dbta-a-x"));
        }
        assertEquals("DIV", get(cache, "DIV"));
        assertEquals("div", get(cache, "div"));
        assertEquals("d\uFFFDv", get(cache, "d\uFFFDv"));
        assertEquals("d\u0130v", get(cache, "d\u0130v"));
    }

    /** Long names are not cached. */
    @Test
    public void maxLength() {
        final NameCache cache = new NameCache();
        final String max = "x".repeat(NameCache.MAX_LENGTH);
        assertSame(get(cache, max), get(cache, max));

        final String tooLong = max + "x";
        assertEquals(tooLong, get(cache, tooLong));
        assertNotSame(get(cache, tooLong), get(cache, tooLong));
    }

    /** Random names used by many threads at the same time. */
    @Test
    public void threads() throws Exception {
        final NameCache cache = new NameCache();
        final ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            final List<Future<Void>> results = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                final int seed = t;
                final Callable<Void> task = () -> {
                    final Random random = new Random(seed);
                    for (int i = 0; i < 200_000; i++) {
                        final char[] name = new char[1 + random.nextInt(5)];
                        for (int j = 0; j < name.length; j++) {
                            name[j] = (char) ('a' + random.nextInt(4));
                        }
                        assertEquals(new String(name), cache.get(name, 0, name.length));
                    }
                    return null;
                };
                results.add(executor.submit(task));
            }
            for (final Future<Void> result : results) {
                result.get();
            }
        }
        finally {
            executor.shutdownNow();
        }
    }

    /** The names in the DOM are shared, also between documents. */
    @Test
    public void namesInDom() throws Exception {
        final Element first = parse("<my-tag data-x='1'>a</my-tag><MY-tag Data-X='1'>b</my-tag>", 0);
        final Element second = parse("<my-tag data-x='1'>a</my-tag>", 0);
        assertSame(first.getAttributes().item(0).getNodeName(), second.getAttributes().item(0).getNodeName());
    }

    private static Element parse(final String html, final int index) throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.parse(new XMLInputSource(null, "test", null, new StringReader(html), null));
        return (Element) parser.getDocument().getElementsByTagName("my-tag").item(index);
    }

    private static String get(final NameCache cache, final String name) {
        return cache.get(name.toCharArray(), 0, name.length());
    }
}
