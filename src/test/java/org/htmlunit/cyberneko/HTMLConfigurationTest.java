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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;

import org.htmlunit.cyberneko.filters.DefaultFilter;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XNIException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link HTMLConfiguration}.
 *
 * @author Ronald Brill
 */
public class HTMLConfigurationTest {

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
}
