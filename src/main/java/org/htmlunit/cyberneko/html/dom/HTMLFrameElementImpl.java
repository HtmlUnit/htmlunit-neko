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
package org.htmlunit.cyberneko.html.dom;

import org.w3c.dom.Document;
import org.w3c.dom.html.HTMLFrameElement;

/**
 * Implementation of the {@link org.w3c.dom.html.HTMLFrameElement} interface.
 *
 * @author <a href="mailto:arkin@exoffice.com">Assaf Arkin</a>
 * @see org.w3c.dom.html.HTMLFrameElement
 * @see org.htmlunit.cyberneko.xerces.dom.ElementImpl
 */
public class HTMLFrameElementImpl extends HTMLElementImpl implements HTMLFrameElement {

    @Override
    public String getFrameBorder() {
        return getAttribute("frameborder");
    }

    @Override
    public void setFrameBorder(final String frameBorder) {
        setAttribute("frameborder", frameBorder);
    }

    @Override
    public String getLongDesc() {
        return getAttribute("longdesc");
    }

    @Override
    public void setLongDesc(final String longDesc) {
        setAttribute("longdesc", longDesc);
    }

    @Override
    public String getMarginHeight() {
        return getAttribute("marginheight");
    }

    @Override
    public void setMarginHeight(final String marginHeight) {
        setAttribute("marginheight", marginHeight);
    }

    @Override
    public String getMarginWidth() {
        return getAttribute("marginwidth");
    }

    @Override
    public void setMarginWidth(final String marginWidth) {
        setAttribute("marginwidth", marginWidth);
    }

    @Override
    public String getName() {
        return getAttribute("name");
    }

    @Override
    public void setName(final String name) {
        setAttribute("name", name);
    }

    @Override
    public boolean getNoResize() {
        return getBinary("noresize");
    }

    @Override
    public void setNoResize(final boolean noResize) {
        setAttribute("noresize", noResize);
    }

    @Override
    public String getScrolling() {
        return capitalize(getAttribute("scrolling"));
    }

    @Override
    public void setScrolling(final String scrolling) {
        setAttribute("scrolling", scrolling);
    }

    @Override
    public String getSrc() {
        return getAttribute("src");
    }

    @Override
    public void setSrc(final String src) {
        setAttribute("src", src);
    }

    /**
     * Constructor requires owner document.
     *
     * @param owner The owner HTML document
     * @param name The tag name of the element
     */
    public HTMLFrameElementImpl(final HTMLDocumentImpl owner, final String name) {
        super(owner, name);
    }

    @Override
    public Document getContentDocument() {
        // TODO Auto-generated method stub
        return null;
    }
}
