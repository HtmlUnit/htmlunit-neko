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
package org.htmlunit.cyberneko.parsers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * The error handler of all parsers is used and returned.
 *
 * @author Ronald Brill
 */
public class ErrorHandlerTest {

    private static final String REPORT_ERRORS = "http://cyberneko.org/html/features/report-errors";
    private static final String HTML = "<div></span><b>x";

    @Test
    public void saxParser() throws Exception {
        final SAXParser parser = new SAXParser();
        assertNull(parser.getErrorHandler());

        final CountingHandler first = new CountingHandler();
        parser.setErrorHandler(first);
        assertSame(first, parser.getErrorHandler());
        parser.parse(source());
        assertEquals(0, first.count_);

        parser.setFeature(REPORT_ERRORS, true);
        parser.parse(source());
        final int expected = first.count_;
        assertTrue(expected > 0);

        final CountingHandler second = new CountingHandler();
        parser.setErrorHandler(second);
        assertSame(second, parser.getErrorHandler());
        parser.parse(source());
        assertEquals(expected, first.count_);
        assertEquals(expected, second.count_);

        parser.setErrorHandler(null);
        assertNull(parser.getErrorHandler());
        parser.parse(source());
        assertEquals(expected, second.count_);
    }

    @Test
    public void domParser() throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        assertNull(parser.getErrorHandler());

        final CountingHandler handler = new CountingHandler();
        parser.setErrorHandler(handler);
        assertSame(handler, parser.getErrorHandler());

        parser.setFeature(REPORT_ERRORS, true);
        parser.parse(source());
        assertTrue(handler.count_ > 0);
    }

    @Test
    public void domFragmentParser() throws Exception {
        final DOMFragmentParser parser = new DOMFragmentParser();
        assertNull(parser.getErrorHandler());

        final CountingHandler handler = new CountingHandler();
        parser.setErrorHandler(handler);
        assertSame(handler, parser.getErrorHandler());

        parser.setFeature(REPORT_ERRORS, true);
        parser.parse(source(), new HTMLDocumentImpl().createDocumentFragment());
        final int expected = handler.count_;
        assertTrue(expected > 0);

        parser.setErrorHandler(null);
        assertNull(parser.getErrorHandler());
        parser.parse(source(), new HTMLDocumentImpl().createDocumentFragment());
        assertEquals(expected, handler.count_);
    }

    private static InputSource source() {
        return new InputSource(new StringReader(HTML));
    }

    private static final class CountingHandler extends DefaultHandler {
        private int count_;

        @Override
        public void warning(final SAXParseException e) {
            count_++;
        }

        @Override
        public void error(final SAXParseException e) {
            count_++;
        }
    }
}
