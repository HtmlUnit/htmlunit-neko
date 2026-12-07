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
}
