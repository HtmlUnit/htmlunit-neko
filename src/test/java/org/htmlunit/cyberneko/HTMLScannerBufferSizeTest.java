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
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.StringReader;
import java.time.Duration;

import org.htmlunit.cyberneko.filters.DefaultFilter;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;

/**
 * The size of the reader buffer must not change the result: every construct is cut at every
 * possible position by the end of the buffer.
 *
 * @author Ronald Brill
 */
public class HTMLScannerBufferSizeTest {

    private static final int MIN_SIZE = 16;

    /** Text with line breaks, entities, U+0000 and surrogates. */
    @Test
    public void text() throws Exception {
        assertSameResult("<p>some text\nline\r\nnext\rlast &amp; more\u0000text \uD83D\uDE00 end</p>\r\n\r\ntail");
    }

    /** Comments with dashes and line breaks. */
    @Test
    public void comment() throws Exception {
        assertSameResult("a<!-- one - two -- three --- \r\n four\u0000 \uD83D\uDE00 --!x --!>b<!----->c<!-- not closed -");
    }

    /** CDATA sections. */
    @Test
    public void cdata() throws Exception {
        final String html = "a<svg><![CDATA[ one ] two ]] three > \r\n four\u0000 ]]]></svg>b<![CDATA[ > ]]>c";
        assertSameResult(html, HTMLScanner.CDATA_SECTIONS);
        assertSameResult(html, HTMLScanner.CDATA_SECTIONS, HTMLScanner.CDATA_EARLY_CLOSING);
        assertSameResult(html);
    }

    /** Content that is not parsed: iframe, noframes, noembed. */
    @Test
    public void rawText() throws Exception {
        assertSameResult("a<iframe>x < y </ifram> \r\n</iframes>\u0000 \uD83D\uDE00</IFrame >b"
                + "<noframes><p>\rx</p></noframes>c<noembed>not closed </noembe");
    }

    /** Everything after plaintext. */
    @Test
    public void plaintext() throws Exception {
        assertSameResult("a<plaintext>x < y &amp; \r\n\r</plaintext>\u0000 \uD83D\uDE00 end\n");
    }

    /** Smaller buffers than possible; the parser was in an endless loop or failed with an exception. */
    @Test
    public void tooSmall() throws Exception {
        final String html = "<!DOCTYPE html><p title='a=b &amp; c'>a&amp;b &notin; \r\n</p><!-- c --><script>x</script>";
        final String expected = parse(html, 2048);
        for (int size = -1; size < 16; size++) {
            final int bufferSize = size;
            assertTimeoutPreemptively(Duration.ofSeconds(10),
                    () -> assertEquals(expected, parse(html, bufferSize), "buffer size " + bufferSize));
        }
    }

    private static void assertSameResult(final String html, final String... features) throws Exception {
        // the prefix moves the content, so the end of the buffer is at every position
        for (int prefix = 0; prefix < MIN_SIZE; prefix++) {
            final String moved = "x".repeat(prefix) + html;
            final String expected = parse(moved, 2048, features);
            for (int size = MIN_SIZE; size < MIN_SIZE + 5; size++) {
                assertEquals(expected, parse(moved, size, features), "prefix " + prefix + " buffer size " + size);
            }
        }
    }

    private static String parse(final String html, final int bufferSize, final String... features) throws Exception {
        final Collector collector = new Collector();
        final HTMLConfiguration config = new HTMLConfiguration();
        config.setProperty(HTMLScanner.READER_BUFFER_SIZE, String.valueOf(bufferSize));
        config.setFeature("http://cyberneko.org/html/features/augmentations", true);
        for (final String feature : features) {
            config.setFeature(feature, true);
        }
        config.setDocumentHandler(collector);
        config.parse(new XMLInputSource(null, "test", null, new StringReader(html), null));
        return collector.result_.toString();
    }

    /** Collects the events; the text may be reported in parts. */
    private static final class Collector extends DefaultFilter {
        private final StringBuilder result_ = new StringBuilder();
        private boolean text_;

        private void add(final String event, final Augmentations augs) {
            text_ = false;
            result_.append('\n').append(event);
            if (augs != null) {
                result_.append(" @").append(augs.getBeginLineNumber()).append(',').append(augs.getBeginColumnNumber())
                    .append(',').append(augs.getBeginCharacterOffset()).append('-').append(augs.getEndLineNumber())
                    .append(',').append(augs.getEndColumnNumber()).append(',').append(augs.getEndCharacterOffset());
            }
        }

        @Override
        public void startElement(final QName element, final XMLAttributes attributes, final Augmentations augs) {
            add('<' + element.getRawname(), augs);
        }

        @Override
        public void endElement(final QName element, final Augmentations augs) {
            add("</" + element.getRawname(), augs);
        }

        @Override
        public void comment(final XMLString text, final Augmentations augs) {
            add("!" + text, augs);
        }

        @Override
        public void startCDATA(final Augmentations augs) {
            add("[", augs);
        }

        @Override
        public void endCDATA(final Augmentations augs) {
            add("]", augs);
        }

        @Override
        public void characters(final XMLString text, final Augmentations augs) {
            if (!text_) {
                result_.append('\n');
                text_ = true;
            }
            result_.append(text);
        }
    }
}
