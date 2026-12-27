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

import java.io.StringWriter;
import java.util.Locale;

import org.htmlunit.cyberneko.filters.NamespaceBinder;
import org.htmlunit.cyberneko.util.FastHashMap;
import org.htmlunit.cyberneko.xerces.dom.DocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.ElementImpl;
import org.w3c.dom.Attr;
import org.w3c.dom.DOMException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.html.HTMLBodyElement;
import org.w3c.dom.html.HTMLCollection;
import org.w3c.dom.html.HTMLDocument;
import org.w3c.dom.html.HTMLElement;
import org.w3c.dom.html.HTMLFrameSetElement;
import org.w3c.dom.html.HTMLHeadElement;
import org.w3c.dom.html.HTMLHtmlElement;
import org.w3c.dom.html.HTMLTitleElement;

/**
 * Implements an HTML document. Provides access to the top level element in the
 * document, its body and title.
 * <p>
 * Several methods create new nodes of all basic types (comment, text, element,
 * etc.). These methods create new nodes but do not place them in the document
 * tree. The nodes may be placed in the document tree using {@link
 * org.w3c.dom.Node#appendChild} or {@link org.w3c.dom.Node#insertBefore}, or
 * they may be placed in some other document tree.</p>
 * <p>
 * Note: &lt;FRAMESET&gt; documents are not supported at the moment, neither
 * are direct document writing ({@link #open}, {@link #write}) and HTTP attribute
 * methods ({@link #getURL}, {@link #getCookie}).</p>
 *
 * @author <a href="mailto:arkin@exoffice.com">Assaf Arkin</a>
 * @see org.w3c.dom.html.HTMLDocument
 */
public class HTMLDocumentImpl extends DocumentImpl implements HTMLDocument {

    /**
     * Holds <code>HTMLCollectionImpl</code> object with live collection of all
     * anchors in document. This reference is on demand only once.
     */
    private HTMLCollectionImpl    anchors_;

    /**
     * Holds <code>HTMLCollectionImpl</code> object with live collection of all
     * forms in document. This reference is on demand only once.
     */
    private HTMLCollectionImpl    forms_;

    /**
     * Holds <code>HTMLCollectionImpl</code> object with live collection of all
     * images in document. This reference is on demand only once.
     */
    private HTMLCollectionImpl    images_;

    /**
     * Holds <code>HTMLCollectionImpl</code> object with live collection of all
     * links in document. This reference is on demand only once.
     */
    private HTMLCollectionImpl    links_;

    /**
     * Holds <code>HTMLCollectionImpl</code> object with live collection of all
     * applets in document. This reference is on demand only once.
     */
    private HTMLCollectionImpl    applets_;

    /**
     * Holds string writer used by direct manipulation operation ({@link #open}.
     * {@link #write}, etc) to write new contents into the document and parse
     * that text into a document tree.
     */
    private StringWriter        writer_;

    /**
     * Shared lookup table of specialized HTML element subclasses keyed by both
     * uppercase and lowercase tag names. Plain {@link HTMLElementImpl} tags are
     * omitted and fall straight through to {@code new HTMLElementImpl(this, tagName)}.
     */
    private static final FastHashMap<String, ElementEntry> ELEMENT_TYPES = new FastHashMap<>(256, 0.5f);

    static {
        register("A", HTMLAnchorElementImpl.class, HTMLAnchorElementImpl::new);
        register("APPLET", HTMLAppletElementImpl.class, HTMLAppletElementImpl::new);
        register("AREA", HTMLAreaElementImpl.class, HTMLAreaElementImpl::new);
        register("BASE", HTMLBaseElementImpl.class, HTMLBaseElementImpl::new);
        register("BASEFONT", HTMLBaseFontElementImpl.class, HTMLBaseFontElementImpl::new);
        register("BLOCKQUOTE", HTMLQuoteElementImpl.class, HTMLQuoteElementImpl::new);
        register("BODY", HTMLBodyElementImpl.class, HTMLBodyElementImpl::new);
        register("BR", HTMLBRElementImpl.class, HTMLBRElementImpl::new);
        register("BUTTON", HTMLButtonElementImpl.class, HTMLButtonElementImpl::new);
        register("DEL", HTMLModElementImpl.class, HTMLModElementImpl::new);
        register("DIR", HTMLDirectoryElementImpl.class, HTMLDirectoryElementImpl::new);
        register("DIV", HTMLDivElementImpl.class, HTMLDivElementImpl::new);
        register("DL", HTMLDListElementImpl.class, HTMLDListElementImpl::new);
        register("FIELDSET", HTMLFieldSetElementImpl.class, HTMLFieldSetElementImpl::new);
        register("FONT", HTMLFontElementImpl.class, HTMLFontElementImpl::new);
        register("FORM", HTMLFormElementImpl.class, HTMLFormElementImpl::new);
        register("FRAME", HTMLFrameElementImpl.class, HTMLFrameElementImpl::new);
        register("FRAMESET", HTMLFrameSetElementImpl.class, HTMLFrameSetElementImpl::new);
        register("HEAD", HTMLHeadElementImpl.class, HTMLHeadElementImpl::new);
        register("H1", HTMLHeadingElementImpl.class, HTMLHeadingElementImpl::new);
        register("H2", HTMLHeadingElementImpl.class, HTMLHeadingElementImpl::new);
        register("H3", HTMLHeadingElementImpl.class, HTMLHeadingElementImpl::new);
        register("H4", HTMLHeadingElementImpl.class, HTMLHeadingElementImpl::new);
        register("H5", HTMLHeadingElementImpl.class, HTMLHeadingElementImpl::new);
        register("H6", HTMLHeadingElementImpl.class, HTMLHeadingElementImpl::new);
        register("HR", HTMLHRElementImpl.class, HTMLHRElementImpl::new);
        register("HTML", HTMLHtmlElementImpl.class, HTMLHtmlElementImpl::new);
        register("IFRAME", HTMLIFrameElementImpl.class, HTMLIFrameElementImpl::new);
        register("IMG", HTMLImageElementImpl.class, HTMLImageElementImpl::new);
        register("INPUT", HTMLInputElementImpl.class, HTMLInputElementImpl::new);
        register("INS", HTMLModElementImpl.class, HTMLModElementImpl::new);
        register("ISINDEX", HTMLIsIndexElementImpl.class, HTMLIsIndexElementImpl::new);
        register("LABEL", HTMLLabelElementImpl.class, HTMLLabelElementImpl::new);
        register("LEGEND", HTMLLegendElementImpl.class, HTMLLegendElementImpl::new);
        register("LI", HTMLLIElementImpl.class, HTMLLIElementImpl::new);
        register("LINK", HTMLLinkElementImpl.class, HTMLLinkElementImpl::new);
        register("MAP", HTMLMapElementImpl.class, HTMLMapElementImpl::new);
        register("MENU", HTMLMenuElementImpl.class, HTMLMenuElementImpl::new);
        register("META", HTMLMetaElementImpl.class, HTMLMetaElementImpl::new);
        register("OBJECT", HTMLObjectElementImpl.class, HTMLObjectElementImpl::new);
        register("OL", HTMLOListElementImpl.class, HTMLOListElementImpl::new);
        register("OPTGROUP", HTMLOptGroupElementImpl.class, HTMLOptGroupElementImpl::new);
        register("OPTION", HTMLOptionElementImpl.class, HTMLOptionElementImpl::new);
        register("P", HTMLParagraphElementImpl.class, HTMLParagraphElementImpl::new);
        register("PARAM", HTMLParamElementImpl.class, HTMLParamElementImpl::new);
        register("PRE", HTMLPreElementImpl.class, HTMLPreElementImpl::new);
        register("Q", HTMLQuoteElementImpl.class, HTMLQuoteElementImpl::new);
        register("SCRIPT", HTMLScriptElementImpl.class, HTMLScriptElementImpl::new);
        register("SELECT", HTMLSelectElementImpl.class, HTMLSelectElementImpl::new);
        register("STYLE", HTMLStyleElementImpl.class, HTMLStyleElementImpl::new);
        register("TABLE", HTMLTableElementImpl.class, HTMLTableElementImpl::new);
        register("CAPTION", HTMLTableCaptionElementImpl.class, HTMLTableCaptionElementImpl::new);
        register("TD", HTMLTableCellElementImpl.class, HTMLTableCellElementImpl::new);
        register("TH", HTMLTableCellElementImpl.class, HTMLTableCellElementImpl::new);
        register("COL", HTMLTableColElementImpl.class, HTMLTableColElementImpl::new);
        register("COLGROUP", HTMLTableColElementImpl.class, HTMLTableColElementImpl::new);
        register("TR", HTMLTableRowElementImpl.class, HTMLTableRowElementImpl::new);
        register("TBODY", HTMLTableSectionElementImpl.class, HTMLTableSectionElementImpl::new);
        register("THEAD", HTMLTableSectionElementImpl.class, HTMLTableSectionElementImpl::new);
        register("TFOOT", HTMLTableSectionElementImpl.class, HTMLTableSectionElementImpl::new);
        register("TEXTAREA", HTMLTextAreaElementImpl.class, HTMLTextAreaElementImpl::new);
        register("TITLE", HTMLTitleElementImpl.class, HTMLTitleElementImpl::new);
        register("UL", HTMLUListElementImpl.class, HTMLUListElementImpl::new);
    }

    private static void register(final String upperName, final Class<? extends HTMLElementImpl> type,
            final ElementFactory factory) {
        final ElementEntry entry = new ElementEntry(type, factory);
        ELEMENT_TYPES.put(upperName, entry);
        ELEMENT_TYPES.put(upperName.toLowerCase(Locale.ENGLISH), entry);
    }

    @FunctionalInterface
    private interface ElementFactory {
        HTMLElementImpl create(HTMLDocumentImpl doc, String tagName);
    }

    private static final class ElementEntry {
        final Class<? extends HTMLElementImpl> type_;
        final ElementFactory factory_;

        ElementEntry(final Class<? extends HTMLElementImpl> type, final ElementFactory factory) {
            type_ = type;
            factory_ = factory;
        }
    }

    /**
     * Returns {@code true} if {@code s} contains any non-ASCII character or a mix
     * of ASCII uppercase and lowercase letters (meaning a single-case table lookup
     * may still match after {@code toUpperCase(Locale.ENGLISH)}).
     */
    private static boolean isMixedOrNonAscii(final String s) {
        boolean hasUpper = false;
        boolean hasLower = false;
        final int len = s.length();
        for (int i = 0; i < len; i++) {
            final char c = s.charAt(i);
            if (c >= 128) {
                return true;
            }
            if (c >= 'A' && c <= 'Z') {
                if (hasLower) {
                    return true;
                }
                hasUpper = true;
            }
            else if (c >= 'a' && c <= 'z') {
                if (hasUpper) {
                    return true;
                }
                hasLower = true;
            }
        }
        return false;
    }

    /**
     * Lowercases {@code s} using {@link Locale#ENGLISH}, returning {@code s}
     * directly without allocating when it contains only ASCII characters with no
     * uppercase letters.
     */
    static String toLowerAsciiFast(final String s) {
        final int len = s.length();
        for (int i = 0; i < len; i++) {
            final char c = s.charAt(i);
            if (c >= 128 || (c >= 'A' && c <= 'Z')) {
                return s.toLowerCase(Locale.ENGLISH);
            }
        }
        return s;
    }

    /**
     * Creates a new, empty HTML document.
     */
    public HTMLDocumentImpl() {
        super();
    }

    @Override
    public synchronized Element getDocumentElement() {
        // The document element is the top-level HTML element of the HTML
        // document. Only this element should exist at the top level.
        // If the HTML element is found, all other elements that might
        // precede it are placed inside the HTML element.
        Node html = getFirstChild();
        while (html != null) {
            if (html instanceof HTMLHtmlElement) {
                return (HTMLElement) html;
            }
            html = html.getNextSibling();
        }

        // HTML element must exist. Create a new element and dump the
        // entire contents of the document into it in the same order as
        // they appear now.
        html = new HTMLHtmlElementImpl(this, "HTML");
        Node child = getFirstChild();
        while (child != null) {
            final Node next = child.getNextSibling();
            html.appendChild(child);
            child = next;
        }
        appendChild(html);
        return (HTMLElement) html;
    }

    /**
     * Obtains the &lt;HEAD&gt; element in the document, creating one if does
     * not exist before. The &lt;HEAD&gt; element is the first element in the
     * &lt;HTML&gt; in the document. The &lt;HTML&gt; element is obtained by
     * calling {@link #getDocumentElement}. If the element does not exist, one
     * is created.
     * <p>
     * Called by {@link #getTitle}, {@link #setTitle}, {@link #getBody} and
     * {@link #setBody} to assure the document has the &lt;HEAD&gt; element
     * correctly placed.</p>
     *
     * @return The &lt;HEAD&gt; element
     */
    public synchronized HTMLElement getHead() {
        Node head;
        final Node html;
        Node child;
        Node next;

        // Call getDocumentElement() to get the HTML element that is also the
        // top-level element in the document. Get the first element in the
        // document that is called HEAD. Work with that.
        html = getDocumentElement();
        synchronized (html) {
            head = html.getFirstChild();
            while (head != null && !(head instanceof HTMLHeadElement)) {
                head = head.getNextSibling();
            }

            // HEAD exists but might not be first element in HTML: make sure
            // it is and return it.
            if (head != null) {
                synchronized (head) {
                    child = html.getFirstChild();
                    while (child != null && child != head) {
                        next = child.getNextSibling();
                        head.insertBefore(child, head.getFirstChild());
                        child = next;
                    }
                }
                return (HTMLElement) head;
            }

            // Head does not exist, create a new one, place it at the top of the
            // HTML element and return it.
            head = new HTMLHeadElementImpl(this, "HEAD");
            html.insertBefore(head, html.getFirstChild());
        }
        return (HTMLElement) head;
    }

    @Override
    public synchronized String getTitle() {
        final HTMLElement head;
        final NodeList list;
        final Node title;

        // Get the HEAD element and look for the TITLE element within.
        // When found, make sure the TITLE is a direct child of HEAD,
        // and return the title's text (the Text node contained within).
        head = getHead();
        list = head.getElementsByTagName("TITLE");
        if (list.getLength() > 0) {
            title = list.item(0);
            return ((HTMLTitleElement) title).getText();
        }
        // No TITLE found, return an empty string.
        return "";
    }

    @Override
    public synchronized void setTitle(final String newTitle) {
        final HTMLElement head;
        final NodeList list;
        final Node title;

        // Get the HEAD element and look for the TITLE element within.
        // When found, make sure the TITLE is a direct child of HEAD,
        // and set the title's text (the Text node contained within).
        head = getHead();
        list = head.getElementsByTagName("TITLE");
        if (list.getLength() > 0) {
            title = list.item(0);
            if (title.getParentNode() != head) {
                head.appendChild(title);
            }
            ((HTMLTitleElement) title).setText(newTitle);
        }
        else {
            // No TITLE found, create a new element and place it at the end
            // of the HEAD element.
            title = new HTMLTitleElementImpl(this, "TITLE");
            ((HTMLTitleElement) title).setText(newTitle);
            head.appendChild(title);
        }
    }

    @Override
    public synchronized HTMLElement getBody() {
        Node body;

        // Call getDocumentElement() to get the HTML element that is also the
        // top-level element in the document. Get the first element in the
        // document that is called BODY. Work with that.
        final Element html = getDocumentElement();
        final HTMLElement head = getHead();
        synchronized (html) {
            body = head.getNextSibling();
            while (body != null && !(body instanceof HTMLBodyElement)
                    && !(body instanceof HTMLFrameSetElement)) {
                body = body.getNextSibling();
            }

            // BODY/FRAMESET exists but might not be second element in HTML
            // (after HEAD): make sure it is and return it.
            if (body != null) {
                synchronized (body) {
                    Node child = head.getNextSibling();
                    while (child != null && child != body) {
                        final Node next = child.getNextSibling();
                        body.insertBefore(child, body.getFirstChild());
                        child = next;
                    }
                }
                return (HTMLElement) body;
            }

            // BODY does not exist, create a new one, place it in the HTML element
            // right after the HEAD and return it.
            body = new HTMLBodyElementImpl(this, "BODY");
            html.appendChild(body);
        }
        return (HTMLElement) body;
    }

    @Override
    public synchronized void setBody(final HTMLElement newBody) {
        synchronized (newBody) {
            // Call getDocumentElement() to get the HTML element that is also the
            // top-level element in the document. Get the first element in the
            // document that is called BODY. Work with that.
            final Element html = getDocumentElement();
            // creates a missing HEAD, so that a new BODY is placed after it
            getHead();
            synchronized (html) {
                final NodeList list = this.getElementsByTagName("BODY");
                if (list.getLength() > 0) {
                    // BODY exists: replace it with the new one
                    final Node body = list.item(0);
                    if (body != newBody) {
                        synchronized (body) {
                            body.getParentNode().replaceChild(newBody, body);
                        }
                    }
                    return;
                }
                // BODY does not exist, place it in the HTML element
                // right after the HEAD.
                html.appendChild(newBody);
            }
        }
    }

    @Override
    public synchronized Element getElementById(final String elementId) {
        final Element idElement = super.getElementById(elementId);
        if (idElement != null) {
            return idElement;
        }
        return getElementById(elementId, this);
    }

    @Override
    public NodeList getElementsByName(final String elementname) {
        return new NameNodeListImpl(this, elementname);
    }

    @Override
    public final NodeList getElementsByTagName(final String tagName) {
        return super.getElementsByTagName(tagName.toUpperCase(Locale.ENGLISH));
    }

    @Override
    public final NodeList getElementsByTagNameNS(final String namespaceURI, final String localName) {
        if (namespaceURI != null && !namespaceURI.isEmpty()) {
            return super.getElementsByTagNameNS(namespaceURI, localName.toUpperCase(Locale.ENGLISH));
        }
        return super.getElementsByTagName(localName.toUpperCase(Locale.ENGLISH));
    }

    /**
     * Xerces-specific constructor. "localName" is passed in, so we don't need
     * to create a new String for it.
     *
     * @param namespaceURI The namespace URI of the element to
     *                     create.
     * @param qualifiedName The qualified name of the element type to
     *                      instantiate.
     * @param localpart     The local name of the element to instantiate.
     * @return Element A new Element object with the following attributes:
     * @throws DOMException INVALID_CHARACTER_ERR: Raised if the specified
     *                      name contains an invalid character.
     */
    @Override
    public Element createElementNS(final String namespaceURI, final String qualifiedName,
                                    final String localpart) throws DOMException {
        if (namespaceURI == null || namespaceURI.isEmpty()) {
            return createElement(qualifiedName);
        }

        if (NamespaceBinder.XHTML_1_0_URI.equals(namespaceURI)) {
            if (localpart != null && !localpart.isEmpty()) {
                return createElement(localpart);
            }
            final int index = qualifiedName.indexOf(':');
            return createElement(index != -1 ? qualifiedName.substring(index + 1) : qualifiedName);
        }

        return super.createElementNS(namespaceURI, qualifiedName, localpart);
    }

    @Override
    public Element createElementNS(final String namespaceURI, final String qualifiedname) {
        if (namespaceURI == null
                || namespaceURI.isEmpty()) {
            return createElement(qualifiedname);
        }

        if (NamespaceBinder.XHTML_1_0_URI.equals(namespaceURI)) {
            final int index = qualifiedname.indexOf(':');
            if (index != -1) {
                return createElement(qualifiedname.substring(index + 1));
            }
            return createElement(qualifiedname);
        }

        return super.createElementNS(namespaceURI, qualifiedname);
    }

    @Override
    public Element createElement(final String tagName) throws DOMException {
        ElementEntry entry = ELEMENT_TYPES.get(tagName);
        if (entry == null && isMixedOrNonAscii(tagName)) {
            entry = ELEMENT_TYPES.get(tagName.toUpperCase(Locale.ENGLISH));
        }

        if (entry != null) {
            return entry.factory_.create(this, tagName);
        }
        return new HTMLElementImpl(this, tagName);
    }

    /**
     * Creates an Attribute having this Document as its OwnerDoc.
     * Overrides {@link DocumentImpl#createAttribute} and returns
     * and attribute whose name is lower case.
     *
     * @param name The name of the attribute
     * @return An attribute whose name is all lower case
     * @throws DOMException INVALID_NAME_ERR if the attribute name
     *       is not acceptable
     */
    @Override
    public Attr createAttribute(final String name) throws DOMException {
        return super.createAttribute(toLowerAsciiFast(name));
    }

    @Override
    public String getReferrer() {
        // Information not available on server side.
        return null;
    }

    @Override
    public String getDomain() {
        // Information not available on server side.
        return null;
    }

    @Override
    public String getURL() {
        // Information not available on server side.
        return null;
    }

    @Override
    public String getCookie() {
        // Information not available on server side.
        return null;
    }

    @Override
    public void setCookie(final String cookie) {
        // Information not available on server side.
    }

    @Override
    public HTMLCollection getImages() {
        // For more information see HTMLCollection#collectionMatch
        if (images_ == null) {
            images_ = new HTMLCollectionImpl(getBody(), HTMLCollectionImpl.IMAGE);
        }
        return images_;
    }

    @Override
    public HTMLCollection getApplets() {
        // For more information see HTMLCollection#collectionMatch
        if (applets_ == null) {
            applets_ = new HTMLCollectionImpl(getBody(), HTMLCollectionImpl.APPLET);
        }
        return applets_;
    }

    @Override
    public HTMLCollection getLinks() {
        // For more information see HTMLCollection#collectionMatch
        if (links_ == null) {
            links_ = new HTMLCollectionImpl(getBody(), HTMLCollectionImpl.LINK);
        }
        return links_;
    }

    @Override
    public HTMLCollection getForms() {
        // For more information see HTMLCollection#collectionMatch
        if (forms_ == null) {
            forms_ = new HTMLCollectionImpl(getBody(), HTMLCollectionImpl.FORM);
        }
        return forms_;
    }

    @Override
    public HTMLCollection getAnchors() {
        // For more information see HTMLCollection#collectionMatch
        if (anchors_ == null) {
            anchors_ = new HTMLCollectionImpl(getBody(), HTMLCollectionImpl.ANCHOR);
        }
        return anchors_;
    }

    @Override
    public void open() {
        // When called an in-memory is prepared. The document tree is still
        // accessible the old way, until this writer is closed.
        if (writer_ == null) {
            writer_ = new StringWriter();
        }
    }

    @Override
    public void close() {
        // ! NOT IMPLEMENTED, REQUIRES PARSER !
        if (writer_ != null) {
            writer_ = null;
        }
    }

    @Override
    public void write(final String text) {
        // Write a string into the in-memory writer.
        if (writer_ != null) {
            writer_.write(text);
        }
    }

    @Override
    public void writeln(final String text) {
        // Write a line into the in-memory writer.
        if (writer_ != null) {
            writer_.write(text + "\n");
        }
    }

    @Override
    public Node cloneNode(final boolean deep) {
        final HTMLDocumentImpl newdoc = new HTMLDocumentImpl();
        cloneNode(newdoc, deep);
        return newdoc;
    }

    /* (non-Javadoc)
     * @see CoreDocumentImpl#canRenameElements()
     */
    @Override
    protected boolean canRenameElements(final String newNamespaceURI, final String newNodeName, final ElementImpl el) {
        if (el.getNamespaceURI() != null) {
            // element is not HTML:
            // can be renamed if not changed to HTML
            return newNamespaceURI != null;
        }

        // an HTML element can only be renamed in place if the name keeps its class
        return newNamespaceURI == null && elementClass(newNodeName) == elementClass(el.getTagName());
    }

    /**
     * Returns the class {@link #createElement(String)} uses for the given tag name.
     *
     * @param tagName the tag name
     * @return the element class; {@link HTMLElementImpl} for names without a class of their own
     */
    private static Class<?> elementClass(final String tagName) {
        ElementEntry entry = ELEMENT_TYPES.get(tagName);
        if (entry == null && isMixedOrNonAscii(tagName)) {
            entry = ELEMENT_TYPES.get(tagName.toUpperCase(Locale.ENGLISH));
        }
        return entry == null ? HTMLElementImpl.class : entry.type_;
    }

    /**
     * Recursive method retreives an element by its <code>id</code> attribute.
     * Called by {@link #getElementById(String)}.
     *
     * @param elementId The <code>id</code> value to look for
     * @return The node in which to look for
     */
    private Element getElementById(final String elementId, final Node node) {
        Node    child;
        Element    result;

        child = node.getFirstChild();
        while (child != null) {
            if (child instanceof Element element) {
                if (elementId.equals(element.getAttribute("id"))) {
                    return element;
                }
                result = getElementById(elementId, child);
                if (result != null) {
                    return result;
                }
            }
            child = child.getNextSibling();
        }
        return null;
    }
}

