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
package org.htmlunit.cyberneko.filters;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Locale;

import org.htmlunit.cyberneko.HTMLElements;
import org.htmlunit.cyberneko.HTMLNamedEntitiesParser;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.NamespaceContext;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLLocator;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;

/**
 * An HTML writer written as a filter. Besides serializing the HTML
 * event stream, the writer also passes the document events to the next
 * stage in the pipeline. This allows applications to insert writer
 * filters between other custom filters for debugging purposes.
 * <p>
 * Since an HTML document may have specified its encoding using the
 * &lt;META&gt; tag and http-equiv/content attributes, the writer will
 * automatically change any character set specified in this tag to
 * match the encoding of the output stream. Therefore, the character
 * encoding name used to construct the writer should be an official
 * <a href='http://www.iana.org/assignments/character-sets'>IANA</a>
 * encoding name and not a Java encoding name.</p>
 * <p>
 * <strong>Note:</strong>
 * The modified character set in the &lt;META&gt; tag is <em>not</em>
 * propagated to the next stage in the pipeline. The changed value is
 * only output to the stream; the original value is sent to the next
 * stage in the pipeline.</p>
 *
 * @author Andy Clark
 * @author Ronald Brill
 */
public class HTMLWriterFilter extends DefaultFilter {

    /** The encoding. */
    private final String encoding_;

    /**
     * The print writer used for serializing the document with the
     * appropriate character encoding.
     */
    private final PrintWriter printer_;

    /** Seen root element. */
    private boolean seenRootElement_;

    /** Element depth. */
    private int elementDepth_;

    /** Normalize character content. */
    private boolean normalize_;

    /** For every open element: true if the elements inside of it are svg or MathML elements. */
    private final ArrayDeque<Boolean> foreignContent_ = new ArrayDeque<>();

    private final HTMLElements htmlElements_;

    /** Constructs a writer filter that prints to standard out. */
    public HTMLWriterFilter() {
        encoding_ = StandardCharsets.UTF_8.name();
        printer_ = new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8));
        htmlElements_ = new HTMLElements();
    }

    /**
     * Constructs a writer filter using the specified output stream and
     * encoding.
     *
     * @param outputStream The output stream to write to.
     * @param encoding The encoding to be used for the output. The encoding name
     *                 should be an official IANA encoding name.
     * @throws UnsupportedEncodingException if the encoding is not supported
     */
    public HTMLWriterFilter(final OutputStream outputStream, final String encoding)
        throws UnsupportedEncodingException {
        this(new OutputStreamWriter(outputStream, encoding), encoding, new HTMLElements());
    }

    /**
     * Constructs a writer filter using the specified Java writer and
     * encoding.
     *
     * @param writer The Java writer to write to.
     * @param encoding The encoding to be used for the output. The encoding name
     *                 should be an official IANA encoding name.
     * @param htmlElements The element information used to decide which elements are empty.
     */
    public HTMLWriterFilter(final Writer writer, final String encoding, final HTMLElements htmlElements) {
        encoding_ = encoding;
        if (writer instanceof PrintWriter printWriter) {
            printer_ = printWriter;
        }
        else {
            printer_ = new PrintWriter(writer);
        }
        htmlElements_ = htmlElements;
    }

    /** Start document. */
    @Override
    public void startDocument(final XMLLocator locator, final String encoding,
            final NamespaceContext nscontext, final Augmentations augs)
        throws XNIException {
        seenRootElement_ = false;
        elementDepth_ = 0;
        normalize_ = true;
        foreignContent_.clear();
        super.startDocument(locator, encoding, nscontext, augs);
    }

    /** Comment. */
    @Override
    public void comment(final XMLString text, final Augmentations augs)
        throws XNIException {
        if (seenRootElement_ && elementDepth_ <= 0) {
            printer_.println();
        }
        printer_.print("<!--");
        printCharacters(text, false);
        printer_.print("-->");
        if (!seenRootElement_) {
            printer_.println();
        }
        printer_.flush();
    }

    /** Processing instruction. */
    @Override
    public void processingInstruction(final String target, final XMLString data, final Augmentations augs)
        throws XNIException {
        if (seenRootElement_ && elementDepth_ <= 0) {
            printer_.println();
        }
        printer_.print("<?");
        printer_.print(target);
        printer_.print(' ');
        printCharacters(data, false);
        printer_.print("?>");
        if (!seenRootElement_) {
            printer_.println();
        }
        printer_.flush();
    }

    /** Start element. */
    @Override
    public void startElement(final QName element, final XMLAttributes attributes, final Augmentations augs)
        throws XNIException {
        seenRootElement_ = true;
        elementDepth_++;

        final String name = element.getRawname();
        final int elementCode = htmlElements_.getElement(name).code;
        // inside svg and math there is no raw text, the parser decodes the entities of a script or style
        final boolean foreign = Boolean.TRUE.equals(foreignContent_.peek());
        foreignContent_.push(HTMLElements.SVG == elementCode
                        || "math".equalsIgnoreCase(name)
                        || (foreign
                                && HTMLElements.TITLE != elementCode
                                && !"foreignObject".equalsIgnoreCase(name)
                                && !"desc".equalsIgnoreCase(name)));
        normalize_ = foreign
                        || HTMLElements.PLAINTEXT != elementCode
                        && HTMLElements.SCRIPT != elementCode
                        && HTMLElements.STYLE != elementCode
                        && HTMLElements.XMP != elementCode;

        printStartElement(element, attributes, false);
        super.startElement(element, attributes, augs);
    }

    /** Empty element. */
    @Override
    public void emptyElement(final QName element, final XMLAttributes attributes, final Augmentations augs)
        throws XNIException {
        seenRootElement_ = true;
        printStartElement(element, attributes, true);
        super.emptyElement(element, attributes, augs);
    }

    /** Characters. */
    @Override
    public void characters(final XMLString text, final Augmentations augs)
        throws XNIException {
        printCharacters(text, normalize_);
        super.characters(text, augs);
    }

    /** End element. */
    @Override
    public void endElement(final QName element, final Augmentations augs)
        throws XNIException {
        elementDepth_--;
        foreignContent_.poll();
        normalize_ = true;
        printEndElement(element);
        super.endElement(element, augs);
    }

    /**
     * Prints an attribute value; the value is always written inside double quotes.
     * <p>
     * The scanner decodes the character references in attribute values, so the value has to be
     * encoded again. Otherwise parsing the output decodes a second time and the value changes
     * (e.g. {@code &amp;#106;avascript:} becomes {@code javascript:}).
     * Only {@code &} and {@code "} are encoded, which is all that is required for that
     * (as in the HTML serialization algorithm).</p>
     *
     * @param text the (decoded) attribute value
     */
    protected void printAttributeValue(final String text) {
        final int length = text.length();
        for (int j = 0; j < length; j++) {
            final char c = text.charAt(j);
            switch (c) {
                case '&':
                    printer_.print("&amp;");
                    break;
                case '"':
                    printer_.print("&quot;");
                    break;
                default:
                    printer_.print(c);
                    break;
            }
        }
        printer_.flush();
    }

    /**
     * Prints characters.
     *
     * @param text the characters
     * @param normalize if true, characters that have a named entity are written as entity
     *                  reference and newlines as the platform line separator
     */
    protected void printCharacters(final XMLString text, final boolean normalize) {
        if (normalize) {
            for (int i = 0; i < text.length(); i++) {
                final char c = text.charAt(i);
                if (c != '\n') {
                    final String entity = HTMLNamedEntitiesParser.get().lookupEntityRefFor(Character.toString(c));
                    if (entity != null) {
                        printer_.print(entity);
                    }
                    else {
                        printer_.print(c);
                    }
                }
                else {
                    printer_.println();
                }
            }
        }
        else {
            for (int i = 0; i < text.length(); i++) {
                final char c = text.charAt(i);
                printer_.print(c);
            }
        }
        printer_.flush();
    }

    /**
     * Prints a start tag.
     *
     * @param element the element
     * @param attributes the attributes
     * @param isEmpty if true, the tag is written as empty element tag ("/&gt;")
     */
    protected void printStartElement(final QName element, final XMLAttributes attributes, final boolean isEmpty) {
        // modify META[@http-equiv='content-type']/@content value
        int contentIndex = -1;
        String originalContent = null;
        if ("meta".equalsIgnoreCase(element.getRawname())) {
            String httpEquiv = null;
            final int length = attributes.getLength();
            for (int i = 0; i < length; i++) {
                final String anameLC = attributes.getQName(i).toLowerCase(Locale.ROOT);
                if ("http-equiv".equals(anameLC)) {
                    httpEquiv = attributes.getValue(i);
                }
                else if ("content".equals(anameLC)) {
                    contentIndex = i;
                }
            }
            if ("content-type".equalsIgnoreCase(httpEquiv)) {
                String contentLC = null;
                if (contentIndex != -1) {
                    originalContent = attributes.getValue(contentIndex);
                    contentLC = originalContent.toLowerCase(Locale.ROOT);
                }
                if (contentLC != null) {
                    final int charsetIndex = contentLC.indexOf("charset=");
                    if (charsetIndex != -1) {
                        contentLC = contentLC.substring(0, charsetIndex + 8);
                    }
                    else {
                        contentLC += ";charset=";
                    }
                    contentLC += encoding_;
                    attributes.setValue(contentIndex, contentLC);
                }
            }
        }

        // print element
        printer_.print('<');
        printer_.print(element.getRawname());
        final int attrCount = attributes != null ? attributes.getLength() : 0;
        for (int i = 0; i < attrCount; i++) {
            final String aname = attributes.getQName(i);
            final String avalue = attributes.getValue(i);
            printer_.print(' ');
            printer_.print(aname);
            printer_.print("=\"");
            printAttributeValue(avalue);
            printer_.print('"');
        }
        printer_.print(isEmpty ? " />" : '>');
        printer_.flush();

        // return original META[@http-equiv]/@content value
        if (contentIndex != -1 && originalContent != null) {
            attributes.setValue(contentIndex, originalContent);
        }
    }

    /**
     * Prints an end tag.
     *
     * @param element the element
     */
    protected void printEndElement(final QName element) {
        printer_.print("</");
        printer_.print(element.getRawname());
        printer_.print('>');
        printer_.flush();
    }

    /**
     * Prints the content as it is.
     *
     * @param content the content
     */
    protected void print(final String content) {
        printer_.print(content);
    }

    /**
     * Returns whether the root element has been started.
     *
     * @return true if the root element has been seen
     */
    protected boolean hasSeenRootElement() {
        return seenRootElement_;
    }

    /**
     * Returns the depth of the current element.
     *
     * @return the element depth
     */
    protected int getElementDepth() {
        return elementDepth_;
    }

    /**
     * Returns whether characters are written normalized, see
     * {@link #printCharacters(XMLString, boolean)}.
     *
     * @return true if characters are normalized
     */
    protected boolean getNormalize() {
        return normalize_;
    }
}