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
package org.htmlunit.cyberneko.xerces.parsers;

import java.io.CharConversionException;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.Stack;

import org.htmlunit.cyberneko.xerces.dom.AttrImpl;
import org.htmlunit.cyberneko.xerces.dom.CoreDocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.DocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.ElementImpl;
import org.htmlunit.cyberneko.xerces.dom.TextImpl;
import org.htmlunit.cyberneko.xerces.util.DOMMessageFormatter;
import org.htmlunit.cyberneko.xerces.util.ErrorHandlerWrapper;
import org.htmlunit.cyberneko.xerces.util.SAXMessageFormatter;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.NamespaceContext;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLLocator;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLConfigurationException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLErrorHandler;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLParseException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLParserConfiguration;
import org.w3c.dom.Attr;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Comment;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentType;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.ProcessingInstruction;
import org.w3c.dom.Text;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXNotRecognizedException;
import org.xml.sax.SAXNotSupportedException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.LocatorImpl;

/**
 * Base class of all DOM parsers. It implements the XNI callback
 * methods to create the DOM tree. After a successful parse of an XML document,
 * the DOM Document object can be queried using the {@link #getDocument()}
 * method. The actual pipeline is defined in parser configuration.
 *
 * @author Arnaud Le Hors, IBM
 * @author Andy Clark, IBM
 * @author Elena Litani, IBM
 * @author Ronald Brill
 */
public class AbstractDOMParser extends AbstractXMLDocumentParser {

    /** Feature id: namespace. */
    protected static final String NAMESPACES = Constants.SAX_FEATURE_PREFIX + Constants.NAMESPACES_FEATURE;

    /** Feature id: include comments. */
    protected static final String INCLUDE_COMMENTS_FEATURE = Constants.XERCES_FEATURE_PREFIX
            + Constants.INCLUDE_COMMENTS_FEATURE;

    /** Feature id: create cdata nodes. */
    protected static final String CREATE_CDATA_NODES_FEATURE = Constants.XERCES_FEATURE_PREFIX
            + Constants.CREATE_CDATA_NODES_FEATURE;

    /** Recognized features. */
    private static final String[] RECOGNIZED_FEATURES = {
        NAMESPACES,
        INCLUDE_COMMENTS_FEATURE,
        CREATE_CDATA_NODES_FEATURE};

    /** Recognized properties. */
    private static final String[] RECOGNIZED_PROPERTIES = {};

    private static final boolean DEBUG_EVENTS = false;

    /** Include Comments. */
    protected boolean fIncludeComments;

    /** Create cdata nodes. */
    protected boolean fCreateCDATANodes;

    /** The document. */
    protected Document fDocument;

    /** The default Xerces document implementation, if used. */
    protected CoreDocumentImpl fDocumentImpl;

    /** The document class to use. */
    protected Class<? extends DocumentImpl> fDocumentClass;

    /** The document type node. */
    protected DocumentType fDocumentType;

    /** Current node. */
    protected Node fCurrentNode;

    /** The CDATA section being built, null outside of a CDATA section. */
    protected CDATASection fCurrentCDATASection;

    /** Character buffer. */
    protected final XMLString fStringBuffer = new XMLString();

    /** Whether the document is built with namespaces. */
    protected boolean fNamespaceAware;

    /** True if inside CDATA section. */
    protected boolean fInCDATASection;

    /** True if saw the first chunk of characters. */
    protected boolean fFirstChunk = false;

    // data

    /** Base uri stack. */
    protected final Stack<String> fBaseURIStack = new Stack<>();

    /** Lazily resolved no-arg constructor for {@link #fDocumentClass}. */
    private Constructor<? extends DocumentImpl> fDocumentCtor_;

    /** Attribute QName. */
    private final QName fAttrQName = new QName();

    /** Document locator. */
    private XMLLocator fLocator;

    /**
     * Constructs an abstract DOM parser with the specified configuration and document class.
     *
     * @param config        the parser configuration
     * @param documentClass the document class to use
     */
    protected AbstractDOMParser(final XMLParserConfiguration config, final Class<?
                extends DocumentImpl> documentClass) {
        super(config);

        // add recognized features
        parserConfiguration_.addRecognizedFeatures(RECOGNIZED_FEATURES);

        // set default values
        parserConfiguration_.setFeature(INCLUDE_COMMENTS_FEATURE, true);
        parserConfiguration_.setFeature(CREATE_CDATA_NODES_FEATURE, true);

        // add recognized properties
        parserConfiguration_.addRecognizedProperties(RECOGNIZED_PROPERTIES);

        setDocumentClass(documentClass);
    }

    /**
     * Allows the programmer to decide which document factory to use
     * when constructing the DOM tree. However, doing so will lose the functionality
     * of the default factory. Also, a document class other than the default will
     * lose the ability to defer node expansion on the DOM tree produced.
     *
     * @param documentClass the document factory to use when constructing the DOM tree
     */
    protected void setDocumentClass(final Class<? extends DocumentImpl> documentClass) {
        fDocumentClass = documentClass;
        fDocumentCtor_ = null;
    }

    /**
     * Instantiates the configured {@link #fDocumentClass} using a lazily cached
     * no-arg constructor. Subclasses may override this to bypass reflection for
     * known document classes.
     *
     * @return a new document instance
     * @throws ReflectiveOperationException if instantiation fails
     */
    protected DocumentImpl createDocumentInstance() throws ReflectiveOperationException {
        Constructor<? extends DocumentImpl> ctor = fDocumentCtor_;
        if (ctor == null || ctor.getDeclaringClass() != fDocumentClass) {
            ctor = fDocumentClass.getDeclaredConstructor();
            fDocumentCtor_ = ctor;
        }
        return ctor.newInstance();
    }

    /**
     * Returns the DOM document object.
     *
     * @return the DOM document object
     */
    public Document getDocument() {
        return fDocument;
    }

    /**
     * Resets the parser state.
     *
     * @throws XNIException thrown on initialization error
     */
    @Override
    public void reset() throws XNIException {
        super.reset();

        // get feature state
        fNamespaceAware = parserConfiguration_.getFeature(NAMESPACES);

        fIncludeComments = parserConfiguration_.getFeature(INCLUDE_COMMENTS_FEATURE);

        fCreateCDATANodes = parserConfiguration_.getFeature(CREATE_CDATA_NODES_FEATURE);

        // reset dom information
        fDocument = null;
        fDocumentImpl = null;
        fDocumentType = null;
        fCurrentNode = null;

        // reset string buffer
        fStringBuffer.clear();
        fStringBuffer.shrinkIfOversized(8192);

        // reset state information
        fInCDATASection = false;
        fFirstChunk = false;
        fCurrentCDATASection = null;

        if (!fBaseURIStack.isEmpty()) {
            fBaseURIStack.removeAllElements();
        }
    }

    /**
     * A comment.
     *
     * @param text the text in the comment
     * @param augs additional information that may include infoset augmentations
     * @throws XNIException thrown by application to signal an error
     */
    @Override
    public void comment(final XMLString text, final Augmentations augs) throws XNIException {
        if (!fIncludeComments) {
            return;
        }

        if (fInCDATASection || fCurrentCDATASection != null) {
            endCDATA(null);
        }
        final Comment comment = fDocument.createComment(text.toString());
        setCharacterData(false);
        fCurrentNode.appendChild(comment);
    }

    /**
     * A processing instruction. Processing instructions consist of a target name
     * and, optionally, text data. The data is only meaningful to the application.
     * <p>
     * Typically, a processing instruction's data will contain a series of
     * pseudo-attributes. These pseudo-attributes follow the form of element
     * attributes but are <strong>not</strong> parsed or presented to the
     * application as anything other than text. The application is responsible for
     * parsing the data.</p>
     *
     * @param target the target
     * @param data   the data, or {@code null} if none specified
     * @param augs   additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void processingInstruction(final String target, final XMLString data,
                    final Augmentations augs) throws XNIException {
        if (DEBUG_EVENTS) {
            System.out.println("==>processingInstruction (" + target + ")");
        }

        if (fInCDATASection || fCurrentCDATASection != null) {
            endCDATA(null);
        }
        final ProcessingInstruction pi = fDocument.createProcessingInstruction(target, data.toString());
        setCharacterData(false);
        fCurrentNode.appendChild(pi);
    }

    /**
     * The start of the document.
     *
     * @param locator          the system identifier of the entity if external, {@code null} otherwise
     * @param encoding         the auto-detected IANA encoding name of the entity stream, or {@code null} if not auto-detected
     * @param namespaceContext the namespace context in effect at the start of this document
     * @param augs             additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void startDocument(final XMLLocator locator, final String encoding,
                    final NamespaceContext namespaceContext, final Augmentations augs) throws XNIException {

        fLocator = locator;
        if (fDocumentClass == null) {
            fDocument = new DocumentImpl();
            fDocumentImpl = (CoreDocumentImpl) fDocument;
            // REVISIT: when DOM Level 3 is REC rely on Document.support
            // instead of specific class
            // set DOM error checking off
            fDocumentImpl.setStrictErrorChecking(false);
            // set actual encoding
            fDocumentImpl.setInputEncoding(encoding);
            // set documentURI
            fDocumentImpl.setDocumentURI(locator.getSystemId());
        }
        else {
            // use specified document class
            try {
                fDocument = createDocumentInstance();
                fDocumentImpl = (CoreDocumentImpl) fDocument;

                // REVISIT: when DOM Level 3 is REC rely on
                // Document.support instead of specific class
                // set DOM error checking off
                fDocumentImpl.setStrictErrorChecking(false);
                // set actual encoding
                fDocumentImpl.setInputEncoding(encoding);
                // set documentURI
                if (locator != null) {
                    fDocumentImpl.setDocumentURI(locator.getSystemId());
                }
            }
            catch (final ReflectiveOperationException | ClassCastException e) {
                throw new IllegalStateException(
                        DOMMessageFormatter.formatMessage("CannotCreateDocumentClass",
                                                new Object[] {fDocumentClass.getSimpleName()}), e);
            }
        }
        fCurrentNode = fDocument;
    }

    /**
     * Notifies of the presence of an XMLDecl line in the document. If present, this
     * method will be called immediately following the startDocument call.
     *
     * @param version    the XML version
     * @param encoding   the IANA encoding name of the document, or {@code null} if not specified
     * @param standalone the standalone value, or {@code null} if not specified
     * @param augs       additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void xmlDecl(final String version, final String encoding, final String standalone,
                    final Augmentations augs) throws XNIException {
        // REVISIT: when DOM Level 3 is REC rely on Document.support
        // instead of specific class
        if (fDocumentImpl != null) {
            if (version != null) {
                fDocumentImpl.setXmlVersion(version);
            }
            fDocumentImpl.setXmlEncoding(encoding);
            fDocumentImpl.setXmlStandalone("yes".equals(standalone));
        }
    }

    /**
     * Notifies of the presence of the DOCTYPE line in the document.
     *
     * @param rootElement the name of the root element
     * @param publicId    the public identifier if an external DTD, or {@code null} if specified using SYSTEM
     * @param systemId    the system identifier if an external DTD, or {@code null} otherwise
     * @param augs        additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void doctypeDecl(final String rootElement, final String publicId, final String systemId,
            final Augmentations augs) throws XNIException {
        if (fDocumentImpl != null) {
            fDocumentType = fDocumentImpl.createDocumentType(rootElement, publicId, systemId);
            fCurrentNode.appendChild(fDocumentType);
        }
    }

    /**
     * The start of an element. If the document specifies the start element by using
     * an empty tag, the startElement method is immediately followed by
     * the endElement method, with no intervening methods.
     *
     * @param element    the name of the element
     * @param attributes the element attributes
     * @param augs       additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void startElement(final QName element, final XMLAttributes attributes,
                    final Augmentations augs) throws XNIException {
        if (DEBUG_EVENTS) {
            System.out.println("==>startElement (" + element.getRawname() + ")");
        }

        if (fInCDATASection || fCurrentCDATASection != null) {
            endCDATA(null);
        }
        final Element el = createElementNode(element);
        final int attrCount = attributes.getLength();
        final ElementImpl elemImpl = (attrCount > 0 && el instanceof ElementImpl e) ? e : null;
        if (elemImpl != null) {
            elemImpl.ensureAttributeCapacity(attrCount);
        }
        boolean seenSchemaDefault = false;
        for (int i = 0; i < attrCount; i++) {
            final QName attrQName = attributes.getName(i);
            final Attr attr = createAttrNode(attrQName);

            final String attrValue = attributes.getValue(i);
            final boolean specified = attributes.isSpecified(i);

            if (fDocumentImpl != null) {
                final AttrImpl attrImpl = (AttrImpl) attr;
                attrImpl.initValueAndSpecified(attrValue, specified);
                // Take special care of schema defaulted attributes. Calling the
                // non-namespace aware setAttributeNode() method could overwrite
                // another attribute with the same local name.
                if (!specified && (seenSchemaDefault || (attrQName.getUri() != null
                        && !NamespaceContext.XMLNS_URI.equals(attrQName.getUri()) && attrQName.getPrefix() == null))) {
                    el.setAttributeNodeNS(attrImpl);
                    seenSchemaDefault = true;
                }
                else if (elemImpl != null) {
                    elemImpl.addParsedAttribute(attrImpl);
                }
                else {
                    el.setAttributeNode(attrImpl);
                }
            }
            else {
                attr.setValue(attrValue);
                if (!specified && (seenSchemaDefault || (attrQName.getUri() != null
                        && !NamespaceContext.XMLNS_URI.equals(attrQName.getUri()) && attrQName.getPrefix() == null))) {
                    el.setAttributeNodeNS(attr);
                    seenSchemaDefault = true;
                }
                else {
                    el.setAttributeNode(attr);
                }
            }
            // REVISIT: Handle entities in attribute value.
        }
        setCharacterData(false);

        fCurrentNode.appendChild(el);
        fCurrentNode = el;
    }

    /**
     * An empty element.
     *
     * @param element    the name of the element
     * @param attributes the element attributes
     * @param augs       additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void emptyElement(final QName element, final XMLAttributes attributes,
                    final Augmentations augs) throws XNIException {
        startElement(element, attributes, augs);
        endElement(element, augs);
    }

    /**
     * Character content.
     *
     * @param text the content
     * @param augs additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void characters(final XMLString text, final Augmentations augs) throws XNIException {
        if (DEBUG_EVENTS) {
            System.out.println("==>characters(): " + text.toString());
        }

        if (fInCDATASection && fCreateCDATANodes) {
            if (fCurrentCDATASection == null) {
                fCurrentCDATASection = fDocument.createCDATASection(text.toString());
                fCurrentNode.appendChild(fCurrentCDATASection);
                fCurrentNode = fCurrentCDATASection;
                fFirstChunk = true;
            }
            else if (text.length() > 0) {
                if (fFirstChunk) {
                    if (fDocumentImpl != null) {
                        fStringBuffer.append(((TextImpl) fCurrentCDATASection).removeData());
                    }
                    else {
                        fStringBuffer.append(fCurrentCDATASection.getData());
                    }
                    fFirstChunk = false;
                }
                fStringBuffer.append(text);
            }
        }
        else {
            // if type is union (XML Schema) it is possible that we receive
            // character call with empty data
            if (text.length() == 0) {
                return;
            }

            final Node child = fCurrentNode.getLastChild();
            if (child != null && child.getNodeType() == Node.TEXT_NODE) {
                // collect all the data into the string buffer.
                if (fFirstChunk) {
                    if (fDocumentImpl != null) {
                        fStringBuffer.append(((TextImpl) child).removeData());
                    }
                    else {
                        fStringBuffer.append(((Text) child).getData());
                        child.setNodeValue(null);
                    }
                    fFirstChunk = false;
                }
                if (text.length() > 0) {
                    fStringBuffer.append(text);
                }
            }
            else {
                fFirstChunk = true;
                final Text textNode = fDocument.createTextNode(text.toString());
                fCurrentNode.appendChild(textNode);
            }

        }
    }

    /**
     * The end of an element.
     *
     * @param element the name of the element
     * @param augs    additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void endElement(final QName element, final Augmentations augs) throws XNIException {
        if (DEBUG_EVENTS) {
            System.out.println("==>endElement (" + element.getRawname() + ")");
        }
        if (fInCDATASection || fCurrentCDATASection != null) {
            endCDATA(null);
        }
        setCharacterData(false);
        fCurrentNode = fCurrentNode.getParentNode();
    }

    /**
     * The start of a CDATA section.
     *
     * @param augs additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void startCDATA(final Augmentations augs) throws XNIException {
        if (fInCDATASection || fCurrentCDATASection != null) {
            endCDATA(null);
        }
        fInCDATASection = true;
        if (fCreateCDATANodes) {
            setCharacterData(false);
        }
    }

    /**
     * The end of a CDATA section.
     *
     * @param augs additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void endCDATA(final Augmentations augs) throws XNIException {

        fInCDATASection = false;

        if (fCurrentCDATASection != null) {
            if (fStringBuffer.length() > 0) {
                if (fDocumentImpl != null) {
                    ((TextImpl) fCurrentCDATASection).replaceData(fStringBuffer.toString());
                }
                else {
                    fCurrentCDATASection.setData(fStringBuffer.toString());
                }
                fStringBuffer.clear();
            }
            fFirstChunk = false;
            fCurrentNode = fCurrentNode.getParentNode();
            fCurrentCDATASection = null;
        }
    }

    /**
     * The end of the document.
     *
     * @param augs additional information that may include infoset augmentations
     * @throws XNIException thrown by handler to signal an error
     */
    @Override
    public void endDocument(final Augmentations augs) throws XNIException {
        if (fInCDATASection || fCurrentCDATASection != null) {
            endCDATA(null);
        }
        // REVISIT: when DOM Level 3 is REC rely on Document.support
        // instead of specific class
        // set the actual encoding and set DOM error checking back on
        if (fDocumentImpl != null) {
            if (fLocator != null) {
                fDocumentImpl.setInputEncoding(fLocator.getEncoding());
            }
            fDocumentImpl.setStrictErrorChecking(true);
        }
        fDocumentType = null;
        fLocator = null;
        fCurrentNode = null;
    }

    /**
     * Records baseURI information for the Element (by adding xml:base attribute) or
     * for the ProcessingInstruction (by setting a baseURI field) Non deferred DOM.
     *
     * @param node the node
     */
    protected final void handleBaseURI(final Node node) {
        if (fDocumentImpl != null) {
            // REVISIT: remove dependency on our implementation when
            // DOM L3 becomes REC

            final String baseURI;
            final short nodeType = node.getNodeType();

            if (nodeType == Node.ELEMENT_NODE) {
                // if an element already has xml:base attribute
                // do nothing
                if (fNamespaceAware) {
                    if (((Element) node).getAttributeNodeNS("http://www.w3.org/XML/1998/namespace", "base") != null) {
                        return;
                    }
                }
                else if (((Element) node).getAttributeNode("xml:base") != null) {
                    return;
                }
                // retrive the baseURI from the entity reference
                baseURI = fCurrentNode.getBaseURI();
                if (baseURI != null && !baseURI.equals(fDocumentImpl.getDocumentURI())) {
                    if (fNamespaceAware) {
                        ((Element) node).setAttributeNS("http://www.w3.org/XML/1998/namespace", "xml:base", baseURI);
                    }
                    else {
                        ((Element) node).setAttribute("xml:base", baseURI);
                    }
                }
            }
        }
    }

    /**
     * Creates an element node. Subclasses can override this method to create element nodes in other ways.
     *
     * @param element the qualified name of the element
     * @return the created element node
     */
    protected Element createElementNode(final QName element) {
        final Element el;

        if (fNamespaceAware) {
            // if we are using xerces DOM implementation, call our
            // own constructor to reuse the strings we have here.
            if (fDocumentImpl != null) {
                el = fDocumentImpl.createElementNS(element.getUri(), element.getRawname(), element.getLocalpart());
            }
            else {
                el = fDocument.createElementNS(element.getUri(), element.getRawname());
            }
        }
        else {
            el = fDocument.createElement(element.getRawname());
        }

        return el;
    }

    /**
     * Creates an attribute node. Subclasses can override this method to create attribute nodes in other ways.
     *
     * @param attrQName the qualified name of the attribute
     * @return the created attribute node
     */
    protected Attr createAttrNode(final QName attrQName) {
        final Attr attr;

        if (fNamespaceAware) {
            if (fDocumentImpl != null) {
                // if we are using xerces DOM implementation, call our
                // own constructor to reuse the strings we have here.
                attr = fDocumentImpl.createAttributeNS(attrQName.getUri(),
                                        attrQName.getRawname(), attrQName.getLocalpart());
            }
            else {
                attr = fDocument.createAttributeNS(attrQName.getUri(), attrQName.getRawname());
            }
        }
        else {
            attr = fDocument.createAttribute(attrQName.getRawname());
        }

        return attr;
    }

    /**
     * Appends character data from the string buffer to the current node.
     *
     * @param sawChars {@code true} if characters were seen
     */
    protected void setCharacterData(final boolean sawChars) {

        // handle character data
        fFirstChunk = sawChars;

        // if we have data in the buffer we must have created
        // a text node already.

        if (fStringBuffer.length() > 0) {
            final Node child = fCurrentNode.getLastChild();
            if (child != null) {
                // REVISIT: should this check be performed?
                if (child.getNodeType() == Node.TEXT_NODE) {
                    if (fDocumentImpl != null) {
                        ((TextImpl) child).replaceData(fStringBuffer.toString());
                    }
                    else {
                        ((Text) child).setData(fStringBuffer.toString());
                    }
                }
                // reset string buffer
                fStringBuffer.clear();
            }
        }
    }

    /**
     * Parses the input source specified by the given system identifier.
     * <p>
     * This method is equivalent to the following:</p>
     * <pre>
     * parse(new InputSource(systemId));
     * </pre>
     *
     * @param systemId the system identifier (URI)
     * @throws SAXException thrown on SAX error
     * @throws IOException  thrown on I/O error
     */
    public void parse(final String systemId) throws SAXException, IOException {

        // parse document
        final XMLInputSource source = new XMLInputSource(null, systemId, null);
        try {
            parse(source);
        }

        // wrap XNI exceptions as SAX exceptions
        catch (final XMLParseException e) {
            final Exception ex = e.getException();
            if (ex == null || ex instanceof CharConversionException) {
                // must be a parser exception; mine it for locator info and throw
                // a SAXParseException
                final LocatorImpl locatorImpl = new LocatorImpl();
                locatorImpl.setPublicId(e.getPublicId());
                locatorImpl.setSystemId(e.getSystemId());
                locatorImpl.setLineNumber(e.getLineNumber());
                locatorImpl.setColumnNumber(e.getColumnNumber());
                throw (ex == null) ? new SAXParseException(e.getMessage(), locatorImpl)
                        : new SAXParseException(e.getMessage(), locatorImpl, ex);
            }
            if (ex instanceof SAXException exception) {
                // why did we create an XMLParseException?
                throw exception;
            }
            if (ex instanceof IOException exception) {
                throw exception;
            }
            throw new SAXException(ex);
        }
        catch (final XNIException e) {
            e.printStackTrace();
            final Exception ex = e.getException();
            if (ex == null) {
                throw new SAXException(e.getMessage());
            }
            if (ex instanceof SAXException exception) {
                throw exception;
            }
            if (ex instanceof IOException exception) {
                throw exception;
            }
            throw new SAXException(ex);
        }

    }

    /**
     * Parses the document using the specified SAX {@link InputSource}.
     *
     * @param inputSource the input source
     * @throws SAXException thrown on SAX error
     * @throws IOException  thrown on I/O error
     */
    public void parse(final InputSource inputSource) throws SAXException, IOException {

        // parse document
        try {
            final XMLInputSource xmlInputSource = new XMLInputSource(inputSource.getPublicId(),
                                                                        inputSource.getSystemId(), null);
            xmlInputSource.setByteStream(inputSource.getByteStream());
            xmlInputSource.setCharacterStream(inputSource.getCharacterStream());
            xmlInputSource.setEncoding(inputSource.getEncoding());
            parse(xmlInputSource);
        }

        // wrap XNI exceptions as SAX exceptions
        catch (final XMLParseException e) {
            final Exception ex = e.getException();
            if (ex == null || ex instanceof CharConversionException) {
                // must be a parser exception; mine it for locator info and throw
                // a SAXParseException
                final LocatorImpl locatorImpl = new LocatorImpl();
                locatorImpl.setPublicId(e.getPublicId());
                locatorImpl.setSystemId(e.getSystemId());
                locatorImpl.setLineNumber(e.getLineNumber());
                locatorImpl.setColumnNumber(e.getColumnNumber());
                throw (ex == null) ? new SAXParseException(e.getMessage(), locatorImpl)
                        : new SAXParseException(e.getMessage(), locatorImpl, ex);
            }
            if (ex instanceof SAXException exception) {
                // why did we create an XMLParseException?
                throw exception;
            }
            if (ex instanceof IOException exception) {
                throw exception;
            }
            throw new SAXException(ex);
        }
        catch (final XNIException e) {
            final Exception ex = e.getException();
            if (ex == null) {
                throw new SAXException(e.getMessage());
            }
            if (ex instanceof SAXException exception) {
                throw exception;
            }
            if (ex instanceof IOException exception) {
                throw exception;
            }
            throw new SAXException(ex);
        }

    }

    /**
     * Allows an application to register an error event handler.
     * <p>
     * If the application does not register an error handler, all error events
     * reported by the SAX parser will be silently ignored; however, normal
     * processing may not continue. It is highly recommended that all SAX
     * applications implement an error handler to avoid unexpected bugs.</p>
     * <p>
     * Applications may register a new or different handler in the middle of a
     * parse, and the SAX parser must begin using the new handler immediately.</p>
     *
     * @param errorHandler the error handler
     * @see #getErrorHandler()
     */
    public void setErrorHandler(final ErrorHandler errorHandler) {
        try {
            final XMLErrorHandler xeh = (XMLErrorHandler) parserConfiguration_.getProperty(ERROR_HANDLER);
            if (xeh instanceof ErrorHandlerWrapper ehw) {
                ehw.setErrorHandler(errorHandler);
            }
            else {
                parserConfiguration_.setProperty(ERROR_HANDLER, new ErrorHandlerWrapper(errorHandler));
            }
        }
        catch (final XMLConfigurationException e) {
            // do nothing
        }

    }

    /**
     * Returns the current error handler.
     *
     * @return the current error handler, or {@code null} if none has been registered
     * @see #setErrorHandler(ErrorHandler)
     */
    public ErrorHandler getErrorHandler() {
        ErrorHandler errorHandler = null;
        try {
            final XMLErrorHandler xmlErrorHandler = (XMLErrorHandler) parserConfiguration_.getProperty(ERROR_HANDLER);
            if (xmlErrorHandler != null && xmlErrorHandler instanceof ErrorHandlerWrapper wrapper) {
                errorHandler = wrapper.getErrorHandler();
            }
        }
        catch (final XMLConfigurationException e) {
            // do nothing
        }
        return errorHandler;
    }

    /**
     * Sets the state of any feature in a SAX2 parser. The parser might not recognize
     * the feature, and if recognized, might not be able to fulfill the request.
     *
     * @param featureId the unique identifier (URI) of the feature
     * @param state     the requested state of the feature ({@code true} or {@code false})
     * @throws SAXNotRecognizedException if the requested feature is not known
     * @throws SAXNotSupportedException  if the requested feature is known, but the requested state is not supported
     */
    public void setFeature(final String featureId, final boolean state)
                    throws SAXNotRecognizedException, SAXNotSupportedException {
        try {
            parserConfiguration_.setFeature(featureId, state);
        }
        catch (final XMLConfigurationException e) {
            final String identifier = e.getIdentifier();
            if (e.getType() == XMLConfigurationException.NOT_RECOGNIZED) {
                throw new SAXNotRecognizedException(
                        SAXMessageFormatter.formatMessage("feature-not-recognized", new Object[] {identifier}));
            }

            throw new SAXNotSupportedException(
                    SAXMessageFormatter.formatMessage("feature-not-supported", new Object[] {identifier}));
        }
    }

    /**
     * Queries the state of a feature.
     * <p>
     * Queries the current state of any feature in a SAX2 parser. The parser might not
     * recognize the feature.</p>
     *
     * @param featureId the unique identifier (URI) of the feature being queried
     * @return the current state of the feature
     * @throws SAXNotRecognizedException if the requested feature is not known
     * @throws SAXNotSupportedException  if the requested feature is known but not supported
     */
    public boolean getFeature(final String featureId) throws SAXNotRecognizedException, SAXNotSupportedException {

        try {
            return parserConfiguration_.getFeature(featureId);
        }
        catch (final XMLConfigurationException e) {
            final String identifier = e.getIdentifier();
            if (e.getType() == XMLConfigurationException.NOT_RECOGNIZED) {
                throw new SAXNotRecognizedException(
                        SAXMessageFormatter.formatMessage("feature-not-recognized", new Object[] {identifier}));
            }

            throw new SAXNotSupportedException(
                    SAXMessageFormatter.formatMessage("feature-not-supported", new Object[] {identifier}));
        }

    }

    /**
     * Sets the value of any property in a SAX2 parser. The parser might not
     * recognize the property, and if recognized, might not support the requested value.
     *
     * @param propertyId the unique identifier (URI) of the property being set
     * @param value      the value to which the property is being set
     * @throws SAXNotRecognizedException if the requested property is not known
     * @throws SAXNotSupportedException  if the requested property is known, but the requested value is not supported
     */
    public void setProperty(final String propertyId, final Object value)
            throws SAXNotRecognizedException, SAXNotSupportedException {

        try {
            parserConfiguration_.setProperty(propertyId, value);
        }
        catch (final XMLConfigurationException e) {
            final String identifier = e.getIdentifier();
            if (e.getType() == XMLConfigurationException.NOT_RECOGNIZED) {
                throw new SAXNotRecognizedException(
                        SAXMessageFormatter.formatMessage("property-not-recognized", new Object[] {identifier}));
            }

            throw new SAXNotSupportedException(
                    SAXMessageFormatter.formatMessage("property-not-supported", new Object[] {identifier}));
        }

    }

    /**
     * Returns this parser's {@link XMLParserConfiguration}.
     *
     * @return the parser's configuration
     */
    public XMLParserConfiguration getXMLParserConfiguration() {
        return parserConfiguration_;
    }
}
