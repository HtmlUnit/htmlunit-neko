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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import org.htmlunit.cyberneko.filters.DefaultFilter;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.NamespaceContext;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLLocator;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLConfigurationException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLDocumentFilter;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link HTMLConfiguration}.
 *
 * @author Ronald Brill
 */
public class HTMLConfigurationTest {

    /** A filter with a feature and a property default. */
    private static final class FilterWithDefaults extends DefaultFilter {
        static final String REPORT_ERRORS = "http://cyberneko.org/html/features/report-errors";
        static final String NAMES_ELEMS = "http://cyberneko.org/html/properties/names/elems";

        @Override
        public String[] getRecognizedFeatures() {
            return new String[] {REPORT_ERRORS};
        }

        @Override
        public Boolean getFeatureDefault(final String featureId) {
            return REPORT_ERRORS.equals(featureId) ? Boolean.FALSE : null;
        }

        @Override
        public String[] getRecognizedProperties() {
            return new String[] {NAMES_ELEMS};
        }

        @Override
        public Object getPropertyDefault(final String propertyId) {
            return NAMES_ELEMS.equals(propertyId) ? "upper" : null;
        }
    }

    /**
     * Setting the filters replaces the components of the previous filters.
     */
    @Test
    public void filtersReplacePreviousFilters() {
        final HTMLConfiguration config = new HTMLConfiguration();
        final int initial = config.getHtmlComponents().size();

        final XMLDocumentFilter[] filters = {new FilterWithDefaults()};
        config.setProperty(HTMLConfiguration.FILTERS, filters);
        config.setProperty(HTMLConfiguration.FILTERS, filters);
        config.setProperty(HTMLConfiguration.FILTERS, filters);
        assertEquals(initial + 1, config.getHtmlComponents().size());

        config.setProperty(HTMLConfiguration.FILTERS, new XMLDocumentFilter[] {new FilterWithDefaults(),
            new FilterWithDefaults()});
        assertEquals(initial + 2, config.getHtmlComponents().size());

        config.setProperty(HTMLConfiguration.FILTERS, new XMLDocumentFilter[0]);
        assertEquals(initial, config.getHtmlComponents().size());

        config.setProperty(HTMLConfiguration.FILTERS, null);
        assertEquals(initial, config.getHtmlComponents().size());
    }

    /**
     * The defaults of a filter do not overwrite values set before.
     */
    @Test
    public void filterDefaultsDoNotOverwriteSettings() {
        final HTMLConfiguration config = new HTMLConfiguration();
        config.setFeature(FilterWithDefaults.REPORT_ERRORS, true);
        config.setProperty(FilterWithDefaults.NAMES_ELEMS, "lower");

        config.setProperty(HTMLConfiguration.FILTERS, new XMLDocumentFilter[] {new FilterWithDefaults()});

        assertTrue(config.getFeature(FilterWithDefaults.REPORT_ERRORS));
        assertEquals("lower", config.getProperty(FilterWithDefaults.NAMES_ELEMS));
    }

    /**
     * A RuntimeException thrown by a handler has to close the streams like an XNIException.
     * @throws Exception on error
     */
    @Test
    public void runtimeExceptionFromHandlerClosesStreams() throws Exception {
        final HTMLConfiguration config = new HTMLConfiguration();
        final boolean[] closed = {false};
        final StringReader pushed = new StringReader("<b>x</b>") {
            @Override
            public void close() {
                closed[0] = true;
                super.close();
            }
        };

        config.setDocumentHandler(new DefaultFilter() {
            @Override
            public void endElement(final QName element, final Augmentations augs) throws XNIException {
                if ("script".equals(element.getRawname())) {
                    config.pushInputSource(new XMLInputSource(null, null, null, pushed, null));
                }
            }

            @Override
            public void startElement(final QName element, final XMLAttributes attrs, final Augmentations augs)
                    throws XNIException {
                if ("b".equals(element.getRawname())) {
                    throw new IllegalStateException("handler failed");
                }
            }
        });

        final XMLInputSource in = new XMLInputSource(null, "foo", null,
                new StringReader("<script></script><p>text</p>"), null);
        final IllegalStateException e = assertThrows(IllegalStateException.class, () -> config.parse(in));
        assertEquals("handler failed", e.getMessage());
        assertTrue(closed[0]);
    }

    /**
     * endDocument() must not change the configured ignore-outside-content state.
     * @throws Exception on error
     */
    @Test
    public void endDocumentKeepsIgnoreOutsideContent() throws Exception {
        final HTMLConfiguration config = new HTMLConfiguration();
        config.setDocumentHandler(new DefaultFilter());

        config.parse(new XMLInputSource(null, "foo", null,
                new StringReader("<html><body>x</body></html><p>after"), null));

        assertFalse(config.getTagBalancer().fIgnoreOutsideContent);
        assertFalse(config.getFeature("http://cyberneko.org/html/features/balance-tags/ignore-outside-content"));
    }

    /**
     * Pull parsing ({@code parse(false)} until it returns false) sends the same events
     * as parsing in one go, endDocument included; the end of an evaluation
     * (document.write()) is not the end of the document.
     * @throws Exception on error
     */
    @Test
    public void pullParsingSendsEndDocument() throws Exception {
        pullParsing("<p>a</p>", null);
        pullParsing("", null);
        pullParsing("text", null);
        pullParsing("<!-- comment", null);
        pullParsing("<plaintext>abc", null);
        pullParsing("<script>x", null);
        pullParsing("<textarea>t", null);
        pullParsing("<body><script></script>tail", "incremental");
        pullParsing("<body><script></script>tail", "evaluate");
        pullParsing("<body><script></script>tail", "evaluate-plaintext");
    }

    private static void pullParsing(final String html, final String write) throws Exception {
        final List<String> expected = parse(html, write, false);
        assertEquals("[startDocument]", expected.subList(0, 1).toString(), html);
        assertEquals("[endDocument]", expected.subList(expected.size() - 1, expected.size()).toString(), html);
        assertEquals(1L, expected.stream().filter("endDocument"::equals).count(), html);

        assertEquals(expected, parse(html, write, true), html);
    }

    private static List<String> parse(final String html, final String write, final boolean pull)
            throws Exception {
        final List<String> events = new ArrayList<>();
        final HTMLConfiguration config = new HTMLConfiguration();
        final DefaultFilter filter = new DefaultFilter() {
            private boolean written_;

            @Override
            public void startDocument(final XMLLocator locator, final String encoding,
                    final NamespaceContext nscontext, final Augmentations augs) throws XNIException {
                events.add("startDocument");
            }

            @Override
            public void startElement(final QName element, final XMLAttributes attrs, final Augmentations augs)
                    throws XNIException {
                events.add("(" + element.getLocalpart());
            }

            @Override
            public void endElement(final QName element, final Augmentations augs) throws XNIException {
                events.add(")" + element.getLocalpart());
                if (write != null && !written_ && "script".equals(element.getLocalpart())) {
                    written_ = true;
                    if ("incremental".equals(write)) {
                        final HTMLScanner.IncrementalEvaluation evaluation =
                                config.startIncrementalEvaluation("written");
                        evaluation.evaluate("<b>w</b>");
                        evaluation.evaluate("<i>x");
                        evaluation.finish();
                    }
                    else {
                        final String content = "evaluate".equals(write) ? "<b>w</b><i>x" : "<b>w</b><plaintext>p";
                        config.evaluateInputSource(new XMLInputSource(null, "written", null,
                                new StringReader(content), null));
                    }
                }
            }

            @Override
            public void characters(final XMLString text, final Augmentations augs) throws XNIException {
                events.add("\"" + text);
            }

            @Override
            public void comment(final XMLString text, final Augmentations augs) throws XNIException {
                events.add("#" + text);
            }

            @Override
            public void endDocument(final Augmentations augs) throws XNIException {
                events.add("endDocument");
            }
        };
        config.setProperty("http://cyberneko.org/html/properties/filters", new XMLDocumentFilter[] {filter});
        config.setDocumentHandler(new DefaultFilter());

        final XMLInputSource source = new XMLInputSource(null, "foo", null, new StringReader(html), "UTF-8");
        if (pull) {
            config.setInputSource(source);
            while (config.parse(false)) {
                // pull the next part
            }
        }
        else {
            config.parse(source);
        }
        return events;
    }

    /**
     * A recognized feature/property without a value is known but not set.
     */
    @Test
    public void recognizedWithoutValue() {
        final HTMLConfiguration config = new HTMLConfiguration();
        assertThrows(XMLConfigurationException.class, () -> config.getFeature("my-feature"));
        assertThrows(XMLConfigurationException.class, () -> config.setFeature("my-feature", true));
        assertThrows(XMLConfigurationException.class, () -> config.getProperty("my-property"));
        assertThrows(XMLConfigurationException.class, () -> config.setProperty("my-property", "x"));

        config.addRecognizedFeatures(null);
        config.addRecognizedProperties(null);
        config.addRecognizedFeatures(new String[] {"my-feature"});
        config.addRecognizedProperties(new String[] {"my-property"});
        assertFalse(config.getFeature("my-feature"));
        assertNull(config.getProperty("my-property"));

        config.setFeature("my-feature", true);
        config.setProperty("my-property", "x");
        // already known, the value is not changed
        config.addRecognizedFeatures(new String[] {"my-feature"});
        config.addRecognizedProperties(new String[] {"my-property"});
        assertTrue(config.getFeature("my-feature"));
        assertEquals("x", config.getProperty("my-property"));

        // still recognized
        config.setProperty("my-property", null);
        assertNull(config.getProperty("my-property"));
    }
}
