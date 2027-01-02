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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.htmlunit.cyberneko.HTMLElements.Element;
import org.htmlunit.cyberneko.filters.NamespaceBinder;
import org.htmlunit.cyberneko.xerces.util.XMLAttributesImpl;
import org.htmlunit.cyberneko.xerces.util.XMLAttributesImpl.EmptyXMLAttributesImpl;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.NamespaceContext;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLDocumentHandler;
import org.htmlunit.cyberneko.xerces.xni.XMLLocator;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLConfigurationException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLDocumentFilter;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLDocumentSource;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLParserConfiguration;

/**
 * Balances tags in an HTML document. This component receives document events
 * and tries to correct many common mistakes that human (and computer) HTML
 * document authors make. This tag balancer can:
 * <ul>
 * <li>add missing parent elements;</li>
 * <li>automatically close elements with optional end tags; and</li>
 * <li>handle mis-matched inline element tags.</li>
 * </ul>
 * <p>
 * This component recognizes the following features:</p>
 * <ul>
 * <li>http://cyberneko.org/html/features/augmentations</li>
 * <li>http://cyberneko.org/html/features/report-errors</li>
 * <li>http://cyberneko.org/html/features/balance-tags/document-fragment</li>
 * <li>http://cyberneko.org/html/features/balance-tags/ignore-outside-content</li>
 * </ul>
 * <p>
 * This component recognizes the following properties:</p>
 * <ul>
 * <li>http://cyberneko.org/html/properties/names/elems</li>
 * <li>http://cyberneko.org/html/properties/names/attrs</li>
 * <li>http://cyberneko.org/html/properties/error-reporter</li>
 * <li>http://cyberneko.org/html/properties/balance-tags/current-stack</li>
 * </ul>
 *
 * @see HTMLElements
 *
 * @author Andy Clark
 * @author Marc Guillemot
 * @author Ronald Brill
 */
public class HTMLTagBalancer
    implements XMLDocumentFilter, HTMLComponent {

    // features

    /** Namespaces. */
    protected static final String NAMESPACES = "http://xml.org/sax/features/namespaces";

    /** Include infoset augmentations. */
    protected static final String AUGMENTATIONS = "http://cyberneko.org/html/features/augmentations";

    /** Report errors. */
    protected static final String REPORT_ERRORS = "http://cyberneko.org/html/features/report-errors";

    /** Document fragment balancing only. */
    protected static final String DOCUMENT_FRAGMENT
                            = "http://cyberneko.org/html/features/balance-tags/document-fragment";

    /**
     * Feature: the document around a fragment is in quirks mode, a {@code table} inside a {@code p} does not
     * close the {@code p}. The default is {@code false}. Only for fragments, the mode of a whole document
     * depends on its doctype.
     */
    public static final String FRAGMENT_QUIRKS_MODE
                            = "http://cyberneko.org/html/features/balance-tags/fragment-quirks-mode";

    /**
     * Feature: svg and MathML elements are reported with their namespace like the HTML spec defines it, {@code xmlns}
     * attributes do not matter. The default is {@code true}. If disabled only the {@code xmlns} attributes are used,
     * e.g. for xhtml. There is no effect if the feature {@code http://xml.org/sax/features/namespaces} is off.
     */
    public static final String FOREIGN_NAMESPACES
                            = "http://cyberneko.org/html/features/balance-tags/foreign-namespaces";

    /** The namespace of the svg elements. */
    public static final String SVG_URI = "http://www.w3.org/2000/svg";

    /** The namespace of the MathML elements. */
    public static final String MATHML_URI = "http://www.w3.org/1998/Math/MathML";

    /** Ignore outside content. */
    protected static final String IGNORE_OUTSIDE_CONTENT
                            = "http://cyberneko.org/html/features/balance-tags/ignore-outside-content";

    /** Recognized features. */
    private static final String[] RECOGNIZED_FEATURES = {
        NAMESPACES,
        AUGMENTATIONS,
        REPORT_ERRORS,
        DOCUMENT_FRAGMENT,
        IGNORE_OUTSIDE_CONTENT,
        FRAGMENT_QUIRKS_MODE,
        FOREIGN_NAMESPACES,
    };

    /** Recognized features defaults. */
    private static final Boolean[] RECOGNIZED_FEATURES_DEFAULTS = {
        null,
        null,
        null,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.TRUE,
    };

    // properties

    /** Modify HTML element names: { "upper", "lower", "default" }. */
    protected static final String NAMES_ELEMS = "http://cyberneko.org/html/properties/names/elems";

    /** Modify HTML attribute names: { "upper", "lower", "default" }. */
    protected static final String NAMES_ATTRS = "http://cyberneko.org/html/properties/names/attrs";

    /** Error reporter. */
    protected static final String ERROR_REPORTER = "http://cyberneko.org/html/properties/error-reporter";

    /**
     * Name of the property holding the stack of elements in which context a document fragment should be parsed.
     */
    public static final String FRAGMENT_CONTEXT_STACK
                                = "http://cyberneko.org/html/properties/balance-tags/fragment-context-stack";

    /**
     * Maximum distance (in open elements) between the top of the stack and an
     * already open {@code <a>}/{@code <nobr>} for which the un-nesting
     * described in {@link #closeAndReopenThroughElement(int)} is still
     * performed. Beyond this distance the new element is simply nested as
     * before, which bounds the work (and the number of synthesized events)
     * caused by a single start tag on adversarial input.
     * <p>
     * This is the default of the property {@link #MAX_ADOPTION_DEPTH}.</p>
     */
    public static final int DEFAULT_MAX_ADOPTION_DEPTH = 100;

    /**
     * Maximum number of stack entries examined when searching for a parent
     * that is limited by a bounds element (see {@link #hasOpenParent}).
     * Table structures nested deeper than this are not meaningful in real
     * documents and are typically the signature of a denial-of-service input,
     * so the search is cut off instead of walking the whole stack for every
     * start tag.
     * <p>
     * This is the default of the property {@link #MAX_PARENT_SEARCH_DEPTH}.</p>
     */
    public static final int DEFAULT_MAX_PARENT_SEARCH_DEPTH = 100;

    /**
     * Maximum number of stack entries examined when searching for open elements
     * that a new start tag implicitly closes (e.g. a {@code <td>} closing the
     * previous {@code <td>}, an {@code <li>} closing the previous {@code <li>}).
     * <p>
     * The search normally ends quickly because it stops at block level elements
     * and at parents of the new element. Elements that are neither (like
     * {@code <div>}) do not stop it, so an input with many open elements followed
     * by many such start tags would otherwise cost one full stack walk per tag
     * (quadratic). Closing an element that is buried deeper than this limit is
     * not meaningful in real documents; in that case the new element is simply
     * nested instead.</p>
     * <p>
     * This is the default of the property {@link #MAX_CLOSE_SEARCH_DEPTH}.</p>
     */
    public static final int DEFAULT_MAX_CLOSE_SEARCH_DEPTH = 100;

    /**
     * Maximum number of stack entries examined by the "context" searches:
     * <ul>
     * <li>whether a {@code <table>}/{@code <form>} start tag is inside table structure but outside
     *     a cell (see {@link #isInTableStructureOutsideCell()}), and</li>
     * <li>finding the open element an end tag closes (see {@link #getElementDepth}).</li>
     * </ul>
     * Both walks can fail without removing anything from the stack, so on an input with many
     * open elements followed by many such tags every tag would cost a full stack walk (quadratic).
     * An end tag whose element is buried deeper than this limit is treated like an end tag
     * without a matching start tag.
     * <p>
     * This is the default of the property {@link #MAX_CONTEXT_SEARCH_DEPTH}.</p>
     */
    public static final int DEFAULT_MAX_CONTEXT_SEARCH_DEPTH = 100;

    /**
     * Maximum nesting depth of the elements in the generated document. Elements beyond this
     * depth do not nest any further: they are reported as empty elements and their content ends
     * up in the deepest open element. Browsers limit the depth of the DOM tree as well (Chrome 512,
     * Firefox about 200); without a limit a few kilobytes of unclosed tags produce trees that are
     * deep enough to overflow the stack of every recursive tree walker (DoS protection).
     * <p>
     * This is the default of the property {@link #MAX_ELEMENT_DEPTH}.</p>
     */
    public static final int DEFAULT_MAX_ELEMENT_DEPTH = 512;

    /**
     * Name of the property holding the maximum distance (in open elements) for which an open
     * {@code <a>}/{@code <nobr>} is un-nested by a new one. Integer, default {@value #DEFAULT_MAX_ADOPTION_DEPTH}.
     * See {@link #DEFAULT_MAX_ADOPTION_DEPTH}; use {@link Integer#MAX_VALUE} to remove the limit.
     */
    public static final String MAX_ADOPTION_DEPTH
                                = "http://cyberneko.org/html/properties/balance-tags/max-adoption-depth";

    /**
     * Name of the property holding the maximum number of stack entries examined when searching for the
     * required parent of table row/cell elements. Integer, default {@value #DEFAULT_MAX_PARENT_SEARCH_DEPTH}.
     * See {@link #DEFAULT_MAX_PARENT_SEARCH_DEPTH}; use {@link Integer#MAX_VALUE} to remove the limit.
     */
    public static final String MAX_PARENT_SEARCH_DEPTH
                                = "http://cyberneko.org/html/properties/balance-tags/max-parent-search-depth";

    /**
     * Name of the property holding the maximum number of stack entries examined when searching for the
     * open elements a start tag closes implicitly. Integer, default {@value #DEFAULT_MAX_CLOSE_SEARCH_DEPTH}.
     * See {@link #DEFAULT_MAX_CLOSE_SEARCH_DEPTH}; use {@link Integer#MAX_VALUE} to remove the limit.
     */
    public static final String MAX_CLOSE_SEARCH_DEPTH
                                = "http://cyberneko.org/html/properties/balance-tags/max-close-search-depth";

    /**
     * Name of the property holding the maximum number of stack entries examined when searching for the
     * element an end tag closes (and for the table/form context check). Integer, default
     * {@value #DEFAULT_MAX_CONTEXT_SEARCH_DEPTH}.
     * See {@link #DEFAULT_MAX_CONTEXT_SEARCH_DEPTH}; use {@link Integer#MAX_VALUE} to remove the limit.
     */
    public static final String MAX_CONTEXT_SEARCH_DEPTH
                                = "http://cyberneko.org/html/properties/balance-tags/max-context-search-depth";

    /**
     * Name of the property holding the maximum nesting depth of the generated document.
     * Integer, default {@value #DEFAULT_MAX_ELEMENT_DEPTH}.
     * See {@link #DEFAULT_MAX_ELEMENT_DEPTH}; use {@link Integer#MAX_VALUE} to remove the limit.
     */
    public static final String MAX_ELEMENT_DEPTH
                                = "http://cyberneko.org/html/properties/balance-tags/max-element-depth";

    /** Recognized properties. */
    private static final String[] RECOGNIZED_PROPERTIES = {
        NAMES_ELEMS,
        NAMES_ATTRS,
        ERROR_REPORTER,
        FRAGMENT_CONTEXT_STACK,
        MAX_ADOPTION_DEPTH,
        MAX_PARENT_SEARCH_DEPTH,
        MAX_CLOSE_SEARCH_DEPTH,
        MAX_CONTEXT_SEARCH_DEPTH,
        MAX_ELEMENT_DEPTH,
    };

    /** Recognized properties defaults. */
    private static final Object[] RECOGNIZED_PROPERTIES_DEFAULTS = {
        null,
        null,
        null,
        null,
        DEFAULT_MAX_ADOPTION_DEPTH,
        DEFAULT_MAX_PARENT_SEARCH_DEPTH,
        DEFAULT_MAX_CLOSE_SEARCH_DEPTH,
        DEFAULT_MAX_CONTEXT_SEARCH_DEPTH,
        DEFAULT_MAX_ELEMENT_DEPTH,
    };

    /** The start of the public ids that switch to quirks mode. */
    private static final String[] QUIRKS_PUBLIC_IDS = {
        "+//Silmaril//dtd html Pro ",
        "-//AS//DTD HTML 3.0 ",
        "-//AdvaSoft Ltd//DTD HTML 3.0 ",
        "-//IETF//DTD HTML ",
        "-//IETF//DTD HTML//",
        "-//Metrius//DTD Metrius Presentational//",
        "-//Microsoft//DTD Internet Explorer ",
        "-//Netscape Comm. Corp.//DTD ",
        "-//O'Reilly and Associates//DTD HTML ",
        "-//SQ//DTD HTML 2.0 ",
        "-//SoftQuad Software//DTD HoTMetaL PRO ",
        "-//SoftQuad//DTD HoTMetaL PRO ",
        "-//Spyglass//DTD HTML 2.0 ",
        "-//Sun Microsystems Corp.//DTD HotJava ",
        "-//W3C//DTD HTML 3 1995-03-24//",
        "-//W3C//DTD HTML 3.2",
        "-//W3C//DTD HTML 4.0 Frameset//",
        "-//W3C//DTD HTML 4.0 Transitional//",
        "-//W3C//DTD HTML Experimental ",
        "-//W3C//DTD W3 HTML//",
        "-//W3O//DTD W3 HTML ",
        "-//WebTechs//DTD Mozilla HTML",
    };

    /** Stacks that grew beyond this capacity are shrunk back when they are cleared. */
    private static final int MAX_RETAINED_STACK_CAPACITY = 1 << 12;

    /**
     * Largest number of slots added at once when one of the element stacks has to
     * grow. Below this size the capacity doubles, above it the stack grows linearly
     * in steps of this size (262,144 entries, about 1 MB of references).
     */
    private static final int MAX_STACK_GROWTH = 1 << 18;

    /** Don't modify HTML names. */
    private static final short NAMES_NO_CHANGE = 0;

    /** Uppercase HTML names. */
    private static final short NAMES_UPPERCASE = 1;

    /** Lowercase HTML names. */
    private static final short NAMES_LOWERCASE = 2;

    /** Namespaces. */
    protected boolean fNamespaces;

    /** Include infoset augmentations. */
    protected boolean fAugmentations;

    /** Report errors. */
    protected boolean fReportErrors;

    /** Document fragment balancing only. */
    protected boolean fDocumentFragment;

    /** Ignore outside content. */
    protected boolean fIgnoreOutsideContent;

    /** Allows self closing iframe tags. */
    protected boolean fAllowSelfclosingIframe;

    /** Allows self closing script tags. */
    protected boolean fAllowSelfclosingScript;

    /** Allows self closing tags. */
    protected boolean fAllowSelfclosingTags;

    // properties

    /** Modify HTML element names. */
    protected short fNamesElems;

    /** Error reporter. */
    protected HTMLErrorReporter fErrorReporter;

    // connections

    private XMLDocumentSource documentSource_;

    /** The document handler. */
    private XMLDocumentHandler documentHandler_;

    // state

    /** The element stack. */
    protected final InfoStackWithOpenCounters fElementStack = new InfoStackWithOpenCounters(20);

    /** The inline stack. */
    protected final InfoStack fFormattingStack = new InfoStack(10);

    /** True if seen anything. Important for xml declaration. */
    protected boolean fSeenAnything;

    /** True if doctype has been seen. */
    protected boolean fSeenDoctype;

    /** True if root element has been seen. */
    protected boolean fSeenRootElement;

    /**
     * True if seen the end of the document element. In other words,
     * this variable is set to false <em>until</em> the end &lt;/HTML&gt;
     * tag is seen (or synthesized). This is used to ensure that
     * extraneous events after the end of the document element do not
     * make the document stream ill-formed.
     */
    protected boolean fSeenRootElementEnd;

    /** True if an explicit (non-synthesized) {@code <html>} element has been seen. */
    protected boolean fSeenRealHtmlElement;

    /** True if seen {@code <head>} element. */
    protected boolean fSeenHeadElement;

    /** True if seen {@code <body>} element. */
    protected boolean fSeenBodyElement;
    private boolean fSeenBodyElementEnd;

    /** True if seen {@code frameset} element. */
    private boolean fSeenFramesetElement;

    /** True if seen non whitespace characters. */
    private boolean fSeenCharacters;

    /**
     * The "form element pointer" of the HTML spec: true from a form start tag until the form end tag,
     * also if the form element was closed implicitly before; then a later nested form start tag is
     * ignored, as in browsers. Not used inside a template.
     * <p>
     * Whether svg, select or template elements are open is not tracked with flags but taken from
     * the element stack ({@code fElementStack.isOpen(...)}), which is right for nested elements too.</p>
     */
    protected boolean fOpenedForm;

    // temp vars

    /** A qualified name. */
    private final EmptyXMLAttributesImpl fEmptyXMLAttributes = XMLAttributesImpl.EmptyXMLAttributesImpl.INSTANCE;

    /** A qualified name. */
    private final QName fQName = new QName();

    /** The listener notified about ignored start and end elements, may be null. */
    protected HTMLTagBalancingListener tagBalancingListener;
    private final LostText lostText_ = new LostText();

    private boolean forcedStartElement_;
    private boolean forcedEndElement_;

    /**
     * True after endDocument() started; the buffered end elements are replayed then
     * and must not be buffered again (like with ignore-outside-content).
     */
    private boolean documentEnded_;

    /**
     * Stack of elements determining the context in which a document fragment should be parsed.
     */
    private QName[] fragmentContextStack_ = null;
    private int fragmentContextStackSize_ = 0; // not 0 only when a fragment is parsed and fragmentContextStack_ is set

    /**
     * The code of the context element of the fragment if this is a table, colgroup, tbody, thead, tfoot or tr;
     * otherwise {@link HTMLElements#UNKNOWN}.
     */
    private short fragmentTableContext_ = HTMLElements.UNKNOWN;

    // the limits, see the DEFAULT_MAX_* constants
    private int fMaxAdoptionDepth_ = DEFAULT_MAX_ADOPTION_DEPTH;
    private int fMaxParentSearchDepth_ = DEFAULT_MAX_PARENT_SEARCH_DEPTH;
    private int fMaxCloseSearchDepth_ = DEFAULT_MAX_CLOSE_SEARCH_DEPTH;
    private int fMaxContextSearchDepth_ = DEFAULT_MAX_CONTEXT_SEARCH_DEPTH;
    private int fMaxElementDepth_ = DEFAULT_MAX_ELEMENT_DEPTH;

    /**
     * True directly after the start tag of a {@code <pre>}, {@code <listing>} or {@code <textarea>}:
     * a line feed right at the beginning of the content is dropped (HTML5 tree construction, "in body"
     * insertion mode). Every other event resets it.
     */
    private boolean fIgnoreNextLinefeed_;

    // true without a doctype (or with an old one), and for a fragment if FRAGMENT_QUIRKS_MODE is set
    private boolean fQuirksMode_;

    // BODY or HTML if the last thing (besides whitespace and comments) was their end tag, otherwise -1
    private short fAfterEndTag_;

    // the comments and processing instructions after </body> and </html>; content after these end
    // tags still belongs to the body, so they are sent when the elements are really closed
    private final List<AfterHeadEntry> afterBodyContent_ = new ArrayList<>(4);
    private final List<AfterHeadEntry> afterHtmlContent_ = new ArrayList<>(4);

    // false if the scanner sends the content of noscript as text
    private boolean fParseNoscriptContent_;

    // true if the context of the fragment is a select
    private boolean fSelectContext_;

    // true if svg and MathML elements are reported with their namespace
    private boolean fForeignNamespaces_;

    // true if the last start tag created an element inside svg or math
    private boolean fForeignElement_;

    private final List<ElementEntry> endElementsBuffer_ = new ArrayList<>(4);

    /** The buffered {@code </head>} (see {@link #endElement}), as long as it is in the buffer. */
    private ElementEntry headEndEntry_;

    /**
     * Whitespace, comments and processing instructions that came while {@code </head>} was buffered;
     * they belong into {@code <html>} after the head (HTML spec, "after head" insertion mode) and are
     * sent when the buffered {@code </head>} is.
     */
    private final List<AfterHeadEntry> afterHeadContent_ = new ArrayList<>(4);
    /**
     * Number of discarded {@code <body>}/{@code <html>} start tags per raw name. Only these two are
     * ever looked up (their end tags are swallowed once), so nothing else is recorded; a list
     * would make every end tag a linear scan.
     */
    private final Map<String, Integer> discardedStartElements = new HashMap<>(4);

    private final HTMLConfiguration htmlConfiguration_;

    HTMLTagBalancer(final HTMLConfiguration htmlConfiguration) {
        htmlConfiguration_ = htmlConfiguration;
    }

    /** Returns the default state for a feature. */
    @Override
    public Boolean getFeatureDefault(final String featureId) {
        final int length = RECOGNIZED_FEATURES.length;
        for (int i = 0; i < length; i++) {
            if (RECOGNIZED_FEATURES[i].equals(featureId)) {
                return RECOGNIZED_FEATURES_DEFAULTS[i];
            }
        }
        return null;
    }

    /** Returns the default state for a property. */
    @Override
    public Object getPropertyDefault(final String propertyId) {
        final int length = RECOGNIZED_PROPERTIES.length;
        for (int i = 0; i < length; i++) {
            if (RECOGNIZED_PROPERTIES[i].equals(propertyId)) {
                return RECOGNIZED_PROPERTIES_DEFAULTS[i];
            }
        }
        return null;
    }

    /** Returns recognized features. */
    @Override
    public String[] getRecognizedFeatures() {
        return RECOGNIZED_FEATURES;
    }

    /** Returns recognized properties. */
    @Override
    public String[] getRecognizedProperties() {
        return RECOGNIZED_PROPERTIES;
    }

    /** Resets the component. */
    @Override
    public void reset(final XMLParserConfiguration xmlParserConfiguration) throws XMLConfigurationException {
        // get features
        fNamespaces = xmlParserConfiguration.getFeature(NAMESPACES);
        fAugmentations = xmlParserConfiguration.getFeature(AUGMENTATIONS);
        fReportErrors = xmlParserConfiguration.getFeature(REPORT_ERRORS);
        fDocumentFragment = xmlParserConfiguration.getFeature(DOCUMENT_FRAGMENT);
        fIgnoreOutsideContent = xmlParserConfiguration.getFeature(IGNORE_OUTSIDE_CONTENT);
        fAllowSelfclosingIframe = xmlParserConfiguration.getFeature(HTMLScanner.ALLOW_SELFCLOSING_IFRAME);
        fAllowSelfclosingScript = xmlParserConfiguration.getFeature(HTMLScanner.ALLOW_SELFCLOSING_SCRIPT);
        fAllowSelfclosingTags = xmlParserConfiguration.getFeature(HTMLScanner.ALLOW_SELFCLOSING_TAGS);
        fParseNoscriptContent_ = xmlParserConfiguration.getFeature(HTMLScanner.PARSE_NOSCRIPT_CONTENT);

        // get properties
        fNamesElems = getNamesValue(String.valueOf(xmlParserConfiguration.getProperty(NAMES_ELEMS)));
        fErrorReporter = (HTMLErrorReporter) xmlParserConfiguration.getProperty(ERROR_REPORTER);

        fMaxAdoptionDepth_ = getLimit(MAX_ADOPTION_DEPTH, xmlParserConfiguration.getProperty(MAX_ADOPTION_DEPTH),
                DEFAULT_MAX_ADOPTION_DEPTH);
        fMaxParentSearchDepth_ = getLimit(MAX_PARENT_SEARCH_DEPTH,
                xmlParserConfiguration.getProperty(MAX_PARENT_SEARCH_DEPTH), DEFAULT_MAX_PARENT_SEARCH_DEPTH);
        fMaxCloseSearchDepth_ = getLimit(MAX_CLOSE_SEARCH_DEPTH,
                xmlParserConfiguration.getProperty(MAX_CLOSE_SEARCH_DEPTH), DEFAULT_MAX_CLOSE_SEARCH_DEPTH);
        fMaxContextSearchDepth_ = getLimit(MAX_CONTEXT_SEARCH_DEPTH,
                xmlParserConfiguration.getProperty(MAX_CONTEXT_SEARCH_DEPTH), DEFAULT_MAX_CONTEXT_SEARCH_DEPTH);
        fMaxElementDepth_ = getLimit(MAX_ELEMENT_DEPTH, xmlParserConfiguration.getProperty(MAX_ELEMENT_DEPTH),
                DEFAULT_MAX_ELEMENT_DEPTH);

        fIgnoreNextLinefeed_ = false;
        fForeignElement_ = false;
        fSeenAnything = false;
        fSeenDoctype = false;
        fSeenRootElement = false;
        fSeenRootElementEnd = false;
        fSeenRealHtmlElement = false;
        fSeenHeadElement = false;
        fSeenBodyElement = false;
        fSeenBodyElementEnd = false;
        fSeenFramesetElement = false;
        fSeenCharacters = false;

        fOpenedForm = false;

        fragmentContextStack_ = (QName[]) xmlParserConfiguration.getProperty(FRAGMENT_CONTEXT_STACK);
        if (fragmentContextStack_ != null) {
            fSeenAnything = fragmentContextStack_.length > 0;
            // use indexed loop to avoid Iterator allocation
            for (int i = 0; i < fragmentContextStack_.length; i++) {
                final QName qname = fragmentContextStack_[i];
                final String qnameLocalpartLC = qname.getLocalpart().toLowerCase(Locale.ROOT);
                switch (qnameLocalpartLC) {
                    case "html" -> {
                        fSeenRootElement = true;
                        fSeenRealHtmlElement = true;
                    }
                    case "body" -> {
                        fSeenHeadElement = true;
                        fSeenBodyElement = true;
                    }
                    // svg, select and template of the context are on the element stack
                    case "form" -> fOpenedForm = true;
                }
            }
        }

        lostText_.clear();

        forcedStartElement_ = false;
        forcedEndElement_ = false;
        documentEnded_ = false;

        endElementsBuffer_.clear();
        headEndEntry_ = null;
        afterHeadContent_.clear();
        fSelectContext_ = fragmentContextStack_ != null && fragmentContextStack_.length > 0
                && "select".equalsIgnoreCase(fragmentContextStack_[fragmentContextStack_.length - 1].getLocalpart());
        fForeignNamespaces_ = fNamespaces && xmlParserConfiguration.getFeature(FOREIGN_NAMESPACES);
        fQuirksMode_ = !fDocumentFragment || xmlParserConfiguration.getFeature(FRAGMENT_QUIRKS_MODE);
        fAfterEndTag_ = -1;
        afterBodyContent_.clear();
        afterHtmlContent_.clear();
        discardedStartElements.clear();
    }

    /** Sets a feature. */
    @Override
    public void setFeature(final String featureId, final boolean state)
        throws XMLConfigurationException {

        switch (featureId) {
            case AUGMENTATIONS:
                fAugmentations = state;
                return;
            case REPORT_ERRORS:
                fReportErrors = state;
                return;
            case IGNORE_OUTSIDE_CONTENT:
                fIgnoreOutsideContent = state;
                return;
        }
    }

    /** Sets a property. */
    @Override
    public void setProperty(final String propertyId, final Object value)
        throws XMLConfigurationException {

        if (propertyId.equals(NAMES_ELEMS)) {
            fNamesElems = getNamesValue(String.valueOf(value));
            return;
        }

        switch (propertyId) {
            case MAX_ADOPTION_DEPTH:
                fMaxAdoptionDepth_ = getLimit(propertyId, value, DEFAULT_MAX_ADOPTION_DEPTH);
                break;
            case MAX_PARENT_SEARCH_DEPTH:
                fMaxParentSearchDepth_ = getLimit(propertyId, value, DEFAULT_MAX_PARENT_SEARCH_DEPTH);
                break;
            case MAX_CLOSE_SEARCH_DEPTH:
                fMaxCloseSearchDepth_ = getLimit(propertyId, value, DEFAULT_MAX_CLOSE_SEARCH_DEPTH);
                break;
            case MAX_CONTEXT_SEARCH_DEPTH:
                fMaxContextSearchDepth_ = getLimit(propertyId, value, DEFAULT_MAX_CONTEXT_SEARCH_DEPTH);
                break;
            case MAX_ELEMENT_DEPTH:
                fMaxElementDepth_ = getLimit(propertyId, value, DEFAULT_MAX_ELEMENT_DEPTH);
                break;
            default:
                break;
        }
    }

    /**
     * Converts the value of one of the limit properties.
     *
     * @param propertyId the id of the property (for the error message)
     * @param value an {@link Integer} or a {@link String} holding an integer; <code>null</code> selects the default
     * @param defaultValue the default
     * @return the limit
     * @throws IllegalArgumentException if the value is not an integer or smaller than 1
     */
    private static int getLimit(final String propertyId, final Object value, final int defaultValue) {
        if (value == null) {
            return defaultValue;
        }

        final int limit;
        try {
            limit = Integer.parseInt(String.valueOf(value).trim());
        }
        catch (final NumberFormatException e) {
            throw new IllegalArgumentException("Property " + propertyId + " must be an integer but is '" + value + "'", e);
        }
        if (limit < 1) {
            throw new IllegalArgumentException("Property " + propertyId + " must be at least 1 but is " + limit);
        }

        return limit;
    }

    /** Sets the document handler. */
    @Override
    public void setDocumentHandler(final XMLDocumentHandler handler) {
        documentHandler_ = handler;
    }

    /** Returns the document handler. */
    @Override
    public XMLDocumentHandler getDocumentHandler() {
        return documentHandler_;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setDocumentSource(final XMLDocumentSource source) {
        documentSource_ = source;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public XMLDocumentSource getDocumentSource() {
        return documentSource_;
    }

    /** Start document. */
    @Override
    public void startDocument(final XMLLocator locator, final String encoding,
                    final NamespaceContext nscontext, final Augmentations augs)
        throws XNIException {

        // reset state
        fElementStack.clear();
        fragmentTableContext_ = HTMLElements.UNKNOWN;

        if (fragmentContextStack_ != null) {
            fragmentContextStackSize_ = fragmentContextStack_.length;
            // use indexed loop to avoid Iterator allocation
            for (int i = 0; i < fragmentContextStackSize_; i++) {
                final QName name = fragmentContextStack_[i];
                final Element elt = htmlConfiguration_.getHtmlElements().getElement(name.getLocalpart());
                if (isInForeignContent()) {
                    // the attributes of the context are not known, so annotation-xml is no integration point
                    fElementStack.push(new ForeignInfo(elt, name, null, isIntegrationPoint(elt, null),
                                                        getForeignNamespace(elt)));
                }
                else if (isForeignRoot(elt)) {
                    fElementStack.push(new ForeignInfo(elt, name, null, false, getRootNamespace(elt)));
                }
                else {
                    fElementStack.push(new Info(elt, name));
                }
            }

            if (fragmentContextStackSize_ > 0 && !(fElementStack.peek() instanceof ForeignInfo)) {
                final short contextCode = fElementStack.peek().element.code;
                switch (contextCode) {
                    case HTMLElements.TABLE, HTMLElements.COLGROUP, HTMLElements.TBODY, HTMLElements.THEAD,
                         HTMLElements.TFOOT, HTMLElements.TR:
                        fragmentTableContext_ = contextCode;
                        break;
                    default:
                }
            }
        }
        else {
            fragmentContextStackSize_ = 0;
        }

        // pass on event
        if (documentHandler_ != null) {
            documentHandler_.startDocument(locator, encoding, nscontext, augs);
        }

    }

    // old methods

    /** XML declaration. */
    @Override
    public void xmlDecl(final String version, final String encoding, final String standalone,
                    final Augmentations augs) throws XNIException {
        if (!fSeenAnything && documentHandler_ != null) {
            documentHandler_.xmlDecl(version, encoding, standalone, augs);
        }
    }

    /** Doctype declaration. */
    @Override
    public void doctypeDecl(final String rootElementName, final String publicId,
            final String systemId, final Augmentations augs) throws XNIException {
        fSeenAnything = true;
        if (fReportErrors) {
            if (fSeenRootElement) {
                fErrorReporter.reportError("HTML2010", null);
            }
            else if (fSeenDoctype) {
                fErrorReporter.reportError("HTML2011", null);
            }
        }
        if (!fSeenRootElement && !fSeenDoctype) {
            fSeenDoctype = true;
            if (!fDocumentFragment) {
                fQuirksMode_ = isQuirksDoctype(rootElementName, publicId, systemId);
            }
            if (documentHandler_ != null) {
                documentHandler_.doctypeDecl(rootElementName, publicId, systemId, augs);
            }
        }
    }

    /** End document. */
    @Override
    public void endDocument(final Augmentations augs) throws XNIException {

        // </body> and </html> have been buffered to consider outside content;
        // endElement() must not buffer them again
        documentEnded_ = true;
        consumeBufferedEndElements();

        // handle empty document
        if (!fSeenRootElement && !fDocumentFragment) {
            if (fReportErrors) {
                fErrorReporter.reportError("HTML2000", null);
            }
            if (documentHandler_ != null) {
                fSeenRootElementEnd = false;
                forceStartBody(); // will force <html> and <head></head>
                final String body = NAMES_UPPERCASE == fNamesElems ? "BODY" : "body";
                fQName.setValues(null, body, body, null);
                callEndElement(fQName, synthesizedAugs());

                final String ename = NAMES_UPPERCASE == fNamesElems ? "HTML" : "html";
                fQName.setValues(null, ename, ename, null);
                callEndElement(fQName, synthesizedAugs());
            }
        }

        // pop all remaining elements
        else {
            final int length = fElementStack.length - fragmentContextStackSize_;
            for (int i = 0; i < length; i++) {
                final Info info = fElementStack.pop();
                if (fReportErrors) {
                    final String ename = info.qname.getRawname();
                    fErrorReporter.reportWarning("HTML2001", new Object[]{ename});
                }
                if (documentHandler_ != null) {
                    addBodyIfNeeded(info.element.code);
                    callEndElement(info.qname, synthesizedAugs());
                    sendAfterBodyContent(info.element.code);
                }
            }
        }

        // call handler
        if (documentHandler_ != null) {
            documentHandler_.endDocument(augs);
        }

    }

    /**
     * Consumes end-element events that have been buffered (e.g.
     * {@code </head>}, {@code </body>}, {@code </html>}) so they can be
     * replayed at the correct point in the document — typically at the
     * very end, after all outside content has been processed.
     * <p>
     * The size-1 and size-2 fast paths avoid allocating a copy of the
     * buffer list. These cover the overwhelmingly common cases:</p>
     * <ul>
     *   <li><b>size 1</b> — only {@code </head>} was buffered.</li>
     *   <li><b>size 2</b> — {@code </body>} and {@code </html>} were
     *       buffered (or {@code </head>} followed by {@code </body>}).</li>
     * </ul>
     * The general path (size &gt; 2) replays the entries that are in the buffer
     * when it starts and removes them afterwards; entries that {@link #endElement}
     * adds to the buffer meanwhile stay in it.
     */
    private void consumeBufferedEndElements() {
        final int s = endElementsBuffer_.size();
        if (s == 0) {
            return;
        }

        if (s == 1) {
            final ElementEntry entry = endElementsBuffer_.get(0);
            forcedEndElement_ = true;
            endElement(entry.name_, entry.augs_);
            sendAfterHeadContent(entry);
            endElementsBuffer_.clear();
            return;
        }

        if (s == 2) {
            final ElementEntry entry0 = endElementsBuffer_.get(0);
            final ElementEntry entry1 = endElementsBuffer_.get(1);
            forcedEndElement_ = true;
            endElement(entry0.name_, entry0.augs_);
            sendAfterHeadContent(entry0);
            forcedEndElement_ = true;
            endElement(entry1.name_, entry1.augs_);
            sendAfterHeadContent(entry1);
            endElementsBuffer_.clear();
            return;
        }

        final int bufferSize = endElementsBuffer_.size();
        for (int i = 0; i < bufferSize; i++) {
            final ElementEntry entry = endElementsBuffer_.get(i);
            forcedEndElement_ = true;
            endElement(entry.name_, entry.augs_);
            sendAfterHeadContent(entry);
        }
        endElementsBuffer_.subList(0, bufferSize).clear();
    }

    /**
     * Whether {@code </head>} is buffered and the head is still the current node: whitespace,
     * comments and processing instructions go into {@code <html>} after the head then
     * (HTML spec, "after head" insertion mode).
     */
    private boolean isAfterHead() {
        return headEndEntry_ != null
                && endElementsBuffer_.size() == 1
                && !fDocumentFragment
                && fElementStack.length > 0
                && fElementStack.peek().element.code == HTMLElements.HEAD;
    }

    /**
     * Holds back the leading whitespace of the text if {@code </head>} is buffered: it belongs into
     * {@code <html>} (HTML spec, "after head" insertion mode). The rest of the text, if any, is
     * processed as usual.
     *
     * @param text the text
     * @param augs the augmentations
     * @return true if the text has been handled
     */
    private boolean holdBackAfterHeadWhitespace(final XMLString text, final Augmentations augs) {
        if (!isAfterHead()) {
            return false;
        }
        final int length = text.length();
        int leading = 0;
        while (leading < length && HTMLScanner.isHtmlWhitespace(text.charAt(leading))) {
            leading++;
        }
        if (leading == length) {
            afterHeadContent_.add(new AfterHeadEntry(text, augs, false, null));
            return true;
        }
        if (leading > 0) {
            final String content = text.toString();
            final XMLString whitespace = new XMLString(content.substring(0, leading));
            afterHeadContent_.add(new AfterHeadEntry(whitespace, augs, false, null));
            characters(new XMLString(content.substring(leading)), augs);
            return true;
        }
        return false;
    }

    /**
     * Sends the content collected while {@code </head>} was buffered, once the given replayed
     * end element was the buffered {@code </head>}; the current node is {@code <html>} then.
     *
     * @param replayed the end element just replayed from the buffer
     */
    private void sendAfterHeadContent(final ElementEntry replayed) {
        if (replayed != headEndEntry_) {
            return;
        }
        headEndEntry_ = null;
        sendHeldBackContent(afterHeadContent_);
    }

    /**
     * Sends the comments and processing instructions that were found after an end tag.
     *
     * @param closed the code of the element that was closed right now
     */
    private void sendAfterBodyContent(final short closed) {
        if (closed == HTMLElements.BODY) {
            sendHeldBackContent(afterBodyContent_);
        }
        else if (closed == HTMLElements.HTML) {
            sendHeldBackContent(afterHtmlContent_);
        }
    }

    /**
     * Holds back a comment or processing instruction after {@code </body>} (it belongs to the html
     * element) or {@code </html>} (it belongs to the document).
     */
    private boolean holdBackAfterEndTag(final XMLString text, final Augmentations augs, final String target) {
        if (fAfterEndTag_ == -1) {
            return false;
        }
        final List<AfterHeadEntry> content = fAfterEndTag_ == HTMLElements.BODY ? afterBodyContent_ : afterHtmlContent_;
        content.add(new AfterHeadEntry(text, augs, target == null, target));
        return true;
    }

    private void sendHeldBackContent(final List<AfterHeadEntry> content) {
        if (content.isEmpty()) {
            return;
        }
        if (documentHandler_ != null) {
            for (final AfterHeadEntry entry : content) {
                if (entry.target_ != null) {
                    documentHandler_.processingInstruction(entry.target_, entry.text_, entry.augs_);
                }
                else if (entry.comment_) {
                    documentHandler_.comment(entry.text_, entry.augs_);
                }
                else {
                    documentHandler_.characters(entry.text_, entry.augs_);
                }
            }
        }
        content.clear();
    }

    /** Comment. */
    @Override
    public void comment(final XMLString text, final Augmentations augs) throws XNIException {
        fIgnoreNextLinefeed_ = false;
        fSeenAnything = true;
        if (isAfterHead()) {
            afterHeadContent_.add(new AfterHeadEntry(text, augs, true, null));
            return;
        }
        if (holdBackAfterEndTag(text, augs, null)) {
            return;
        }
        consumeEarlyTextIfNeeded();
        if (documentHandler_ != null) {
            documentHandler_.comment(text, augs);
        }
    }

    private void consumeEarlyTextIfNeeded() {
        if (!lostText_.isEmpty()) {
            if (!fSeenBodyElement) {
                forceStartBody();
            }
            lostText_.refeed(this);
        }
    }

    /** Processing instruction. */
    @Override
    public void processingInstruction(final String target, final XMLString data,
                    final Augmentations augs) throws XNIException {
        fIgnoreNextLinefeed_ = false;
        fSeenAnything = true;
        if (isAfterHead()) {
            afterHeadContent_.add(new AfterHeadEntry(data, augs, false, target));
            return;
        }
        if (holdBackAfterEndTag(data, augs, target)) {
            return;
        }
        consumeEarlyTextIfNeeded();
        if (documentHandler_ != null) {
            documentHandler_.processingInstruction(target, data, augs);
        }
    }

    /** Start element. */
    @Override
    public void startElement(final QName elem, XMLAttributes attrs, final Augmentations augs)
        throws XNIException {
        fSeenAnything = true;

        final boolean isForcedCreation = forcedStartElement_;
        forcedStartElement_ = false;
        fIgnoreNextLinefeed_ = false;

        // check for end of document
        if (fSeenRootElementEnd) {
            notifyDiscardedStartElement(elem, attrs, augs);
            return;
        }

        // get element information
        final HTMLElements.Element element = getElement(elem);
        final short elementCode = element.code;

        if (fAfterEndTag_ != -1 && elementCode != HTMLElements.HTML && !fSeenFramesetElement) {
            fAfterEndTag_ = -1;
        }

        // text before the first tag starts the body; only the tags of the document structure
        // are still accepted after it (their attributes are used)
        if (!fSeenBodyElement
                && !lostText_.isEmpty()
                && elementCode != HTMLElements.HTML
                && elementCode != HTMLElements.HEAD
                && elementCode != HTMLElements.BODY
                && elementCode != HTMLElements.FRAMESET) {
            consumeEarlyTextIfNeeded();
        }

        fForeignElement_ = false;
        if (elementCode == HTMLElements.IMAGE && !isInForeignContent()) {
            // <image> is <img> (HTML spec)
            startElement(createQName(fNamesElems == NAMES_UPPERCASE ? "IMG" : "img"), attrs, augs);
            return;
        }
        if (isInForeignContent()) {
            if (!isForeignBreakout(element, attrs)) {
                startForeignElement(element, elem, attrs, augs);
                return;
            }
            // this html element ends the svg or math element
            while (fElementStack.length > fragmentContextStackSize_ && isInForeignContent()) {
                popAndEnd();
            }
        }
        if (fSelectContext_ && elementCode == HTMLElements.INPUT) {
            // ignored, it does not close the select around the fragment (HTML spec)
            notifyDiscardedStartElement(elem, attrs, augs);
            return;
        }
        if (fForeignNamespaces_) {
            setNamespace(element, elem);
        }

        if (fragmentTableContext_ != HTMLElements.UNKNOWN && isIgnoredInTableFragment(elementCode)) {
            notifyDiscardedStartElement(elem, attrs, augs);
            return;
        }

        // HTML5: a new <a> or <nobr> closes an open one of the same type, even across
        // intervening elements (see closeAndReopenThroughElement). Other formatting
        // elements (<b>, <i>, <u>, ...) have no such rule and nest normally.
        // findLastOpen() already respects marker elements and MAX_ADOPTION_DEPTH.
        if (elementCode == HTMLElements.A || elementCode == HTMLElements.NOBR) {
            final int pos = findLastOpen(elementCode);
            if (pos != -1) {
                closeAndReopenThroughElement(pos);
            }
        }

        reopenFormattingElements(null);

        // the creation of some elements like TABLE or SELECT can't be forced. Any others?
        if (isForcedCreation && (elementCode == HTMLElements.TABLE || elementCode == HTMLElements.SELECT)) {
            return; // don't accept creation
        }

        // ignore multiple html, head, body elements
        final boolean inTemplate = fElementStack.isOpen(HTMLElements.TEMPLATE);

        if (fSeenRootElement && elementCode == HTMLElements.HTML) {
            notifyDiscardedStartElement(elem, attrs, augs);
            return;
        }
        // accept only frame and frameset within frameset
        if (fSeenFramesetElement
                && elementCode != HTMLElements.FRAME
                && elementCode != HTMLElements.FRAMESET
                && elementCode != HTMLElements.NOFRAMES) {
            notifyDiscardedStartElement(elem, attrs, augs);
            return;
        }

        // a select start tag inside a select closes it and is ignored (HTML spec, "in select" insertion mode)
        if (elementCode == HTMLElements.SELECT && !inTemplate && fElementStack.isOpen(HTMLElements.SELECT)) {
            final QName select = createQName(fNamesElems == NAMES_UPPERCASE ? "SELECT" : "select");
            endElement(select, synthesizedAugs());

            notifyDiscardedStartElement(elem, attrs, augs);
            return;
        }

        if (elementCode == HTMLElements.HTML && !isForcedCreation) {
            fSeenRealHtmlElement = true;
        }

        if (elementCode == HTMLElements.HEAD) {
            if (fSeenHeadElement) {
                notifyDiscardedStartElement(elem, attrs, augs);
                return;
            }
            fSeenHeadElement = true;
        }
        else if (elementCode == HTMLElements.FRAMESET) {
            if (fSeenBodyElement && fSeenCharacters) {
                notifyDiscardedStartElement(elem, attrs, augs);
                return;
            }
            // create <head></head> if none was present
            if (!fSeenHeadElement) {
                final QName head = createQName(fNamesElems == NAMES_UPPERCASE ? "HEAD" : "head");
                forceStartElement(head, fEmptyXMLAttributes, synthesizedAugs());
                endElement(head, synthesizedAugs());
            }
            consumeBufferedEndElements(); // </head> (if any) has been buffered

            // maybe we had some text before...
            consumeEarlyTextIfNeeded();
            // check body again
            if (fSeenBodyElement) {
                notifyDiscardedStartElement(elem, attrs, augs);
                return;
            }

            fSeenFramesetElement = true;
        }
        else if (elementCode == HTMLElements.BODY) {
            // a <body> start tag inside a template is ignored (HTML spec, "in body" insertion mode)
            if (fElementStack.isOpen(HTMLElements.TEMPLATE)) {
                notifyDiscardedStartElement(elem, attrs, augs);
                return;
            }
            // create <head></head> if none was present
            if (!fSeenHeadElement) {
                final QName head = createQName(fNamesElems == NAMES_UPPERCASE ? "HEAD" : "head");
                forceStartElement(head, fEmptyXMLAttributes, synthesizedAugs());
                endElement(head, synthesizedAugs());
            }
            consumeBufferedEndElements(); // </head> (if any) has been buffered

            if (fSeenBodyElement) {
                notifyDiscardedStartElement(elem, attrs, augs);
                return;
            }
            fSeenBodyElement = true;
        }
        else if (elementCode == HTMLElements.FORM) {
            // inside a template forms are not limited (HTML spec, no form element pointer)
            if (fOpenedForm && !inTemplate) {
                notifyDiscardedStartElement(elem, attrs, augs);
                return;
            }

            if (!inTemplate) {
                fOpenedForm = true;
            }

            // check if inside a table
            //    forms are only valid inside td/th/caption
            //    otherwise close the form
            if (isInTableStructureOutsideCell()) {
                if (documentHandler_ != null) {
                    callStartElement(elem, attrs, augs);
                    callEndElement(createQName(fNamesElems == NAMES_UPPERCASE ? "FORM" : "form"),
                                        synthesizedAugs());
                }
                // the form stays the current one until </form> (HTML spec, form element pointer)
                return;
            }
        }
        else if (fSeenHeadElement
                    && !fSeenFramesetElement
                    && elementCode == HTMLElements.FRAME) {
            notifyDiscardedStartElement(elem, attrs, augs);
            return;
        }
        else if (elementCode == HTMLElements.UNKNOWN) {
            consumeBufferedEndElements();
        }
        else if (elementCode == HTMLElements.TABLE) {
            // check if inside another table
            //    tables are only valid inside td/th/caption
            //    otherwise close the surrounding table
            if (isInTableStructureOutsideCell()) {
                final QName table = createQName(fNamesElems == NAMES_UPPERCASE ? "TABLE" : "table");
                endElement(table, synthesizedAugs());
            }
            // only in quirks mode a table is possible inside a p
            if (!fQuirksMode_ && fElementStack.isOpen(HTMLElements.P)) {
                for (int i = getElementDepth(htmlConfiguration_.getHtmlElements().getElement("p")); i > 0; i--) {
                    popAndEnd();
                }
            }
        }

        // check proper parent
        if (element.parents_ != null && !(fSeenFramesetElement && elementCode == HTMLElements.NOFRAMES)) {
            final HTMLElements.Element preferedParent = element.parents_[0];
            if (fDocumentFragment
                    && !fSeenRealHtmlElement
                    && (preferedParent.code == HTMLElements.HEAD || preferedParent.code == HTMLElements.BODY)) {
                // nothing, don't force HEAD or BODY creation for a document fragment
                // if there was no explicit head before
            }
            else if (fElementStack.length > 0
                        && fElementStack.data[fElementStack.length - 1].element.code == HTMLElements.TEMPLATE) {
                // nothing, don't force/check parent for the direct template children
            }
            else if ((preferedParent.code == HTMLElements.BODY || preferedParent.code == HTMLElements.HEAD)
                        && fElementStack.isOpen(HTMLElements.TEMPLATE)) {
                // nothing, the content of a template is parsed like the content of a body;
                // without this a template inside <head> got a forced <body> inside it
            }
            else if (!fSeenRootElement && !fDocumentFragment) {
                final String pname = fNamesElems == NAMES_UPPERCASE
                                        ? preferedParent.name : preferedParent.lowercaseName;
                if (fReportErrors) {
                    final String ename = elem.getRawname();
                    fErrorReporter.reportWarning("HTML2002", new Object[]{ename, pname});
                }
                final QName qname = createQName(pname);
                final boolean parentCreated =
                        forceStartElementParentCreated(qname, fEmptyXMLAttributes, synthesizedAugs());
                if (!parentCreated) {
                    if (!isForcedCreation) {
                        notifyDiscardedStartElement(elem, attrs, augs);
                    }
                    return;
                }
            }
            else {
                if (preferedParent.code != HTMLElements.HEAD || (!fSeenBodyElement && !fDocumentFragment)) {
                    if (!hasOpenParent(element)) {
                        // no parent found
                        final String pname = fNamesElems == NAMES_UPPERCASE
                                                ? preferedParent.name : preferedParent.lowercaseName;
                        if (fReportErrors) {
                            final String ename = elem.getRawname();
                            fErrorReporter.reportWarning("HTML2004", new Object[]{ename, pname});
                        }

                        final QName qname = createQName(pname);
                        final boolean parentCreated =
                                        forceStartElementParentCreated(qname, fEmptyXMLAttributes, synthesizedAugs());
                        if (!parentCreated) {
                            if (!isForcedCreation) {
                                notifyDiscardedStartElement(elem, attrs, augs);
                            }
                            return;
                        }
                    }
                }
            }
        }

        // close previous elements
        // all elements close a <script>
        // in head, no element has children
        final int elementsLength = fElementStack.length;
        if ((elementsLength > 1
                && (fElementStack.peek().element.code == HTMLElements.SCRIPT))
                || elementsLength > 2
                && fElementStack.data[elementsLength - 2].element.code == HTMLElements.HEAD
                && fElementStack.peek().element.code != HTMLElements.TEMPLATE
                && !(fElementStack.peek().element.code == HTMLElements.NOSCRIPT
                        && isPossibleInHeadNoscript(elementCode))) {
            final Info info = fElementStack.pop();
            if (documentHandler_ != null) {
                callEndElement(info.qname, synthesizedAugs());
            }
        }

        switch (elementCode) {
            case HTMLElements.OPTION, HTMLElements.OPTGROUP:
                closeForOptionOrOptgroup(elementCode);
                break;
            case HTMLElements.RB, HTMLElements.RP, HTMLElements.RT, HTMLElements.RTC:
                if (fElementStack.isOpen(HTMLElements.RUBY)) {
                    // rp and rt are possible inside a rtc
                    closeImpliedEndTags(elementCode == HTMLElements.RP || elementCode == HTMLElements.RT
                                            ? HTMLElements.RTC : HTMLElements.UNKNOWN);
                }
                break;
            case HTMLElements.HR:
                if (isSelectInScope()) {
                    closeImpliedEndTags(HTMLElements.UNKNOWN);
                }
                break;
            default:
        }

        if (isTablePart(elementCode) && closeToTableContext(element)) {
            // everything up to the parent is closed
        }
        else if (element.closes_ != null && isAnyOpen(element.closes_)) {
            int length = fElementStack.length;
            // never look further down than MAX_CLOSE_SEARCH_DEPTH entries (DoS protection)
            final int stop = Math.max(0, length - fMaxCloseSearchDepth_);
            for (int i = length - 1; i >= stop; i--) {
                Info info = fElementStack.data[i];

                // html inside a foreignObject and the like never closes the elements around it
                if (info instanceof ForeignInfo) {
                    break;
                }

                // does it close the element we're looking at?
                if (element.closes(info.element.code)) {
                    if (fReportErrors) {
                        final String ename = elem.getRawname();
                        final String iname = info.qname.getRawname();
                        fErrorReporter.reportWarning("HTML2005", new Object[]{ename, iname});
                    }
                    for (int j = length - 1; j >= i; j--) {
                        info = fElementStack.pop();
                        if (j < fragmentContextStackSize_) {
                            fragmentContextStackSize_--;
                        }
                        if (documentHandler_ != null) {
                            // PATCH: Marc-André Morissette
                            callEndElement(info.qname, synthesizedAugs());
                        }
                    }
                    length = i;
                    continue;
                }

                // should we stop searching?
                if (info.element.code == HTMLElements.TEMPLATE
                        || isMarkerElement(info.element.code)
                        || info.element.isBlock() || element.isParent(info.element)) {
                    break;
                }
            }
        }

        // call handler
        fSeenRootElement = true;
        if (element.isEmpty() || fElementStack.length >= fMaxElementDepth_) {
            // elements beyond the maximum depth are reported as empty elements (like browsers
            // do, they do not nest any deeper): they are not pushed, the content goes to the
            // current parent and the end tag is handled like any other unmatched end tag
            if (attrs == null) {
                attrs = fEmptyXMLAttributes;
            }
            if (documentHandler_ != null) {
                documentHandler_.emptyElement(elem, attrs, augs);
            }
        }
        else {
            // Attributes are only needed later if this element may be re-opened:
            //  - formatting elements (reopenFormattingElements); <a> and <nobr> are formatting
            //    elements too, so they are covered and can be cloned by closeAndReopenThroughElement
            //  - any element pushed while an <a>/<nobr> is open (it may be closed and
            //    re-opened as an ancestor by closeAndReopenThroughElement)
            // Other inline elements (option, button, label, q, ...) are never re-opened.
            final boolean keepAttrs = element.isFormatting()
                    || fElementStack.isOpen(HTMLElements.A)
                    || fElementStack.isOpen(HTMLElements.NOBR);
            fElementStack.push(isForeignRoot(element)
                                ? new ForeignInfo(element, elem, keepAttrs ? attrs : null, false,
                                                    getRootNamespace(element))
                                : new Info(element, elem, keepAttrs ? attrs : null));

            if (attrs == null) {
                attrs = fEmptyXMLAttributes;
            }
            if (documentHandler_ != null) {
                callStartElement(elem, attrs, augs);
            }

            // only a real start tag, not an element the balancer synthesizes or re-opens
            fIgnoreNextLinefeed_ = !isForcedCreation
                    && (elementCode == HTMLElements.PRE
                            || elementCode == HTMLElements.LISTING
                            || elementCode == HTMLElements.TEXTAREA);
        }

        if (elementCode == HTMLElements.BODY) {
            lostText_.refeed(this);
        }
    }

    /**
     * Starts an element inside svg or math; there are no void, formatting or raw text
     * elements, no required parents and no implied end tags (HTML spec, "The rules for
     * parsing tokens in foreign content").
     */
    private void startForeignElement(final HTMLElements.Element element, final QName elem,
                    final XMLAttributes attrs, final Augmentations augs) {
        final XMLAttributes attributes = attrs == null ? fEmptyXMLAttributes : attrs;
        fForeignElement_ = true;

        final String namespace = getForeignNamespace(element);
        if (fForeignNamespaces_) {
            elem.setUri(namespace);
        }

        if (fElementStack.length >= fMaxElementDepth_) {
            if (documentHandler_ != null) {
                documentHandler_.emptyElement(elem, attributes, augs);
            }
            return;
        }

        // the attributes are needed if an open <a> or <nobr> around the svg gets re-opened
        final boolean keepAttrs = fElementStack.isOpen(HTMLElements.A) || fElementStack.isOpen(HTMLElements.NOBR);
        fElementStack.push(new ForeignInfo(element, elem, keepAttrs ? attributes : null,
                                                isIntegrationPoint(element, attributes), namespace));
        if (documentHandler_ != null) {
            callStartElement(elem, attributes, augs);
        }
    }

    /**
     * Checks whether a start tag creates a svg or MathML element now.
     *
     * @return true if the current element is a svg or MathML element, but no integration
     *         point (e.g. {@code foreignObject}); the content of these is html again
     */
    private boolean isInForeignContent() {
        if (fElementStack.length == 0) {
            return false;
        }
        return fElementStack.peek() instanceof ForeignInfo info && !info.integrationPoint_;
    }

    /** Checks for the elements that start svg or math; there is no element code for math. */
    private static boolean isForeignRoot(final HTMLElements.Element element) {
        return element.code == HTMLElements.SVG
                || (element.code == HTMLElements.UNKNOWN && "MATH".equals(element.name));
    }

    /** Returns the namespace of an element that starts svg or math. */
    private static String getRootNamespace(final HTMLElements.Element element) {
        return element.code == HTMLElements.SVG ? SVG_URI : MATHML_URI;
    }

    /**
     * Returns the namespace of a new element inside svg or math; this is the one of the current element, only a svg
     * is also possible inside of an annotation-xml.
     */
    private String getForeignNamespace(final HTMLElements.Element element) {
        final ForeignInfo parent = (ForeignInfo) fElementStack.peek();
        if (element.code == HTMLElements.SVG && "ANNOTATION-XML".equals(parent.element.name)) {
            return SVG_URI;
        }
        return parent.namespace_;
    }

    /**
     * Sets the namespace of a svg or math element, and of an html element (without a prefix) that has the one of the
     * svg or math around; the {@link NamespaceBinder} does not know that e.g. the content of a {@code foreignObject}
     * is html.
     */
    private static void setNamespace(final HTMLElements.Element element, final QName elem) {
        if (isForeignRoot(element)) {
            elem.setUri(getRootNamespace(element));
        }
        else if ((SVG_URI.equals(elem.getUri()) || MATHML_URI.equals(elem.getUri()))
                && (elem.getPrefix() == null || elem.getPrefix().isEmpty())) {
            elem.setUri(NamespaceBinder.XHTML_1_0_URI);
        }
    }

    /** Checks for the svg and MathML elements with html content. */
    private static boolean isIntegrationPoint(final HTMLElements.Element element, final XMLAttributes attrs) {
        switch (element.name) {
            case "FOREIGNOBJECT", "DESC", "TITLE", "MI", "MO", "MN", "MS", "MTEXT":
                return true;
            case "ANNOTATION-XML":
                final String encoding = attrs == null ? null : attrs.getValue("encoding");
                return "text/html".equalsIgnoreCase(encoding) || "application/xhtml+xml".equalsIgnoreCase(encoding);
            default:
                return false;
        }
    }

    /**
     * Checks for the html elements that are not possible inside svg or math and end it; these
     * are the elements with svg in the list of the elements to close, head, and font if it has
     * one of the html attributes.
     */
    private static boolean isForeignBreakout(final HTMLElements.Element element, final XMLAttributes attrs) {
        if (element.code == HTMLElements.FONT) {
            return attrs != null
                    && (attrs.getValue("color") != null
                            || attrs.getValue("face") != null
                            || attrs.getValue("size") != null);
        }
        return element.code == HTMLElements.HEAD || element.closes(HTMLElements.SVG);
    }

    /**
     * Forces an element start, taking care to set the information to allow startElement to "see" that's
     * the element has been forced.
     * @return <code>true</code> if creation could be done (TABLE's creation for instance can't be forced)
     */
    private boolean forceStartElementParentCreated(final QName elem, final XMLAttributes attrs,
                        final Augmentations augs) throws XNIException {
        forcedStartElement_ = true;
        startElement(elem, attrs, augs);

        return fElementStack.length > 0 && elem.equals(fElementStack.peek().qname);
    }

    /**
     * Forces an element start, taking care to set the information to allow startElement to "see" that's
     * the element has been forced.
     * @return <code>true</code> if creation could be done (TABLE's creation for instance can't be forced)
     */
    private void forceStartElement(final QName elem, final XMLAttributes attrs,
                        final Augmentations augs) throws XNIException {
        forcedStartElement_ = true;
        startElement(elem, attrs, augs);
    }

    private static QName createQName(final String tagName) {
        return new QName(null, tagName, tagName, NamespaceBinder.XHTML_1_0_URI);
    }

    /** Empty element. */
    @Override
    public void emptyElement(final QName element, final XMLAttributes attrs,
                    final Augmentations augs) throws XNIException {
        final int length = fElementStack.length;
        startElement(element, attrs, augs);
        if (fForeignElement_) {
            // elements inside svg or math can always be self-closed; too deeply nested ones are already
            if (fElementStack.length > length) {
                fElementStack.pop();
                if (documentHandler_ != null) {
                    callEndElement(element, augs);
                }
            }
            return;
        }
        // browsers ignore the slash for all html elements with content (<form .../>, <my-element/>)
        final HTMLElements.Element elem = getElement(element);
        if (elem.isEmpty()
                || (fAllowSelfclosingTags && elem.code != HTMLElements.IFRAME && elem.code != HTMLElements.SCRIPT)
                || (elem.code == HTMLElements.IFRAME && fAllowSelfclosingIframe)
                || (elem.code == HTMLElements.SCRIPT && fAllowSelfclosingScript)
                || isForeignRoot(elem)) {
            endElement(element, augs);
        }
    }

    /**
     * Generates a missing {@code <body>} (which creates missing {@code <head>} when needed).
     */
    private void forceStartBody() {
        final QName body = createQName(fNamesElems == NAMES_UPPERCASE ? "BODY" : "body");
        if (fReportErrors) {
            fErrorReporter.reportWarning("HTML2006", new Object[]{body.getLocalpart()});
        }
        forceStartElement(body, fEmptyXMLAttributes, synthesizedAugs());
    }

    /** Start CDATA section. */
    @Override
    public void startCDATA(final Augmentations augs) throws XNIException {
        fIgnoreNextLinefeed_ = false;
        fSeenAnything = true;

        consumeEarlyTextIfNeeded();
        reopenFormattingElements(null);

        // check for end of document
        if (fSeenRootElementEnd) {
            return;
        }

        // call handler
        if (documentHandler_ != null) {
            documentHandler_.startCDATA(augs);
        }

    }

    /** End CDATA section. */
    @Override
    public void endCDATA(final Augmentations augs) throws XNIException {

        // check for end of document
        if (fSeenRootElementEnd) {
            return;
        }

        // call handler
        if (documentHandler_ != null) {
            documentHandler_.endCDATA(augs);
        }

    }

    /** Characters. */
    @Override
    public void characters(final XMLString text, final Augmentations augs) throws XNIException {
        // a line feed directly after <pre>, <listing> or <textarea> is not part of the content
        if (fIgnoreNextLinefeed_) {
            fIgnoreNextLinefeed_ = false;
            if (text.length() > 0 && text.charAt(0) == '\n') {
                if (text.length() > 1) {
                    characters(new XMLString(text.toString().substring(1)), augs);
                }
                return;
            }
        }

        // check for end of document
        if (fSeenRootElementEnd || fSeenBodyElementEnd) {
            return;
        }

        if (fElementStack.length == 0 && !fDocumentFragment) {
            // character before first opening tag
            lostText_.add(text, augs);
            return;
        }

        if (fAfterEndTag_ != -1 && !fSeenFramesetElement && !HTMLScanner.isHtmlWhitespace(text)) {
            fAfterEndTag_ = -1;
        }

        if (fSeenFramesetElement
                && (fElementStack.length == 0 || fElementStack.peek().element.code != HTMLElements.NOFRAMES)) {
            whitespaceCharacters(text, augs);
            return;
        }

        if (isInColgroupFragment()) {
            whitespaceCharacters(text, augs);
            return;
        }

        // the field check first, it keeps this method small for the common case
        if (headEndEntry_ != null && holdBackAfterHeadWhitespace(text, augs)) {
            return;
        }

        reopenFormattingElements(null);

        if (!fDocumentFragment) {
            // handle bare characters
            if (!fSeenRootElement) {
                forceStartBody();
            }

            // isWhitespace() can be an expensive opertation because, if you have many
            // whitespace at the beginning of an string
            // therefore we like to call it at late as possible - this leads to a bit
            // strange code but it is worth the price
            int whitespace = -1;
            // </body>, </html> and a late </head> are buffered while the body is still open, the
            // whitespace after them belongs to the body
            if (fElementStack.length < 2 || (endElementsBuffer_.size() == 1 && !fSeenBodyElement)) {
                whitespace = HTMLScanner.isHtmlWhitespace(text) ? 1 : 0;
                if (whitespace == 1) {
                    // ignore spaces directly within <html>
                    return;
                }
            }

            // handle character content in head (or in a noscript inside the head)
            // NOTE: This frequently happens when the document looks like:
            //       <title>Title</title>
            //       And here's some text.
            if (text.length() > 0) {
                final Info info = fElementStack.peek();
                if (info.element.code == HTMLElements.HEAD || info.element.code == HTMLElements.HTML
                        || (fParseNoscriptContent_
                                && info.element.code == HTMLElements.NOSCRIPT && !fSeenBodyElement
                                && !fElementStack.isOpen(HTMLElements.TEMPLATE))) {
                    if (whitespace == 0) {
                        if (fReportErrors) {
                            final String hname = NAMES_UPPERCASE == fNamesElems ? "HEAD" : "head";
                            final String bname = NAMES_UPPERCASE == fNamesElems ? "BODY" : "body";
                            fErrorReporter.reportWarning("HTML2009", new Object[]{hname, bname});
                        }
                        forceStartBody();
                    }
                    else if (whitespace == -1 && !HTMLScanner.isHtmlWhitespace(text)) {
                        if (fReportErrors) {
                            final String hname = NAMES_UPPERCASE == fNamesElems ? "HEAD" : "head";
                            final String bname = NAMES_UPPERCASE == fNamesElems ? "BODY" : "body";
                            fErrorReporter.reportWarning("HTML2009", new Object[]{hname, bname});
                        }
                        forceStartBody();
                    }
                }
            }
        }

        fSeenCharacters = fSeenCharacters || text.length() > 0;

        // call handler
        if (documentHandler_ != null) {
            documentHandler_.characters(text, augs);
        }
    }

    /**
     * The HTML spec rules for an option or optgroup start tag (in body, with the customizable select
     * changes): with a select in scope the implied end tags are generated (for an option except
     * optgroup), otherwise only an option that is the current node is closed. Nothing deeper in the
     * stack is closed, e.g. not an option outside of the current select or below a div.
     *
     * @param elementCode {@link HTMLElements#OPTION} or {@link HTMLElements#OPTGROUP}
     */
    private void closeForOptionOrOptgroup(final short elementCode) {
        if (isSelectInScope()) {
            closeImpliedEndTags(elementCode == HTMLElements.OPTION
                                    ? HTMLElements.OPTGROUP : HTMLElements.UNKNOWN);
        }
        else if (fElementStack.length > 0 && fElementStack.peek().element.code == HTMLElements.OPTION) {
            popAndEnd();
        }
    }

    // only the whitespace of a text in or after a frameset and in a colgroup (fragment) is used
    private void whitespaceCharacters(final XMLString text, final Augmentations augs) {
        final XMLString whitespace = new XMLString();
        for (int i = 0; i < text.length(); i++) {
            if (HTMLScanner.isHtmlWhitespace(text.charAt(i))) {
                whitespace.append(text.charAt(i));
            }
        }
        if (whitespace.length() > 0 && documentHandler_ != null) {
            documentHandler_.characters(whitespace, augs);
        }
    }

    /**
     * Closes the current elements as long as their end tag is implied (HTML spec, "generate implied end tags").
     *
     * @param except the code of the element that stays open, {@link HTMLElements#UNKNOWN} for none
     */
    private void closeImpliedEndTags(final short except) {
        while (fElementStack.length > 0) {
            final short code = fElementStack.peek().element.code;
            if (code == except || !hasImpliedEndTag(code)) {
                break;
            }
            popAndEnd();
        }
    }

    /** Pops the current node and sends its (synthesized) end element. */
    private void popAndEnd() {
        if (fElementStack.length <= fragmentContextStackSize_) {
            fragmentContextStackSize_--;
        }
        final Info info = fElementStack.pop();
        if (documentHandler_ != null) {
            callEndElement(info.qname, synthesizedAugs());
        }
    }

    /**
     * Returns true if the stack has a select element in (default) scope (HTML spec); like the closes search, never
     * looks further down than {@code fMaxCloseSearchDepth_} entries.
     *
     * @return true if the stack has a select element in (default) scope (HTML spec); like the
     *         closes search, never looks further down than {@code fMaxCloseSearchDepth_} entries
     */
    private boolean isSelectInScope() {
        // O(1) for the common case: options outside of any select (e.g. datalist)
        if (!fElementStack.isOpen(HTMLElements.SELECT)) {
            return false;
        }
        final int stop = Math.max(0, fElementStack.length - fMaxCloseSearchDepth_);
        for (int i = fElementStack.length - 1; i >= stop; i--) {
            final short code = fElementStack.data[i].element.code;
            if (code == HTMLElements.SELECT) {
                return true;
            }
            switch (code) {
                case HTMLElements.APPLET, HTMLElements.CAPTION, HTMLElements.HTML, HTMLElements.TABLE,
                     HTMLElements.TD, HTMLElements.TH, HTMLElements.MARQUEE, HTMLElements.OBJECT,
                     HTMLElements.TEMPLATE:
                    return false;
                default:
            }
        }
        return false;
    }

    /**
     * Returns true for the elements closed by "generate implied end tags" (HTML spec).
     *
     * @return true for the elements closed by "generate implied end tags" (HTML spec)
     */
    private static boolean hasImpliedEndTag(final short code) {
        switch (code) {
            case HTMLElements.DD, HTMLElements.DT, HTMLElements.LI, HTMLElements.OPTGROUP,
                 HTMLElements.OPTION, HTMLElements.P, HTMLElements.RB, HTMLElements.RP,
                 HTMLElements.RT, HTMLElements.RTC:
                return true;
            default:
                return false;
        }
    }

    /**
     * Returns true if the last start tag created an element inside svg or math. The content of
     * these is never raw text, also not for {@code title}, {@code style} or {@code script}.
     *
     * @return true if the last start tag created an element inside svg or math
     */
    boolean isForeignElement() {
        return fForeignElement_;
    }

    /**
     * Returns true if the current element is a svg or MathML element (including the ones with html
     * content), the only place where html has CDATA sections.
     *
     * @return true if the current element is a svg or MathML element
     */
    boolean isCDATAAllowed() {
        return fElementStack.length > 0 && fElementStack.peek() instanceof ForeignInfo;
    }

    /** End element. */
    @Override
    public void endElement(final QName element, final Augmentations augs) throws XNIException {
        final boolean isForcedEndElement = forcedEndElement_;
        forcedEndElement_ = false;
        fIgnoreNextLinefeed_ = false;
        final boolean ignoreOutsideContent = fIgnoreOutsideContent || documentEnded_;

        // is there anything to do?
        if (fSeenRootElementEnd) {
            notifyDiscardedEndElement(element, augs);
            return;
        }

        // there is nothing to close; also </p> and </br> do not create an element
        if (isInColgroupFragment()) {
            notifyDiscardedEndElement(element, augs);
            return;
        }

        // get element information
        final HTMLElements.Element elem = getElement(element);
        final short elementCode = elem.code;

        if (fAfterEndTag_ != -1 && !isForcedEndElement && !fSeenFramesetElement
                && elementCode != HTMLElements.BODY && elementCode != HTMLElements.HTML) {
            fAfterEndTag_ = -1;
        }

        // text before the first tag starts the body; not for the buffered end tags and the </head>
        // that are sent when this body gets created
        if (!fSeenBodyElement && !isForcedEndElement && elementCode != HTMLElements.HEAD) {
            consumeEarlyTextIfNeeded();
        }

        if (reopenFormattingElements(elem)) {
            return;
        }

        // the form element pointer is reset by any </form> outside of a template (HTML spec)
        if (elementCode == HTMLElements.FORM && !fElementStack.isOpen(HTMLElements.TEMPLATE)) {
            fOpenedForm = false;
        }

        // if we consider outside content, just buffer </body> and </html> to consider them at the very end
        if (!ignoreOutsideContent
                && (elementCode == HTMLElements.BODY || elementCode == HTMLElements.HTML)) {
            final String rawname = element.getRawname();
            final Integer pending = discardedStartElements.get(rawname);
            if (pending != null) {
                if (pending == 1) {
                    discardedStartElements.remove(rawname);
                }
                else {
                    discardedStartElements.put(rawname, pending - 1);
                }
                return;
            }

            // only add to buffer if the elements was discarded before
            endElementsBuffer_.add(new ElementEntry(element, augs));
            if (!isForcedEndElement && fSeenRootElement && !fDocumentFragment
                    && (elementCode == HTMLElements.HTML || fSeenBodyElement)) {
                fAfterEndTag_ = elementCode;
            }
            return;
        }

        // accept only frame, frameset and noframes within frameset
        if (fSeenFramesetElement
                && elementCode != HTMLElements.FRAME
                && elementCode != HTMLElements.FRAMESET
                && elementCode != HTMLElements.NOFRAMES) {
            notifyDiscardedEndElement(element, augs);
            return;
        }

        // check for end of document
        if (elementCode == HTMLElements.BR) {
            forceStartElement(element, fEmptyXMLAttributes, synthesizedAugs());
            return;
        }
        else if (ignoreOutsideContent) {
            if (elementCode == HTMLElements.HTML) {
                fSeenRootElementEnd = true;
            }
            else if (elementCode == HTMLElements.BODY) {
                fSeenBodyElementEnd = true;
            }
            else if (fSeenBodyElementEnd) {
                notifyDiscardedEndElement(element, augs);
                return;
            }
        }
        else if (elementCode == HTMLElements.HEAD && !isForcedEndElement
                    && fElementStack.isOpen(HTMLElements.TEMPLATE)) {
            // </head> inside a template is ignored (HTML spec, "in template" insertion mode)
            notifyDiscardedEndElement(element, augs);
            return;
        }
        else if (elementCode == HTMLElements.HEAD && !isForcedEndElement) {
            // consume </head> first when <body> is reached to retrieve content lost between </head> and <body>
            final ElementEntry entry = new ElementEntry(element, augs);
            endElementsBuffer_.add(entry);
            if (endElementsBuffer_.size() == 1) {
                headEndEntry_ = entry;
            }
            return;
        }

        // empty element
        final int depth = getElementDepth(elem);

        // no matching tag found
        if (depth == -1) {
            if (elementCode == HTMLElements.TABLE && fragmentTableContext_ != HTMLElements.UNKNOWN) {
                // the table is not part of the fragment, only the open row group and row are closed
                final int outermostTablePart = findOutermostTablePart(true);
                if (outermostTablePart != -1) {
                    closeTo(outermostTablePart);
                }
            }

            if (elementCode == HTMLElements.P) {
                if (!fSeenBodyElement && !fDocumentFragment && !fElementStack.isOpen(HTMLElements.TEMPLATE)) {
                    // ignored in front of the body (HTML spec, all insertion modes up to "after head")
                    notifyDiscardedEndElement(element, augs);
                    return;
                }
                // A rejected synthesized start tag must not cause another retry.
                if (forceStartElementParentCreated(element, fEmptyXMLAttributes, synthesizedAugs())) {
                    endElement(element, augs);
                }
                else {
                    notifyDiscardedEndElement(element, augs);
                }
                return;
            }

            // Headings: if a heading end tag appears but there is no matching open tag,
            // close the nearest open heading (H1..H6).
            if (isHeading(elementCode)) {
                for (int i = fElementStack.length - 1; i >= fragmentContextStackSize_; i--) {
                    final Info info = fElementStack.data[i];
                    if (isHeading(info.element.code)) {
                        closeTopElements(element, fElementStack.length - i, augs);
                        return;
                    }
                }
            }

            if (!elem.isEmpty()) {
                notifyDiscardedEndElement(element, augs);
            }
            return;
        }

        // find unbalanced formatting elements
        if (depth > 1 && elem.isInline()) {
            final int size = fElementStack.length;
            fFormattingStack.length = 0;
            for (int i = 0; i < depth - 1; i++) {
                final Info info = fElementStack.data[size - i - 1];
                if (info.element.isFormatting()) {
                    // NOTE: I don't have to make a copy of the info because
                    //       it will just be popped off of the element stack
                    //       as soon as we close it, anyway.
                    fFormattingStack.push(info);
                }
            }
        }

        // close children up to appropriate element
        closeTopElements(element, depth, augs);
    }

    /**
     * Checks whether the top of the element stack is inside table structure ({@code tr}, {@code thead},
     * {@code tbody}, {@code tfoot} or {@code table}) <em>without</em> a table cell ({@code td},
     * {@code th}, {@code caption}) or a {@code template} in between. A {@code <table>} or {@code <form>} start tag is only
     * valid inside a cell, so in this case the caller closes the surrounding table or the form.
     * <p>
     * Answered by the O(1) open counters when none of the structure elements is open; otherwise the
     * stack is scanned from the top, limited to {@link #MAX_CONTEXT_SEARCH_DEPTH} entries.</p>
     *
     * @return {@code true} if table structure is reached before a table cell
     */
    private boolean isInTableStructureOutsideCell() {
        if (!(fElementStack.isOpen(HTMLElements.TR)
                || fElementStack.isOpen(HTMLElements.THEAD)
                || fElementStack.isOpen(HTMLElements.TBODY)
                || fElementStack.isOpen(HTMLElements.TFOOT)
                || fElementStack.isOpen(HTMLElements.TABLE))) {
            return false;
        }

        final Info[] data = fElementStack.data;
        final int top = fElementStack.length - 1;
        final int stop = Math.max(0, top - fMaxContextSearchDepth_ + 1);
        for (int i = top; i >= stop; i--) {
            final short code = data[i].element.code;
            if (code == HTMLElements.TD || code == HTMLElements.TH || code == HTMLElements.CAPTION
                    || code == HTMLElements.TEMPLATE) {
                return false;
            }
            if (code == HTMLElements.TR
                    || code == HTMLElements.THEAD
                    || code == HTMLElements.TBODY
                    || code == HTMLElements.TFOOT
                    || code == HTMLElements.TABLE) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether the context of the fragment is a colgroup, and no element of the fragment is open.
     *
     * @return true if only whitespace, comments, {@code col}, and {@code template} are possible here (HTML spec,
     *         "in column group" insertion mode)
     */
    private boolean isInColgroupFragment() {
        return fragmentTableContext_ == HTMLElements.COLGROUP
                && fElementStack.length == fragmentContextStackSize_;
    }

    /**
     * Checks for the start tags that are ignored because the element they have to close or the table they belong to
     * is not part of the fragment (HTML spec, the parse errors of the table insertion modes for the "fragment case").
     * Like in the spec, an open row or cell of the fragment is closed by the ignored start tag of a table part.
     *
     * @param elementCode the code of the element to start
     * @return true if the start tag has to be ignored
     */
    private boolean isIgnoredInTableFragment(final short elementCode) {
        if (isInColgroupFragment()) {
            return elementCode != HTMLElements.COL && elementCode != HTMLElements.TEMPLATE;
        }

        final boolean isTable = elementCode == HTMLElements.TABLE;
        switch (elementCode) {
            case HTMLElements.TABLE:
                break;
            case HTMLElements.CAPTION, HTMLElements.COL, HTMLElements.COLGROUP, HTMLElements.TBODY,
                 HTMLElements.TFOOT, HTMLElements.THEAD:
                if (fragmentTableContext_ == HTMLElements.TABLE) {
                    return false;
                }
                break;
            case HTMLElements.TR:
                if (fragmentTableContext_ != HTMLElements.TR) {
                    return false;
                }
                break;
            default:
                return false;
        }

        final int outermostTablePart = findOutermostTablePart(isTable);
        if (outermostTablePart == -1) {
            return false;
        }
        if (!isTable) {
            closeTo(outermostTablePart);
        }
        else if (fElementStack.peek().element.code == HTMLElements.COLGROUP) {
            popAndEnd();
        }
        return true;
    }

    /**
     * Searches the outermost row group, row, cell, caption, or colgroup of the fragment that is a part of the table
     * around the fragment.
     *
     * @param stopAtCell if true, the content of a cell or a caption is not a part of the table
     * @return the index in the element stack; the size of the stack if there is none, or -1 if the current element is
     *         not a part of the table around the fragment (e.g. inside of a nested table)
     */
    private int findOutermostTablePart(final boolean stopAtCell) {
        // never look further down than MAX_CLOSE_SEARCH_DEPTH entries (DoS protection)
        final int stop = fElementStack.length - fMaxCloseSearchDepth_;
        int outermost = fElementStack.length;
        for (int i = fElementStack.length - 1; i >= fragmentContextStackSize_; i--) {
            final short code = fElementStack.data[i].element.code;
            if (i < stop || code == HTMLElements.TABLE || code == HTMLElements.TEMPLATE) {
                return -1;
            }
            if (stopAtCell
                    && (code == HTMLElements.TD || code == HTMLElements.TH || code == HTMLElements.CAPTION)) {
                return -1;
            }
            if (isTablePart(code)) {
                outermost = i;
            }
        }
        return outermost;
    }

    /** Closes the element at the given index of the element stack and all elements inside of it. */
    private void closeTo(final int index) {
        while (fElementStack.length > index) {
            popAndEnd();
        }
    }

    /**
     * Checks whether a doctype switches to quirks mode (HTML spec, "The initial insertion mode").
     * The list of the public ids is shortened: all ids of the ancient vendors are in it.
     */
    private static boolean isQuirksDoctype(final String name, final String publicId, final String systemId) {
        if (!"html".equalsIgnoreCase(name)
                || "http://www.ibm.com/data/dtd/v11/ibmxhtml1-transitional.dtd".equalsIgnoreCase(systemId)) {
            return true;
        }
        if (publicId == null) {
            return false;
        }
        if ("html".equalsIgnoreCase(publicId) || "-/W3C/DTD HTML 4.0 Transitional/EN".equalsIgnoreCase(publicId)) {
            return true;
        }
        for (final String prefix : QUIRKS_PUBLIC_IDS) {
            if (publicId.regionMatches(true, 0, prefix, 0, prefix.length())) {
                return true;
            }
        }
        return systemId == null
                && (publicId.regionMatches(true, 0, "-//W3C//DTD HTML 4.01 Frameset//", 0, 32)
                        || publicId.regionMatches(true, 0, "-//W3C//DTD HTML 4.01 Transitional//", 0, 36));
    }

    private static boolean isTablePart(final short code) {
        switch (code) {
            case HTMLElements.CAPTION, HTMLElements.COLGROUP, HTMLElements.TBODY, HTMLElements.TD,
                 HTMLElements.TFOOT, HTMLElements.TH, HTMLElements.THEAD, HTMLElements.TR:
                return true;
            default:
                return false;
        }
    }

    /**
     * Closes everything above the parent of a table part: an open cell or caption with all
     * its content, but also misplaced content (HTML spec, "clear the stack back to a table
     * context / table body context / table row context").
     *
     * @param element the table part
     * @return {@code false} if there is no parent, nothing was closed in this case
     */
    private boolean closeToTableContext(final HTMLElements.Element element) {
        final int stop = Math.max(0, fElementStack.length - fMaxCloseSearchDepth_);
        for (int i = fElementStack.length - 1; i >= stop; i--) {
            final HTMLElements.Element open = fElementStack.data[i].element;
            if (element.isParent(open)) {
                while (fElementStack.length > i + 1) {
                    popAndEnd();
                }
                return true;
            }
            if (open.code == HTMLElements.TABLE || open.code == HTMLElements.TEMPLATE) {
                return false;
            }
        }
        return false;
    }

    // HTML spec, "in head noscript" insertion mode; everything else closes the noscript
    private static boolean isPossibleInHeadNoscript(final short code) {
        switch (code) {
            case HTMLElements.BASEFONT, HTMLElements.BGSOUND, HTMLElements.LINK, HTMLElements.META,
                 HTMLElements.NOFRAMES, HTMLElements.STYLE:
                return true;
            default:
                return false;
        }
    }

    private static boolean isHeading(final short code) {
        return HTMLElements.H1 <= code && code <= HTMLElements.H6;
    }

    /**
     * Pops and closes the top {@code depth} elements from {@link #fElementStack}, emitting warnings
     * and endElement events exactly like the old inline loop in {@link #endElement(QName, Augmentations)}.
     *
     * @param triggeringElement the end tag that caused this close (used for warnings and for deciding
     *                          which Augmentations are "real" vs synthesized)
     * @param depth how many stack entries to close (must be > 0)
     * @param augs augmentations from the triggering end tag
     */
    private void closeTopElements(final QName triggeringElement, final int depth, final Augmentations augs) {
        for (int i = 0; i < depth; i++) {
            final Info info = fElementStack.pop();

            if (fReportErrors && i < depth - 1) {
                final String ename = triggeringElement.getRawname();
                final String iname = info.qname.getRawname();
                fErrorReporter.reportWarning("HTML2007", new Object[]{ename, iname});
            }

            if (documentHandler_ != null) {
                addBodyIfNeeded(info.element.code);
                // PATCH: Marc-André Morissette
                callEndElement(info.qname, i < depth - 1 ? synthesizedAugs() : augs);
                sendAfterBodyContent(info.element.code);
            }
        }
    }

    /**
     * Checks for the elements that push a "marker" onto the list of active formatting
     * elements in the HTML5 parsing algorithm.
     * <p>
     * An {@code <a>}/{@code <nobr>} that was opened <em>before</em> one of
     * these elements is not reachable by an {@code <a>}/{@code <nobr>}
     * opened <em>inside</em> it, so {@link #findLastOpen(short)} stops
     * searching when it passes one of them. Example: in
     * {@code <a href="1">1<object><a href="2">2</a></object>} the second
     * anchor stays nested in the first one.</p>
     * <p>
     * Note: {@code OBJECT}, {@code APPLET} and {@code MARQUEE} were verified
     * against browsers. {@code TD}, {@code TH} and {@code CAPTION} follow the
     * specification, but their effect is mixed up with table foster parenting,
     * which this balancer does not implement.</p>
     *
     * @param code the element code to test (see {@link HTMLElements.Element#code})
     * @return {@code true} if the element acts as a marker for the
     *         {@code <a>}/{@code <nobr>} un-nesting logic
     */
    private static boolean isMarkerElement(final short code) {
        switch (code) {
            case HTMLElements.APPLET, HTMLElements.CAPTION, HTMLElements.MARQUEE, HTMLElements.OBJECT,
                 HTMLElements.TD, HTMLElements.TH:
                return true;
            default:
                return false;
        }
    }

    /**
     * Finds the topmost open element with the given code, limited to the
     * {@link #MAX_ADOPTION_DEPTH} topmost stack entries and bounded by
     * {@link #isMarkerElement(short) marker elements}.
     * <p>
     * The search runs from the top of the stack downwards and gives up
     * (returns {@code -1}) when</p>
     * <ul>
     * <li>no element with this code is open anywhere (answered in O(1) by the
     *     open counters, without touching the stack),</li>
     * <li>a marker element is passed before a match is found, or</li>
     * <li>{@code MAX_ADOPTION_DEPTH} entries were examined without a match.</li>
     * </ul>
     * Because of the window, the returned index {@code pos} always satisfies
     * {@code fElementStack.length - pos <= MAX_ADOPTION_DEPTH}.
     *
     * @param elementCode the code of the element to look for
     *        (e.g. {@link HTMLElements#A} or {@link HTMLElements#NOBR})
     * @return the index of the element in {@link #fElementStack}, or
     *         {@code -1} if it is not open, not reachable (marker) or too deep
     */
    private int findLastOpen(final short elementCode) {
        if (!fElementStack.isOpen(elementCode)) {
            return -1;
        }

        final Info[] data = fElementStack.data;
        final int top = fElementStack.length - 1;
        final int stop = Math.max(0, top - fMaxAdoptionDepth_ + 1);
        for (int i = top; i >= stop; i--) {
            final short code = data[i].element.code;
            if (code == elementCode) {
                return i;
            }
            if (isMarkerElement(code)) {
                return -1;
            }
        }
        return -1;
    }

    /**
     * Approximates the HTML5 "adoption agency" behavior that browsers apply
     * when a start tag for an element that must not be nested in itself
     * ({@code <a>}, {@code <nobr>}) arrives while one of the same type is
     * still open &ndash; even if other elements are open in between.
     * <p>
     * Example: {@code <a href="1">1<div><a href="2">2</a></div>} is turned
     * into</p>
     * <pre>
     * a[href=1] "1"
     * div
     *   a[href=1]        (empty clone)
     *   a[href=2] "2"
     * </pre>
     * instead of nesting the second anchor (and the div) inside the first one.
     * <p>
     * Procedure, with {@code popped[0]} being the element at {@code pos} and
     * {@code popped[1..n]} the elements above it (bottom to top):</p>
     * <ol>
     * <li>report the {@code HTML2008} warning (same key as for re-opened
     *     formatting elements),</li>
     * <li>close all elements from the top of the stack down to and including
     *     {@code popped[0]},</li>
     * <li>re-open {@code popped[1..n]}, outermost first, as empty elements
     *     carrying their original attributes,</li>
     * <li>only if there were such elements ({@code n > 0}): re-open an empty
     *     clone of {@code popped[0]} as their innermost child and close it
     *     immediately. With direct nesting ({@code <a>1<a>2</a>}) no clone is
     *     created, the new element just becomes a sibling.</li>
     * </ol>
     * The caller then pushes the new start tag as usual, so it ends up inside
     * the innermost re-opened element.
     * <p>
     * This relies on {@link Info#attributes} being retained for every element
     * pushed while an {@code <a>}/{@code <nobr>} is open.</p>
     * <p>
     * Limitations: this is the "single furthest block" case only. The full
     * algorithm (bookmark handling, one clone per intervening level, up to
     * eight outer iterations) is not implemented, e.g. for
     * {@code <a href="1">1<div><p><a href="2">2</a></p></div>} browsers also
     * leave an empty clone directly below the {@code div}, which is not
     * reproduced here.</p>
     *
     * @param pos index in {@link #fElementStack} of the still open
     *        {@code <a>}/{@code <nobr>} to un-nest, as returned by
     *        {@link #findLastOpen(short)} (must be {@code >= 0})
     */
    private void closeAndReopenThroughElement(final int pos) {
        final int count = fElementStack.length - pos;
        final Info[] popped = new Info[count];
        for (int i = 0; i < count; i++) {
            popped[i] = fElementStack.data[pos + i];
        }

        // first special (block level) element above the anchor, -1 if there is none
        int firstSpecial = -1;
        for (int i = 1; i < count; i++) {
            if (popped[i].element.isHtml5Special()) {
                firstSpecial = i;
                break;
            }
        }

        if (fReportErrors) {
            fErrorReporter.reportWarning("HTML2008", new Object[]{popped[0].qname.getRawname()});
        }

        // close everything from the top of the stack down through the element
        for (int i = count - 1; i >= 0; i--) {
            final Info info = fElementStack.pop();
            if (documentHandler_ != null) {
                callEndElement(info.qname, synthesizedAugs());
            }
        }

        // between the anchor and the first special element only formatting
        // elements are reconstructed, plain ones (span, label, ...) stay closed
        final int plainEnd = firstSpecial == -1 ? count : firstSpecial;
        for (int i = 1; i < plainEnd; i++) {
            if (popped[i].element.isFormatting()) {
                forceStartElement(popped[i].qname, popped[i].attributes, synthesizedAugs());
            }
        }

        if (firstSpecial != -1) {
            // the first special element and everything above it, outermost first
            for (int i = firstSpecial; i < count; i++) {
                forceStartElement(popped[i].qname, popped[i].attributes, synthesizedAugs());
            }

            // empty clone of the anchor as innermost child, closed right away:
            // this is the empty "<a href=...></a>" browsers leave behind
            forceStartElement(popped[0].qname, popped[0].attributes, synthesizedAugs());
            endElement(popped[0].qname, synthesizedAugs());
        }
    }

    /**
     * Re-opens the formatting elements that were closed implicitly (for example by a block
     * element), outermost first.
     *
     * @param element the element whose end tag is processed, may be null
     * @return true if the innermost formatting element to re-open is the given element itself;
     *         nothing is re-opened then
     */
    protected boolean reopenFormattingElements(final HTMLElements.Element element) {
        if (fFormattingStack.length == 0) {
            return false;
        }

        Info info = fFormattingStack.pop();
        XMLAttributes attributes = info.attributes;
        if (fReportErrors) {
            final String iname = info.qname.getRawname();
            fErrorReporter.reportWarning("HTML2008", new Object[]{iname});
        }

        if (element != null && info.element.code == element.code) {
            return true;
        }

        forceStartElement(info.qname, attributes, synthesizedAugs());

        while(fFormattingStack.length > 0) {
            info = fFormattingStack.pop();
            attributes = info.attributes;
            if (fReportErrors) {
                final String iname = info.qname.getRawname();
                fErrorReporter.reportWarning("HTML2008", new Object[]{iname});
            }

            forceStartElement(info.qname, attributes, synthesizedAugs());
        }
        return false;
    }

    /**
     * Returns the element information for an element name.
     *
     * @param elementName the element name
     * @return the element information, the unknown element for an unknown name
     */
    protected HTMLElements.Element getElement(final QName elementName) {
        String name = elementName.getRawname();
        if (fNamespaces && NamespaceBinder.XHTML_1_0_URI.equals(elementName.getUri())) {
            final int index = name.indexOf(':');
            if (index != -1) {
                name = name.substring(index + 1);
            }
        }
        return htmlConfiguration_.getHtmlElements().getElement(name);
    }

    /**
     * Calls startElement of the document handler.
     *
     * @param element the element
     * @param attrs the attributes
     * @param augs the augmentations
     * @throws XNIException thrown by the document handler
     */
    protected final void callStartElement(final QName element, final XMLAttributes attrs, final Augmentations augs)
        throws XNIException {
        documentHandler_.startElement(element, attrs, augs);
    }

    private void addBodyIfNeeded(final short element) {
        if (!fDocumentFragment && !fSeenFramesetElement && element == HTMLElements.HTML) {
            if (!fSeenHeadElement) {
                final QName head = createQName(fNamesElems == NAMES_UPPERCASE ? "HEAD" : "head");
                callStartElement(head, fEmptyXMLAttributes, synthesizedAugs());
                callEndElement(head, synthesizedAugs());
            }
            if (!fSeenBodyElement) {
                final QName body = createQName(fNamesElems == NAMES_UPPERCASE ? "BODY" : "body");
                callStartElement(body, fEmptyXMLAttributes, synthesizedAugs());
                callEndElement(body, synthesizedAugs());
            }
        }
    }

    /**
     * Calls endElement of the document handler.
     *
     * @param element the element
     * @param augs the augmentations
     * @throws XNIException thrown by the document handler
     */
    protected final void callEndElement(final QName element, final Augmentations augs)
        throws XNIException {
        documentHandler_.endElement(element, augs);
    }

    /**
     * Checks whether an open element limits the search for the start tag of an end tag
     * (HTML spec, "have a particular element in (button, table) scope").
     *
     * @param open the code of the open element
     * @param searched the code of the end tag
     * @param tableOrPart true if the end tag is a table or a table part
     * @return true if the end tag does not close anything outside of the open element
     */
    private static boolean isScopeLimit(final short open, final short searched, final boolean tableOrPart) {
        switch (open) {
            case HTMLElements.TABLE:
                return searched != HTMLElements.TABLE;
            case HTMLElements.TEMPLATE:
                return true;
            case HTMLElements.APPLET, HTMLElements.CAPTION, HTMLElements.MARQUEE, HTMLElements.OBJECT,
                 HTMLElements.SELECT, HTMLElements.TD, HTMLElements.TH:
                return !tableOrPart;
            case HTMLElements.BUTTON:
                return searched == HTMLElements.P;
            default:
                return false;
        }
    }

    /**
     * Returns the depth of the open tag associated with the specified element name or -1 if no matching
     * element is found.
     *
     * @return the depth of the open tag associated with the specified
     *      element name or -1 if no matching element is found.
     *
     * @param element The element.
     */
    protected final int getElementDepth(final HTMLElements.Element element) {
        final short elementCode = element.code;

        // fast path: this element type isn't open anywhere on the stack
        if (!fElementStack.isOpen(elementCode)) {
            return -1;
        }
        // the other fast path: the end tag for the current element
        if (elementCode != HTMLElements.UNKNOWN
                && fElementStack.length > fragmentContextStackSize_
                && fElementStack.peek().element.code == elementCode) {
            return 1;
        }

        final boolean bodyOrHtml = elementCode == HTMLElements.BODY || elementCode == HTMLElements.HTML;
        final boolean template = elementCode == HTMLElements.TEMPLATE;
        final boolean tableOrPart = elementCode == HTMLElements.TABLE || isTablePart(elementCode);
        final boolean formatting = element.isFormatting();
        // </dialog> works like </div>, but the element is not in the list of the special ones (HTML spec)
        final boolean special = element.isHtml5Special() || elementCode == HTMLElements.DIALOG;
        // html and body are unique and sit at the bottom of the stack, they have to stay reachable;
        // every other search is limited to MAX_CONTEXT_SEARCH_DEPTH entries (DoS protection)
        int lowest = fragmentContextStackSize_;
        if (elementCode != HTMLElements.HTML && elementCode != HTMLElements.BODY) {
            lowest = Math.max(lowest, fElementStack.length - fMaxContextSearchDepth_);
        }

        // true as long as only svg or MathML elements were visited
        boolean foreign = true;
        boolean integrationPoint = false;

        int depth = -1;
        for (int i = fElementStack.length - 1; i >= lowest; i--) {
            final Info info = fElementStack.data[i];
            final ForeignInfo foreignInfo = info instanceof ForeignInfo f ? f : null;
            foreign &= foreignInfo != null;
            // the end tag of an html element does not close a foreignObject and the like
            if (!foreign && !bodyOrHtml
                    && (integrationPoint || (foreignInfo != null && foreignInfo.integrationPoint_))) {
                return -1;
            }
            if (info.element.code == elementCode
                    && (elementCode != HTMLElements.UNKNOWN
                            || element.name.equals(info.element.name))) {
                depth = fElementStack.length - i;
                break;
            }
            if (foreignInfo != null) {
                integrationPoint |= foreignInfo.integrationPoint_;
                continue;
            }
            if (bodyOrHtml || template) {
                continue; // these close everything
            }
            if (formatting) {
                // the restructuring browsers do here is only possible for some elements
                if (!element.isContainer() && info.element.isBlock()) {
                    break;
                }
            }
            else if (!special && info.element.isHtml5Special()) {
                // e.g. </span> or an unknown end tag never closes a div or a p
                return -1;
            }
            if (isScopeLimit(info.element.code, elementCode, tableOrPart)) {
                return -1;
            }
            if (element.isParent(info.element)) {
                break;
            }
        }
        return depth;
    }

    /**
     * Checks whether at least one of the parents required by the given
     * element is currently open, honoring the element's bounds.
     * <p>
     * The check is done in tiers, cheapest first:</p>
     * <ol>
     * <li><b>No bounds</b> ({@code element.bounds == -1}, which is the case
     *     for all elements except the table row/cell family): answered by
     *     the O(1) open counters, the stack is not touched.</li>
     * <li><b>Bounds element not open</b>: it cannot cut the search off, so
     *     this is the same unbounded question as in tier 1.</li>
     * <li><b>Bounds open but no parent open</b>: the answer is {@code false},
     *     again without scanning.</li>
     * <li><b>Bounds and a parent open</b>: the order matters, so the stack is
     *     scanned from the top. {@code true} is returned if a parent is met
     *     before the bounds element, {@code false} if the bounds element is
     *     met first. At most {@link #MAX_PARENT_SEARCH_DEPTH} entries are
     *     examined; if neither is found in that window, {@code false} is
     *     returned.</li>
     * </ol>
     * Returning {@code false} makes the caller synthesize the preferred
     * parent (or discard the element if that parent cannot be created), so
     * hitting the depth limit degrades to bounded, well defined behavior
     * instead of an unbounded scan per start tag.
     * <p>
     * Example: for {@code <td>} (parent {@code TR}, bounds {@code TABLE}) in
     * {@code <table><tr><div>...<td>} the {@code TR} is found as long as it
     * is within the search window; in {@code <tr><table><td>} the inner
     * {@code TABLE} is hit first and no parent is found.</p>
     *
     * @param element the element whose parents should be looked up
     * @return {@code true} if a required parent is open (and reachable
     *         within the bounds and the search window), {@code false} if the
     *         element has no required parents or none was found
     */
    protected boolean hasOpenParent(final HTMLElements.Element element) {
        final HTMLElements.Element[] parents = element.parents_;
        if (parents == null || parents.length == 0) {
            return false;
        }

        final short bounds = element.bounds;

        // 1. hot path: no bounds
        if (bounds == -1) {
            return isAnyOpen(parents);
        }

        // 2. bounds element not on the stack -> cannot cut the search off
        if (!fElementStack.isOpen(bounds)) {
            return isAnyOpen(parents);
        }

        // 3. bounds open: only worth scanning if a parent is open at all
        if (!isAnyOpen(parents)) {
            return false;
        }

        // 4. ordered, depth-limited scan
        final Info[] data = fElementStack.data;
        final int top = fElementStack.length - 1;
        final int stop = Math.max(0, top - fMaxParentSearchDepth_ + 1);
        for (int i = top; i >= stop; i--) {
            final short code = data[i].element.code;
            if (code == bounds) {
                return false;
            }
            for (int j = 0; j < parents.length; j++) {
                if (code == parents[j].code) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Checks, using only the O(1) open counters, whether at least one of the
     * given elements is currently open anywhere on the element stack.
     * The position on the stack is not considered.
     *
     * @param elements the candidate elements (must not be {@code null})
     * @return {@code true} if any of them is open
     */
    private boolean isAnyOpen(final short[] elementCodes) {
        for (final short code : elementCodes) {
            if (fElementStack.isOpen(code)) {
                return true;
            }
        }
        return false;
    }

    private boolean isAnyOpen(final HTMLElements.Element[] elements) {
        for (int i = 0; i < elements.length; i++) {
            if (fElementStack.isOpen(elements[i].code)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns an augmentations object with a synthesized item added.
     *
     * @return the augmentations, or null if augmentations are not enabled
     */
    protected final Augmentations synthesizedAugs() {
        if (fAugmentations) {
            return SynthesizedItem.INSTANCE;
        }
        return null;
    }

    /**
     * Converts a names property value ("upper", "lower", anything else) to the
     * names constant (NAMES_UPPERCASE, NAMES_LOWERCASE or NAMES_NO_CHANGE).
     *
     * @param value the property value
     * @return the names constant
     */
    protected static short getNamesValue(final String value) {
        if ("lower".equals(value)) {
            return NAMES_LOWERCASE;
        }
        if ("upper".equals(value)) {
            return NAMES_UPPERCASE;
        }
        return NAMES_NO_CHANGE;
    }

    /**
     * Element info for each start element. This information is used when
     * closing unbalanced inline elements. For example:
     * <pre>
     * &lt;i&gt;unbalanced &lt;b&gt;HTML&lt;/i&gt; content&lt;/b&gt;
     * </pre>
     * <p>
     * It seems that it is a waste of processing and memory to copy the
     * attributes for every start element even if there are no unbalanced
     * inline elements in the document. However, if the attributes are
     * <em>not</em> saved, then important attributes such as style
     * information would be lost.</p>
     *
     * @author Andy Clark
     */
    public static class Info {

        /** The element. */
        public final HTMLElements.Element element;

        /** The element qualified name. */
        public final QName qname;

        /** The element attributes. */
        public XMLAttributes attributes;

        /**
         * Creates an element information object.
         * <p>
         * <strong>Note:</strong>
         * This constructor makes a copy of the element information.</p>
         *
         * @param element The HTML element definition.
         * @param qname   The element's qualified name (will be deep-copied).
         */
        public Info(final HTMLElements.Element element, final QName qname) {
            this(element, qname, null);
        }

        /**
         * Creates an element information object.
         * <p>
         * <strong>Note:</strong>
         * This constructor makes a deep copy of the qualified name and,
         * for inline elements, of the attributes so that formatting
         * elements can be re-opened with their original attributes.</p>
         *
         * @param element    The HTML element definition.
         * @param qname      The element's qualified name (will be deep-copied).
         * @param attributes The element attributes to copy, or {@code null} if
         *                   no attribute snapshot is needed.
         */
        public Info(final HTMLElements.Element element, final QName qname,
                final XMLAttributes attributes) {
            this.element = element;
            this.qname = new QName(qname);

            if (attributes != null) {
                final int length = attributes.getLength();
                if (length > 0) {
                    if (attributes instanceof XMLAttributesImpl impl) {
                        this.attributes = new XMLAttributesImpl(impl);
                        return;
                    }

                    final QName aqname = new QName();
                    final XMLAttributesImpl newattrs = new XMLAttributesImpl();
                    for (int i = 0; i < length; i++) {
                        attributes.getName(i, aqname);
                        newattrs.addAttribute(aqname, attributes.getType(i),
                                                attributes.getValue(i), attributes.isSpecified(i));
                    }
                    this.attributes = newattrs;
                }
            }
        }

        /**
         * Simple representation to make debugging easier.
         */
        @Override
        public String toString() {
            return super.toString() + qname;
        }
    }

    /** The information about svg, math and the elements inside of them. */
    private static final class ForeignInfo extends Info {

        /** True for elements with html content (e.g. foreignObject). */
        final boolean integrationPoint_;

        /** The namespace, independent of the feature. */
        final String namespace_;

        ForeignInfo(final HTMLElements.Element element, final QName qname,
                        final XMLAttributes attributes, final boolean integrationPoint, final String namespace) {
            super(element, qname, attributes);
            integrationPoint_ = integrationPoint;
            namespace_ = namespace;
        }
    }

    /** Unsynchronized stack of element information. */
    public static class InfoStack {

        /** The length of the stack. */
        public int length;

        /** The stack data. */
        public Info[] data;

        /**
         * Creates an empty stack.
         *
         * @param initialSize the initial capacity
         */
        public InfoStack(final int initialSize) {
            data = new Info[initialSize];
        }

        /**
         * Pushes element information onto the stack.
         *
         * @param info the element information
         */
        public void push(final Info info) {
            if (length == data.length) {
                final Info[] newarray = new Info[grownCapacity(length)];
                System.arraycopy(data, 0, newarray, 0, length);
                data = newarray;
            }
            data[length++] = info;
        }

        /**
         * Pops the top item off of the stack.
         *
         * @return the element information that was on top
         */
        public Info pop() {
            final Info info = data[--length];
            data[length] = null;
            return info;
        }

        // Simple representation to make debugging easier
        @Override
        public String toString() {
            final StringBuilder sb = new StringBuilder("InfoStack(");
            for (int i = length - 1; i >= 0; --i) {
                sb.append(data[i]);
                if (i != 0) {
                    sb.append(", ");
                }
            }
            sb.append(")");
            return sb.toString();
        }
    }

    /**
     * Calculates the capacity of a full element stack after growing.
     * <p>
     * A small fixed increment would copy the whole array on every resize, which
     * makes very deep documents quadratic. Pure doubling avoids that but can waste
     * up to half of a very large array. This uses doubling for small and medium
     * stacks and switches to large fixed steps once the stack is huge: the copy cost
     * stays negligible (a stack of 10 million entries needs about 40 resizes) while
     * the unused reserve never exceeds {@link #MAX_STACK_GROWTH} entries.</p>
     *
     * @param current the current (full) capacity
     * @return the new capacity, always greater than {@code current}
     * @throws OutOfMemoryError if the capacity would overflow an int
     */
    private static int grownCapacity(final int current) {
        final int increment = Math.max(10, Math.min(current, MAX_STACK_GROWTH));
        final int grown = current + increment;
        if (grown < 0) {
            throw new OutOfMemoryError("Required element stack size too large");
        }
        return grown;
    }

    /** Unsynchronized stack of element information. */
    public static class InfoStackWithOpenCounters {

        /** The length of the stack. */
        public int length;

        /** The stack data. */
        public Info[] data;

        /** Count of currently-open elements per element code; index = HTMLElements code. */
        private final int[] openCounters;

        /** The capacity the stack starts with and is shrunk back to. */
        private final int initialSize;

        /**
         * Creates an empty stack.
         *
         * @param initialSize the initial capacity, also the capacity {@link #clear()} shrinks back to
         */
        public InfoStackWithOpenCounters(final int initialSize) {
            this.initialSize = initialSize;
            data = new Info[initialSize];

            // hopefully noone will ever use more than 200 elements
            openCounters = new int[200];
        }

        /**
         * Pushes element information onto the stack.
         *
         * @param info the element information
         */
        public void push(final Info info) {
            if (length == data.length) {
                final Info[] newarray = new Info[grownCapacity(length)];
                System.arraycopy(data, 0, newarray, 0, length);
                data = newarray;
            }
            data[length++] = info;
            openCounters[info.element.code]++;
        }

        /**
         * Peeks at the top of the stack.
         *
         * @return the element information on top
         */
        public Info peek() {
            return data[length - 1];
        }

        /**
         * Pops the top item off of the stack.
         *
         * @return the element information that was on top
         */
        public Info pop() {
            final Info info = data[--length];
            data[length] = null;
            openCounters[info.element.code]--;
            return info;
        }

        /**
         * Returns true if at least one element with this code is currently open.
         *
         * @param elementCode the element code
         * @return true if at least one element with this code is currently open.
         */
        public boolean isOpen(final short elementCode) {
            return openCounters[elementCode] > 0;
        }

        /**
         * Resets the stack and releases all Info references so they can be GC'd.
         * An array that grew huge for one deep document is not kept for the parser's lifetime.
         */
        public void clear() {
            if (data.length > MAX_RETAINED_STACK_CAPACITY) {
                data = new Info[initialSize];
            }
            else {
                Arrays.fill(data, 0, length, null);
            }
            Arrays.fill(openCounters, 0);
            length = 0;
        }

        // Simple representation to make debugging easier
        @Override
        public String toString() {
            final StringBuilder sb = new StringBuilder("InfoStackWithOpenCounters(");
            for (int i = length - 1; i >= 0; --i) {
                sb.append(data[i]);
                if (i != 0) {
                    sb.append(", ");
                }
            }
            sb.append(")");
            return sb.toString();
        }
    }

    void setTagBalancingListener(final HTMLTagBalancingListener tagBalancingListener) {
        this.tagBalancingListener = tagBalancingListener;
    }

    /**
     * Notifies the tagBalancingListener (if any) of an ignored start element.
     */
    private void notifyDiscardedStartElement(final QName elem, final XMLAttributes attrs, final Augmentations augs) {
        if (tagBalancingListener != null) {
            tagBalancingListener.ignoredStartElement(elem, attrs, augs);
        }
        final short code = getElement(elem).code;
        if (code == HTMLElements.BODY || code == HTMLElements.HTML) {
            discardedStartElements.merge(elem.getRawname(), 1, Integer::sum);
        }
    }

    /**
     * Notifies the tagBalancingListener (if any) of an ignored end element.
     */
    private void notifyDiscardedEndElement(final QName element, final Augmentations augs) {
        if (tagBalancingListener != null) {
            tagBalancingListener.ignoredEndElement(element, augs);
        }
    }

    /**
     * Structure to hold information about an element placed in buffer to be consumed later.
     */
    static class ElementEntry {
        final QName name_;
        final Augmentations augs_;

        ElementEntry(final QName element, final Augmentations augs) {
            name_ = new QName(element);
            augs_ = augs == null ? null : augs.clone();
        }
    }

    /** Whitespace, a comment or a processing instruction held back while {@code </head>} is buffered. */
    private static final class AfterHeadEntry {
        final XMLString text_;
        final Augmentations augs_;
        final boolean comment_;
        final String target_;

        AfterHeadEntry(final XMLString text, final Augmentations augs, final boolean comment, final String target) {
            text_ = text.clone();
            augs_ = augs == null ? null : augs.clone();
            comment_ = comment;
            target_ = target;
        }
    }
}
