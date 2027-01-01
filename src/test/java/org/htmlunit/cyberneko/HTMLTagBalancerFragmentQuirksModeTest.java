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
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Tests for {@link HTMLTagBalancer#FRAGMENT_QUIRKS_MODE}.
 *
 * @author Ronald Brill
 */
public class HTMLTagBalancerFragmentQuirksModeTest {

    private static final String DOCUMENT_FRAGMENT = "http://cyberneko.org/html/features/balance-tags/document-fragment";
    private static final String TABLE_IN_P = "<p>a<table></table>";
    private static final String CLOSED = "(p)p(table)table";
    private static final String NESTED = "(p(table)table)p";

    @Test
    public void fragment() throws Exception {
        final SAXParser parser = new SAXParser();
        parser.setFeature(DOCUMENT_FRAGMENT, true);
        assertEquals(CLOSED, parse(parser, TABLE_IN_P));

        parser.setFeature(HTMLTagBalancer.FRAGMENT_QUIRKS_MODE, true);
        assertEquals(NESTED, parse(parser, TABLE_IN_P));

        parser.setFeature(HTMLTagBalancer.FRAGMENT_QUIRKS_MODE, false);
        assertEquals(CLOSED, parse(parser, TABLE_IN_P));
    }

    /** A doctype inside a fragment is ignored. */
    @Test
    public void fragmentWithDoctype() throws Exception {
        final SAXParser parser = new SAXParser();
        parser.setFeature(DOCUMENT_FRAGMENT, true);
        assertEquals(CLOSED,
                parse(parser, "<!DOCTYPE HTML PUBLIC \"-//W3C//DTD HTML 4.0 Transitional//EN\">" + TABLE_IN_P));

        parser.setFeature(HTMLTagBalancer.FRAGMENT_QUIRKS_MODE, true);
        assertEquals(NESTED, parse(parser, "<!DOCTYPE html>" + TABLE_IN_P));
    }

    /** The feature has no effect for a document. */
    @Test
    public void document() throws Exception {
        for (final boolean quirks : new boolean[] {false, true}) {
            final SAXParser parser = new SAXParser();
            parser.setFeature(HTMLTagBalancer.FRAGMENT_QUIRKS_MODE, quirks);
            assertEquals("(html(head)head(body" + NESTED + ")body)html", parse(parser, TABLE_IN_P));
            assertEquals("(html(head)head(body" + CLOSED + ")body)html", parse(parser, "<!DOCTYPE html>" + TABLE_IN_P));
        }
    }

    private static String parse(final SAXParser parser, final String html) throws Exception {
        final StringBuilder result = new StringBuilder();
        parser.setContentHandler(new DefaultHandler() {
            @Override
            public void startElement(final String uri, final String localName, final String qName,
                    final Attributes attributes) {
                result.append('(').append(qName);
            }

            @Override
            public void endElement(final String uri, final String localName, final String qName) {
                result.append(')').append(qName);
            }
        });
        parser.parse(new InputSource(new StringReader(html)));
        return result.toString();
    }
}
