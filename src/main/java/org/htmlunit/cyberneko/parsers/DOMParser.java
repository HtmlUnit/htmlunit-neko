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

import org.htmlunit.cyberneko.HTMLConfiguration;
import org.htmlunit.cyberneko.HTMLElementsProvider;
import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.DocumentImpl;
import org.htmlunit.cyberneko.xerces.parsers.AbstractDOMParser;

/**
 * A DOM parser for HTML documents.
 *
 * @author Andy Clark
 * @author Ronald Brill
 */
public class DOMParser extends AbstractDOMParser {

    /**
     * Creates a DOM parser with the default HTML configuration.
     *
     * @param documentClass the class of the documents to create
     */
    public DOMParser(final Class<? extends DocumentImpl> documentClass) {
        super(new HTMLConfiguration(), documentClass);
    }

    /**
     * Ctor using a custom {@link HTMLElementsProvider}.
     * @param htmlElementsProvider the custom {@link HTMLElementsProvider}
     * @param documentClass the {@link DocumentImpl} to be used
     */
    public DOMParser(final HTMLElementsProvider htmlElementsProvider,
                        final Class<? extends DocumentImpl> documentClass) {
        super(new HTMLConfiguration(htmlElementsProvider), documentClass);
    }

    @Override
    protected DocumentImpl createDocumentInstance() throws ReflectiveOperationException {
        if (fDocumentClass == HTMLDocumentImpl.class) {
            return new HTMLDocumentImpl();
        }
        return super.createDocumentInstance();
    }
}
