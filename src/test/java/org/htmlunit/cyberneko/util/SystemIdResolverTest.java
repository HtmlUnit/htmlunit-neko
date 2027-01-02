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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.MalformedURLException;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link SystemIdResolver}.
 *
 * @author Ronald Brill
 */
public class SystemIdResolverTest {

    private static final String BASE = "http://a/b/c/d;p?q";

    /**
     * The examples of RFC 3986, section 5.4.
     */
    @Test
    public void rfc3986Examples() {
        final String[][] tests = {
            // normal examples
            {"g:h", "g:h"}, {"g", "http://a/b/c/g"}, {"./g", "http://a/b/c/g"}, {"g/", "http://a/b/c/g/"},
            {"/g", "http://a/g"}, {"//g", "http://g"}, {"?y", "http://a/b/c/d;p?y"},
            {"g?y", "http://a/b/c/g?y"}, {"#s", "http://a/b/c/d;p?q#s"}, {"g#s", "http://a/b/c/g#s"},
            {"g?y#s", "http://a/b/c/g?y#s"}, {";x", "http://a/b/c/;x"}, {"g;x", "http://a/b/c/g;x"},
            {"g;x?y#s", "http://a/b/c/g;x?y#s"}, {"", "http://a/b/c/d;p?q"}, {".", "http://a/b/c/"},
            {"./", "http://a/b/c/"}, {"..", "http://a/b/"}, {"../", "http://a/b/"}, {"../g", "http://a/b/g"},
            {"../..", "http://a/"}, {"../../", "http://a/"}, {"../../g", "http://a/g"},
            // abnormal examples
            {"../../../g", "http://a/g"}, {"../../../../g", "http://a/g"}, {"/./g", "http://a/g"},
            {"/../g", "http://a/g"}, {"g.", "http://a/b/c/g."}, {".g", "http://a/b/c/.g"},
            {"g..", "http://a/b/c/g.."}, {"..g", "http://a/b/c/..g"}, {"./../g", "http://a/b/g"},
            {"./g/.", "http://a/b/c/g/"}, {"g/./h", "http://a/b/c/g/h"}, {"g/../h", "http://a/b/c/h"},
            {"g;x=1/./y", "http://a/b/c/g;x=1/y"}, {"g;x=1/../y", "http://a/b/c/y"},
            {"g?y/./x", "http://a/b/c/g?y/./x"}, {"g?y/../x", "http://a/b/c/g?y/../x"},
            {"g#s/./x", "http://a/b/c/g#s/./x"}, {"g#s/../x", "http://a/b/c/g#s/../x"},
            {"http:g", "http:g"}
        };
        for (final String[] test : tests) {
            assertEquals(test[1], SystemIdResolver.resolve(BASE, test[0]), test[0]);
            // "//g" is a file name (UNC path) for expandSystemId, see fixURI
            if (!test[0].isEmpty() && !test[0].startsWith("//")) {
                assertEquals(test[1], SystemIdResolver.expandSystemId(test[0], BASE), test[0]);
            }
        }
    }

    @Test
    public void absoluteUnchanged() {
        assertEquals("http://example.com/a", SystemIdResolver.expandSystemId("http://example.com/a", "file:///x"));
        assertEquals("about:blank", SystemIdResolver.expandSystemId("about:blank", null));
        assertEquals("c:/foo.html", SystemIdResolver.expandSystemId("c:/foo.html", null));
    }

    @Test
    public void emptyOrNull() {
        assertNull(SystemIdResolver.expandSystemId(null, BASE));
        assertEquals("", SystemIdResolver.expandSystemId("", BASE));
    }

    @Test
    public void baseWithEmptyPath() {
        assertEquals("http://example.com/a.html", SystemIdResolver.expandSystemId("a.html", "http://example.com"));
        assertEquals("http://example.com?q=1", SystemIdResolver.expandSystemId("?q=1", "http://example.com"));
    }

    @Test
    public void fileBase() {
        assertEquals("file:///tmp/a.html", SystemIdResolver.expandSystemId("a.html", "file:///tmp/base.html"));
        assertEquals("file:/tmp/a.html", SystemIdResolver.expandSystemId("a.html", "file:/tmp/base.html"));
        assertEquals("file:///a.html", SystemIdResolver.expandSystemId("../a.html", "file:///tmp/base.html"));
        assertEquals("file:///abs/a.html", SystemIdResolver.expandSystemId("a.html", "/abs/base.html"));
    }

    @Test
    public void relativeToUserDir() {
        final String dir = userDir();
        assertEquals("file://" + dir + "a.html", SystemIdResolver.expandSystemId("a.html", null));
        assertEquals("file://" + dir + "a.html", SystemIdResolver.expandSystemId("a.html", "a.html"));
        assertEquals("file://" + dir + "dir/a.html", SystemIdResolver.expandSystemId("a.html", "dir/base.html"));
    }

    @Test
    public void invalidUnchanged() {
        assertEquals("foo bar.html", SystemIdResolver.expandSystemId("foo bar.html", BASE));
        assertEquals("a{b}", SystemIdResolver.expandSystemId("a{b}", BASE));
        assertEquals("%zz", SystemIdResolver.expandSystemId("%zz", BASE));
        assertEquals("a.html", SystemIdResolver.expandSystemId("a.html", "http://in valid/"));
    }

    @Test
    public void fixURI() {
        assertEquals("/C:/x/y.html", SystemIdResolver.fixURI("C:/x/y.html"));
        assertEquals("file://server/share", SystemIdResolver.fixURI("//server/share"));
        assertEquals("a/b", SystemIdResolver.fixURI("a/b"));
    }

    private static String userDir() {
        String dir = SystemIdResolver.fixURI(System.getProperty("user.dir")).replace(" ", "%20");
        if (!dir.endsWith("/")) {
            dir = dir + "/";
        }
        return dir;
    }

    /**
     * Valid URIs give the same URL as the deprecated {@code new URL(String)}.
     * @throws Exception if the test fails
     */
    @Test
    public void toUrlValid() throws Exception {
        final String[] ids = {"http://a/b", "https://a/b%20c", "http://user@host:8080/p?q#f", "http://[::1]/x",
            "file:/C:/dir/file.html", "file:///C:/x/\u00e4.html", "jar:file:/x.jar!/a.html", "mailto:x@y",
            "http://a/\u20ac?x=\u00fc"};
        for (final String id : ids) {
            @SuppressWarnings("deprecation")
            final String legacy = new java.net.URL(id).toExternalForm();
            assertEquals(legacy, SystemIdResolver.toURL(id).toExternalForm(), id);
        }
    }

    /**
     * Characters {@link java.net.URI} does not accept are percent-encoded.
     * @throws Exception if the test fails
     */
    @Test
    public void toUrlEncodesIllegalCharacters() throws Exception {
        final String[][] tests = {
            {"http://a/b c", "http://a/b%20c"},
            {"file:/tmp/a b.html", "file:/tmp/a%20b.html"},
            {"http://a/?q=<x>&y=\"z\"", "http://a/?q=%3Cx%3E&y=%22z%22"},
            {"http://a/b{c}|d^e`f\\g", "http://a/b%7Bc%7D%7Cd%5Ee%60f%5Cg"},
            {"http://a/%zz", "http://a/%25zz"},
            {"http://a/100%", "http://a/100%25"},
            {"http://a/b#c#d", "http://a/b#c%23d"},
            {"http://a/b[1]", "http://a/b%5B1%5D"},
            {"http://[::1]/b c", "http://[::1]/b%20c"},
        };
        for (final String[] test : tests) {
            assertEquals(test[1], SystemIdResolver.toURL(test[0]).toExternalForm(), test[0]);
        }
    }

    /**
     * Empty, relative and unknown system ids fail like {@code new URL(String)}.
     */
    @Test
    public void toUrlInvalid() {
        assertThrows(MalformedURLException.class, () -> SystemIdResolver.toURL(null));
        assertThrows(MalformedURLException.class, () -> SystemIdResolver.toURL(""));
        assertThrows(MalformedURLException.class, () -> SystemIdResolver.toURL("foo.html"));
        assertThrows(MalformedURLException.class, () -> SystemIdResolver.toURL("abc:x"));
    }

    /**
     * Simple unreserved relative segments take the cached user.dir fast path while special forms do not.
     */
    @Test
    public void simpleRelativeSegmentFastPathMatchesResolve() {
        final String dir = userDir();
        for (final String name : new String[] {"simple.html", "utf8", "foo_bar-1.2~test", "a.html"}) {
            final String expected = "file://" + dir + name;
            assertEquals(expected, SystemIdResolver.expandSystemId(name, null), name);
            assertEquals(expected, SystemIdResolver.expandSystemId(name, ""), name);
            assertEquals(expected, SystemIdResolver.expandSystemId(name, name), name);
        }
        assertEquals("file://" + dir, SystemIdResolver.expandSystemId(".", null));
        assertEquals(SystemIdResolver.resolve("file://" + dir, ".."), SystemIdResolver.expandSystemId("..", null));
        assertEquals("file://" + dir + "a/b", SystemIdResolver.expandSystemId("a/b", null));
        assertEquals("foo bar.html", SystemIdResolver.expandSystemId("foo bar.html", BASE));
        assertEquals("a{b}", SystemIdResolver.expandSystemId("a{b}", BASE));
        assertEquals("%zz", SystemIdResolver.expandSystemId("%zz", BASE));
    }
}
