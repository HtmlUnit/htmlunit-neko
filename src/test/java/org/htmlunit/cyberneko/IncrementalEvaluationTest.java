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
package org.htmlunit.cyberneko;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.htmlunit.cyberneko.filters.DefaultFilter;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLDocumentFilter;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link HTMLScanner.IncrementalEvaluation}; simulates document.write() calls
 * made by a script.
 *
 * @author Ronald Brill
 */
public class IncrementalEvaluationTest {

    /**
     * The start tag is split over two writes.
     * @throws Exception on error
     */
    @Test
    public void splitStartTag() throws Exception {
        test("<body><script></script></body>",
                new String[] {"<a href='x", "'>link</a>"},
                "(html", "(head", ")head", "(body", "(script", ")script",
                "~<a href='x", "~'>link</a>", "(a[href=x]", "\"link", ")a", ")body", ")html");
    }

    /**
     * The comment is split over two writes.
     * @throws Exception on error
     */
    @Test
    public void splitComment() throws Exception {
        test("<body><script></script></body>",
                new String[] {"<!-- ", "x -->", "<p>t</p>"},
                "(html", "(head", ")head", "(body", "(script", ")script",
                "~<!-- ", "~x -->", "#comment  x ", "~<p>t</p>", "(p", "\"t", ")p", ")body", ")html");
    }

    /**
     * Text is processed directly.
     * @throws Exception on error
     */
    @Test
    public void text() throws Exception {
        test("<body><script></script></body>",
                new String[] {"1 < 2", " and 3 > 2"},
                "(html", "(head", ")head", "(body", "(script", ")script",
                "~1 < 2", "\"1 ", "\"<", "\" 2", "~ and 3 > 2", "\" and 3 > 2", ")body", ")html");
    }

    /**
     * The content of a textarea is raw text, also if written by many calls.
     * @throws Exception on error
     */
    @Test
    public void textareaManyWrites() throws Exception {
        test("<body><script></script></body>",
                new String[] {"<textarea>", "<b>x</b>", "</textarea>"},
                "(html", "(head", ")head", "(body", "(script", ")script",
                "~<textarea>", "(textarea", "~<b>x</b>", "\"<b>x", "\"</b>", "~</textarea>", ")textarea",
                ")body", ")html");
    }

    /**
     * The content of a script is only processed if complete.
     * @throws Exception on error
     */
    @Test
    public void scriptManyWrites() throws Exception {
        test("<body><script></script></body>",
                new String[] {"<script>var a = '", "<b>';", "</scr", "ipt>"},
                "(html", "(head", ")head", "(body", "(script", ")script",
                "~<script>var a = '", "(script", "~<b>';", "~</scr", "~ipt>", "\"var a = '<b>';", ")script",
                ")body", ")html");
    }

    /**
     * The incomplete rest is continued with the content of the document.
     * @throws Exception on error
     */
    @Test
    public void finishWithIncompleteMarkup() throws Exception {
        test("<body><script></script> id='s'>x</span></body>",
                new String[] {"<span"},
                "(html", "(head", ")head", "(body", "(script", ")script",
                "~<span", "(span[id=s]", "\"x", ")span", ")body", ")html");
    }

    /**
     * The document content is part of the raw text if the written raw text element is not closed.
     * @throws Exception on error
     */
    @Test
    public void finishInsideTextarea() throws Exception {
        test("<body><script></script><b>x</b></textarea><p>p</p></body>",
                new String[] {"<textarea>a"},
                "(html", "(head", ")head", "(body", "(script", ")script",
                "~<textarea>a", "(textarea", "\"a", "\"<b>x", "\"</b>", ")textarea", "(p", "\"p", ")p",
                ")body", ")html");
    }

    /**
     * A script-created parser (document.open(), document.write(), document.close()).
     * The incomplete start tag at the end is dropped (eof-in-tag).
     * @throws Exception on error
     */
    @Test
    public void scriptCreatedParser() throws Exception {
        final HTMLConfiguration parser = new HTMLConfiguration();
        final WriteFilter filter = new WriteFilter(parser, new String[0]);
        parser.setProperty("http://cyberneko.org/html/properties/filters", new XMLDocumentFilter[] {filter});

        final HTMLScanner.IncrementalEvaluation evaluation = parser.startScriptCreatedParser("written");
        filter.events_.add("~<p>a");
        evaluation.evaluate("<p>a");
        filter.events_.add("~b</p><div");
        evaluation.evaluate("b</p><div");
        filter.events_.add("~close");
        parser.closeScriptCreatedParser(evaluation);

        assertEquals(Arrays.asList("~<p>a", "(html", "(head", ")head", "(body", "(p", "\"a",
                "~b</p><div", "\"b", ")p", "~close", ")body", ")html").toString(),
                filter.events_.toString());
    }

    private static void test(final String html, final String[] writes, final String... expected)
            throws Exception {
        final HTMLConfiguration parser = new HTMLConfiguration();
        final WriteFilter filter = new WriteFilter(parser, writes);
        parser.setProperty("http://cyberneko.org/html/properties/filters", new XMLDocumentFilter[] {filter});
        final XMLInputSource source = new XMLInputSource(null, "myTest", null, new StringReader(html), "UTF-8");
        parser.parse(source);

        assertEquals(Arrays.asList(expected).toString(), filter.events_.toString());
    }

    private static final class WriteFilter extends DefaultFilter {
        private final List<String> events_ = new ArrayList<>();
        private final HTMLConfiguration configuration_;
        private final String[] writes_;
        private boolean written_;

        WriteFilter(final HTMLConfiguration config, final String[] writes) {
            configuration_ = config;
            writes_ = writes;
        }

        @Override
        public void startElement(final QName element, final XMLAttributes attrs, final Augmentations augs)
                throws XNIException {
            final StringBuilder event = new StringBuilder("(").append(element.getLocalpart().toLowerCase());
            for (int i = 0; i < attrs.getLength(); i++) {
                event.append('[').append(attrs.getQName(i)).append('=').append(attrs.getValue(i)).append(']');
            }
            events_.add(event.toString());
        }

        @Override
        public void endElement(final QName element, final Augmentations augs) throws XNIException {
            events_.add(")" + element.getLocalpart().toLowerCase());
            if (!written_ && "script".equalsIgnoreCase(element.getLocalpart())) {
                written_ = true;
                // act as if a script would call document.write()
                final HTMLScanner.IncrementalEvaluation evaluation =
                        configuration_.startIncrementalEvaluation("written");
                for (final String write : writes_) {
                    events_.add("~" + write);
                    evaluation.evaluate(write);
                }
                evaluation.finish();
            }
        }

        @Override
        public void characters(final XMLString text, final Augmentations augs) throws XNIException {
            events_.add("\"" + text);
        }

        @Override
        public void comment(final XMLString text, final Augmentations augs) throws XNIException {
            events_.add("#comment " + text);
        }
    }
}
