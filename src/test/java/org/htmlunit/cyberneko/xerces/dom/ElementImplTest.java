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
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.StringReader;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/**
 * Unit tests for {@link ElementImpl}.
 *
 * @author Ronald Brill
 */
public class ElementImplTest {

    @Test
    public void getBaseURI() throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.parse(new XMLInputSource(null, "foo", null, new StringReader(
                "<div id='abs' xml:base='http://x.org/a/'>"
                + "<p id='rel' xml:base='b/c.html'><span id='up' xml:base='../../d?q'></span></p>"
                + "</div>"
                + "<div id='invalid' xml:base='a b'></div>"), null));
        final HTMLDocumentImpl doc = (HTMLDocumentImpl) parser.getDocument();

        assertEquals("http://x.org/a/", ((Element) doc.getElementById("abs")).getBaseURI());
        assertEquals("http://x.org/a/b/c.html", ((Element) doc.getElementById("rel")).getBaseURI());
        assertEquals("http://x.org/d?q", ((Element) doc.getElementById("up")).getBaseURI());
        assertNull(((Element) doc.getElementById("invalid")).getBaseURI());
    }

    @Test
    public void documentBaseURI() throws Exception {
        final HTMLDocumentImpl doc = new HTMLDocumentImpl();
        doc.setDocumentURI("http://x.org/a.html");
        assertEquals("http://x.org/a.html", doc.getBaseURI());

        doc.setDocumentURI("a.html");
        assertNull(doc.getBaseURI());

        doc.setDocumentURI("http://x.org/a b");
        assertNull(doc.getBaseURI());
    }
}
