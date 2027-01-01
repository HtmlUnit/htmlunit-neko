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
package org.htmlunit.cyberneko;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.StringReader;

import org.htmlunit.cyberneko.parsers.SAXParser;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;
import org.xml.sax.ext.DefaultHandler2;

/**
 * Tests for carriage returns and NUL characters in markup. These are no file tests because
 * the line endings of files are changed by the version control.
 *
 * @author Ronald Brill
 */
public class HTMLScannerNewlineTest {

    /** All newlines are normalized inside a bogus comment. */
    @Test
    public void bogusComment() throws Exception {
        assertEquals("#x\ny#", parse("a<!x\ny>b"));
        assertEquals("#x\ny#", parse("a<!x\r\ny>b"));
        assertEquals("#x\ny#", parse("a<!x\ry>b"));
        assertEquals("#x\n\n\ny#", parse("a<!x\r\r\n\ny>b"));
        assertEquals("# x\ny#", parse("a</ x\r\ny>b"));
    }

    /** A NUL character is replaced inside a bogus comment. */
    @Test
    public void bogusCommentNul() throws Exception {
        assertEquals("#y\uFFFDz#", parse("a<!y\0z>b"));
        assertEquals("#x\ny\uFFFDz#", parse("a<!x\r\ny\0z>b"));
    }

    /** All newlines are normalized inside the ids of a doctype. */
    @Test
    public void doctypeIds() throws Exception {
        assertEquals("!html|a\nb|c\nd!", parse("<!DOCTYPE html PUBLIC \"a\nb\" \"c\nd\"><p>a</p>"));
        assertEquals("!html|a\nb|c\nd!", parse("<!DOCTYPE html PUBLIC \"a\r\nb\" \"c\r\nd\"><p>a</p>"));
        assertEquals("!html|a\nb|c\nd!", parse("<!DOCTYPE html PUBLIC 'a\rb' 'c\rd'><p>a</p>"));
    }

    /** A NUL character is replaced inside the ids of a doctype. */
    @Test
    public void doctypeIdsNul() throws Exception {
        assertEquals("!html|a\uFFFDb|c\uFFFDd!", parse("<!DOCTYPE html PUBLIC \"a\0b\" \"c\0d\"><p>a</p>"));
    }

    private static String parse(final String html) throws Exception {
        final StringBuilder result = new StringBuilder();
        final DefaultHandler2 handler = new DefaultHandler2() {
            @Override
            public void comment(final char[] ch, final int start, final int length) {
                result.append('#').append(ch, start, length).append('#');
            }

            @Override
            public void startDTD(final String name, final String publicId, final String systemId) {
                result.append('!').append(name).append('|').append(publicId).append('|').append(systemId).append('!');
            }
        };

        final SAXParser parser = new SAXParser();
        parser.setContentHandler(handler);
        parser.setProperty("http://xml.org/sax/properties/lexical-handler", handler);
        parser.parse(new InputSource(new StringReader(html)));
        return result.toString();
    }
}
