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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.util.Locale;

import org.htmlunit.cyberneko.HTMLElements.Element;
import org.htmlunit.cyberneko.io.PlaybackInputStream;
import org.htmlunit.cyberneko.util.FastNameSet;
import org.htmlunit.cyberneko.util.MiniStack;
import org.htmlunit.cyberneko.util.NameSymbolTable;
import org.htmlunit.cyberneko.util.SystemIdResolver;
import org.htmlunit.cyberneko.xerces.util.EncodingTranslator;
import org.htmlunit.cyberneko.xerces.util.NamespaceSupport;
import org.htmlunit.cyberneko.xerces.util.StandardEncodingTranslator;
import org.htmlunit.cyberneko.xerces.util.XMLAttributesImpl;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLDocumentHandler;
import org.htmlunit.cyberneko.xerces.xni.XMLLocator;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLConfigurationException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLDocumentSource;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLParserConfiguration;

/**
 * A simple HTML scanner. This scanner makes no attempt to balance tags or fix
 * other problems in the source document &mdash; it just scans what it can and
 * generates XNI document "events", ignoring errors of all kinds.
 * <p>
 * This component recognizes the following features:</p>
 * <ul>
 * <li>http://cyberneko.org/html/features/augmentations</li>
 * <li>http://cyberneko.org/html/features/report-errors</li>
 * <li>http://cyberneko.org/html/features/scanner/script/strip-cdata-delims</li>
 * <li>http://cyberneko.org/html/features/scanner/script/strip-comment-delims</li>
 * <li>http://cyberneko.org/html/features/scanner/style/strip-cdata-delims</li>
 * <li>http://cyberneko.org/html/features/scanner/style/strip-comment-delims</li>
 * <li>http://cyberneko.org/html/features/scanner/ignore-specified-charset</li>
 * <li>http://cyberneko.org/html/features/scanner/cdata-sections</li>
 * <li>http://cyberneko.org/html/features/scanner/cdata-early-closing</li>
 * <li>http://cyberneko.org/html/features/override-doctype</li>
 * <li>http://cyberneko.org/html/features/insert-doctype</li>
 * <li>http://cyberneko.org/html/features/parse-noscript-content</li>
 * <li>http://cyberneko.org/html/features/scanner/allow-selfclosing-iframe</li>
 * <li>http://cyberneko.org/html/features/scanner/allow-selfclosing-script</li>
 * <li>http://cyberneko.org/html/features/scanner/allow-selfclosing-tags</li>
 * <li>http://cyberneko.org/html/features/scanner/normalize-attrs</li>
 * <li>http://cyberneko.org/html/features/scanner/plain-attr-values</li>
 * </ul>
 * <p>
 * This component recognizes the following properties:</p>
 * <ul>
 * <li>http://cyberneko.org/html/properties/names/elems</li>
 * <li>http://cyberneko.org/html/properties/names/attrs</li>
 * <li>http://cyberneko.org/html/properties/default-encoding</li>
 * <li>http://cyberneko.org/html/properties/error-reporter</li>
 * <li>http://cyberneko.org/html/properties/encoding-translator</li>
 * <li>http://cyberneko.org/html/properties/doctype/pubid</li>
 * <li>http://cyberneko.org/html/properties/doctype/sysid</li>
 * <li>http://cyberneko.org/html/properties/reader-buffer-size</li>
 * <li>http://cyberneko.org/html/properties/max-playback-bytes</li>
 * </ul>
 *
 * @see HTMLElements
 *
 * @author Andy Clark
 * @author Marc Guillemot
 * @author Ahmed Ashour
 * @author Ronald Brill
 * @author Ren&eacute; Schwietzke
 */
public class HTMLScanner implements XMLDocumentSource, XMLLocator, HTMLComponent {

    // doctype info: HTML 4.01 strict

    /** HTML 4.01 strict public identifier ("-//W3C//DTD HTML 4.01//EN"). */
    public static final String HTML_4_01_STRICT_PUBID = "-//W3C//DTD HTML 4.01//EN";

    /**
     * HTML 4.01 strict system identifier ("http://www.w3.org/TR/html4/strict.dtd").
     */
    public static final String HTML_4_01_STRICT_SYSID = "http://www.w3.org/TR/html4/strict.dtd";

    // doctype info: HTML 4.01 loose

    /**
     * HTML 4.01 transitional public identifier ("-//W3C//DTD HTML 4.01
     * Transitional//EN").
     */
    public static final String HTML_4_01_TRANSITIONAL_PUBID = "-//W3C//DTD HTML 4.01 Transitional//EN";

    /**
     * HTML 4.01 transitional system identifier
     * ("http://www.w3.org/TR/html4/loose.dtd").
     */
    public static final String HTML_4_01_TRANSITIONAL_SYSID = "http://www.w3.org/TR/html4/loose.dtd";

    // doctype info: HTML 4.01 frameset

    /**
     * HTML 4.01 frameset public identifier ("-//W3C//DTD HTML 4.01 Frameset//EN").
     */
    public static final String HTML_4_01_FRAMESET_PUBID = "-//W3C//DTD HTML 4.01 Frameset//EN";

    /**
     * HTML 4.01 frameset system identifier
     * ("http://www.w3.org/TR/html4/frameset.dtd").
     */
    public static final String HTML_4_01_FRAMESET_SYSID = "http://www.w3.org/TR/html4/frameset.dtd";

    // features

    /** Include infoset augmentations. */
    public static final String AUGMENTATIONS = "http://cyberneko.org/html/features/augmentations";

    /** Report errors. */
    public static final String REPORT_ERRORS = "http://cyberneko.org/html/features/report-errors";

    /**
     * Strip HTML comment delimiters ("&lt;!&minus;&minus;" and
     * "&minus;&minus;&gt;") from SCRIPT tag contents.
     */
    public static final String SCRIPT_STRIP_COMMENT_DELIMS
                                    = "http://cyberneko.org/html/features/scanner/script/strip-comment-delims";

    /**
     * Strip XHTML CDATA delimiters ("&lt;![CDATA[" and "]]&gt;") from SCRIPT tag
     * contents.
     */
    public static final String SCRIPT_STRIP_CDATA_DELIMS
                                    = "http://cyberneko.org/html/features/scanner/script/strip-cdata-delims";

    /**
     * Strip HTML comment delimiters ("&lt;!&minus;&minus;" and
     * "&minus;&minus;&gt;") from STYLE tag contents.
     */
    public static final String STYLE_STRIP_COMMENT_DELIMS
                                    = "http://cyberneko.org/html/features/scanner/style/strip-comment-delims";

    /**
     * Strip XHTML CDATA delimiters ("&lt;![CDATA[" and "]]&gt;") from STYLE tag
     * contents.
     */
    public static final String STYLE_STRIP_CDATA_DELIMS
                                    = "http://cyberneko.org/html/features/scanner/style/strip-cdata-delims";

    /**
     * Ignore specified charset found in the &lt;meta equiv='Content-Type'
     * content='text/html;charset='&hellip;'&gt; tag or in the &lt;?xml &hellip;
     * encoding='&hellip;'&gt; processing instruction.
     */
    public static final String IGNORE_SPECIFIED_CHARSET
                                    = "http://cyberneko.org/html/features/scanner/ignore-specified-charset";

    /** Whether CDATA sections (&lt;![CDATA[...]]>) are treated as proper XML CDATA sections or as HTML comments. */
    public static final String CDATA_SECTIONS = "http://cyberneko.org/html/features/scanner/cdata-sections";

    /** '>' closes the cdata section (see html spec). */
    public static final String CDATA_EARLY_CLOSING = "http://cyberneko.org/html/features/scanner/cdata-early-closing";

    /** Override doctype declaration public and system identifiers. */
    public static final String OVERRIDE_DOCTYPE = "http://cyberneko.org/html/features/override-doctype";

    /** Insert document type declaration. */
    public static final String INSERT_DOCTYPE = "http://cyberneko.org/html/features/insert-doctype";

    /** Parse &lt;noscript&gt;...&lt;/noscript&gt; content. */
    public static final String PARSE_NOSCRIPT_CONTENT = "http://cyberneko.org/html/features/parse-noscript-content";

    /** Allows self closing &lt;iframe/&gt; tag. */
    public static final String ALLOW_SELFCLOSING_IFRAME
                                    = "http://cyberneko.org/html/features/scanner/allow-selfclosing-iframe";

    /** Allows self closing &lt;script/&gt; tag. */
    public static final String ALLOW_SELFCLOSING_SCRIPT
                                    = "http://cyberneko.org/html/features/scanner/allow-selfclosing-script";

    /** Allows self closing tags e.g. &lt;div/&gt; (XHTML) */
    public static final String ALLOW_SELFCLOSING_TAGS
                                    = "http://cyberneko.org/html/features/scanner/allow-selfclosing-tags";

    /** Normalize attribute values. */
    public static final String NORMALIZE_ATTRIBUTES = "http://cyberneko.org/html/features/scanner/normalize-attrs";

    /** Store the plain attribute values also. */
    public static final String PLAIN_ATTRIBUTE_VALUES = "http://cyberneko.org/html/features/scanner/plain-attr-values";

    /** Recognized features. */
    private static final String[] RECOGNIZED_FEATURES = {
        AUGMENTATIONS,
        REPORT_ERRORS,
        SCRIPT_STRIP_CDATA_DELIMS,
        SCRIPT_STRIP_COMMENT_DELIMS,
        STYLE_STRIP_CDATA_DELIMS,
        STYLE_STRIP_COMMENT_DELIMS,
        IGNORE_SPECIFIED_CHARSET,
        CDATA_SECTIONS,
        CDATA_EARLY_CLOSING,
        OVERRIDE_DOCTYPE,
        INSERT_DOCTYPE,
        NORMALIZE_ATTRIBUTES,
        PLAIN_ATTRIBUTE_VALUES,
        PARSE_NOSCRIPT_CONTENT,
        ALLOW_SELFCLOSING_IFRAME,
        ALLOW_SELFCLOSING_SCRIPT,
        ALLOW_SELFCLOSING_TAGS, };

    /** Recognized features defaults. */
    private static final Boolean[] RECOGNIZED_FEATURES_DEFAULTS = {
        null,
        null,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.TRUE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.TRUE,
        Boolean.FALSE,
        Boolean.FALSE,
        Boolean.FALSE, };

    // properties

    /** Modify HTML element names: { "upper", "lower", "default" }. */
    public static final String NAMES_ELEMS = "http://cyberneko.org/html/properties/names/elems";

    /** Modify HTML attribute names: { "upper", "lower", "default" }. */
    public static final String NAMES_ATTRS = "http://cyberneko.org/html/properties/names/attrs";

    /** Default encoding. */
    public static final String DEFAULT_ENCODING = "http://cyberneko.org/html/properties/default-encoding";

    /** Error reporter. */
    public static final String ERROR_REPORTER = "http://cyberneko.org/html/properties/error-reporter";

    /** Encoding translator. */
    public static final String ENCODING_TRANSLATOR = "http://cyberneko.org/html/properties/encoding-translator";

    /** Doctype declaration public identifier. */
    public static final String DOCTYPE_PUBID = "http://cyberneko.org/html/properties/doctype/pubid";

    /** Doctype declaration system identifier. */
    public static final String DOCTYPE_SYSID = "http://cyberneko.org/html/properties/doctype/sysid";

    /** Reader buffer size. */
    public static final String READER_BUFFER_SIZE = "http://cyberneko.org/html/properties/reader-buffer-size";

    /**
     * Name of the property holding the maximum number of bytes of a byte stream in which an
     * encoding declaration ({@code <meta charset>}, {@code http-equiv="content-type"}, XML
     * declaration) can still change the encoding. Integer, default
     * {@value org.htmlunit.cyberneko.io.PlaybackInputStream#DEFAULT_MAX_PLAYBACK_BYTES}.
     * <p>
     * A byte stream is recorded from its beginning, so the document can be decoded again from
     * the beginning when such a declaration changes the encoding. Like browsers, the scanner
     * honors a declaration only inside the head, so the recording stops when the head is over
     * (a {@code <body>} or body-level start tag, or text). This limit is a hard cap on top of
     * that and bounds the memory used for a very long head; once more bytes have been read, the
     * recording stops and a later declaration is ignored (reported as error HTML1018).
     * Use {@link Integer#MAX_VALUE} to remove the limit.</p>
     * <p>
     * Nothing is recorded if the encoding is certain: a BOM was found or the feature
     * {@link #IGNORE_SPECIFIED_CHARSET} is set.</p>
     * <p>
     * A char stream is never recorded: its characters are already decoded, so an encoding
     * declaration cannot change anything and the limit does not apply.</p>
     */
    public static final String MAX_PLAYBACK_BYTES = "http://cyberneko.org/html/properties/max-playback-bytes";

    /** Recognized properties. */
    private static final String[] RECOGNIZED_PROPERTIES = {
        NAMES_ELEMS,
        NAMES_ATTRS,
        DEFAULT_ENCODING,
        ERROR_REPORTER,
        ENCODING_TRANSLATOR,
        DOCTYPE_PUBID,
        DOCTYPE_SYSID,
        READER_BUFFER_SIZE,
        MAX_PLAYBACK_BYTES};

    /** Recognized properties defaults. */
    private static final Object[] RECOGNIZED_PROPERTIES_DEFAULTS = {
        null,
        null,
        "Windows-1252",
        null,
        StandardEncodingTranslator.INSTANCE,
        HTML_4_01_TRANSITIONAL_PUBID,
        HTML_4_01_TRANSITIONAL_SYSID,

        /* Default buffer size, 10 cache lines minus overhead
         * A smaller buffer creates less cache misses compared
         * to 2048 bytes or more.
         * Xerces org: (10 * 64) - 24
         */
        (10 * 64) - 24,
        PlaybackInputStream.DEFAULT_MAX_PLAYBACK_BYTES};

    // states

    /** State: content. */
    protected static final short STATE_CONTENT = 0;

    /** State: markup bracket. */
    protected static final short STATE_MARKUP_BRACKET = 1;

    /** State: start document. */
    protected static final short STATE_START_DOCUMENT = 10;

    /** State: end document. */
    protected static final short STATE_END_DOCUMENT = 11;

    // modify HTML names

    /** Don't modify HTML names. */
    protected static final short NAMES_NO_CHANGE = 0;

    /** Uppercase HTML names. */
    protected static final short NAMES_UPPERCASE = 1;

    /** Lowercase HTML names. */
    protected static final short NAMES_LOWERCASE = 2;

    // return codes of the scanXxx() helper methods (scanDoctype, scanLiteral, scanComment,
    // scanCDATA, scanPI, scanStartElement, scanAttribute, ...); the results of
    // Scanner.scan(boolean) are Scanner.MORE and Scanner.DONE

    /** Marker: the markup scanned is no start tag (no result of scanStartElement). */
    private static final int NO_START_TAG = -1;

    /** Scan result: the construct was scanned completely. */
    private static final int SCAN_OK = 0;

    /** Scan result: the end of the input was reached while scanning the construct. */
    private static final int SCAN_EOF = 1;

    /**
     * Scan result: there was nothing to scan; no quoted literal (scanLiteral), no
     * element name (scanStartElement), the tag ends here (scanAttribute).
     */
    private static final int SCAN_NONE = 2;

    // debugging

    /** Set to true to debug changes in the scanner. */
    private static final boolean DEBUG_SCANNER = false;

    /** Set to true to debug changes in the scanner state. */
    private static final boolean DEBUG_SCANNER_STATE = false;

    /** Set to true to debug the buffer. */
    private static final boolean DEBUG_BUFFER = false;

    /** Set to true to debug character encoding handling. */
    private static final boolean DEBUG_CHARSET = false;

    /** Set to true to debug callbacks. */
    protected static final boolean DEBUG_CALLBACKS = false;

    // features

    /** Augmentations. */
    private boolean fAugmentations_;

    /** Report errors. */
    boolean fReportErrors_;

    /** Strip CDATA delimiters from SCRIPT tags. */
    boolean fScriptStripCDATADelims_;

    /** Strip comment delimiters from SCRIPT tags. */
    boolean fScriptStripCommentDelims_;

    /** Strip CDATA delimiters from STYLE tags. */
    boolean fStyleStripCDATADelims_;

    /** Strip comment delimiters from STYLE tags. */
    boolean fStyleStripCommentDelims_;

    /** Ignore specified character set. */
    boolean fIgnoreSpecifiedCharset_;

    /** CDATA sections. */
    boolean fCDATASections_;

    /** CDATA early closing. */
    boolean fCDATAEarlyClosing_;

    /** Override doctype declaration public and system identifiers. */
    private boolean fOverrideDoctype_;

    /** Insert document type declaration. */
    boolean fInsertDoctype_;

    /** Normalize attribute values. */
    boolean fNormalizeAttributes_;

    /** Store the plain attribute values also. */
    boolean fPlainAttributeValues_;

    /** Parse noscript content. */
    boolean fParseNoScriptContent_;

    /** Allows self closing iframe tags. */
    boolean fAllowSelfclosingIframe_;

    /** Allows self closing script tags. */
    boolean fAllowSelfclosingScript_;

    /** Allows self closing tags. */
    boolean fAllowSelfclosingTags_;

    // properties

    /** Modify HTML element names. */
    protected short fNamesElems;

    /** Modify HTML attribute names. */
    protected short fNamesAttrs;

    /** Default encoding. */
    protected String fDefaultIANAEncoding;

    /** Error reporter. */
    protected HTMLErrorReporter fErrorReporter;

    /** Encoding translator. */
    protected EncodingTranslator fEncodingTranslator;

    /** Doctype declaration public identifier. */
    protected String fDoctypePubid;

    /** Doctype declaration system identifier. */
    protected String fDoctypeSysid;

    private int fReaderBufferSize;

    /** The maximum number of bytes recorded for a playback after an encoding change. */
    private int fMaxPlaybackBytes_;

    // boundary locator information

    /** Beginning line number. */
    protected int fBeginLineNumber;

    /** Beginning column number. */
    protected int fBeginColumnNumber;

    /** Beginning character offset in the file. */
    protected int fBeginCharacterOffset;

    // state

    /** The playback byte stream. */
    protected PlaybackInputStream fByteStream;

    /** Current entity. */
    protected CurrentEntity fCurrentEntity;

    /** The current entity stack. */
    protected final MiniStack<CurrentEntity> fCurrentEntityStack = new MiniStack<>();

    /** The current scanner. */
    protected Scanner fScanner;

    /** The incremental evaluation in progress (if any). */
    private IncrementalEvaluation fIncrementalEvaluation_;

    /**
     * The number of evaluations in progress ({@link #evaluateInputSource(XMLInputSource)}
     * and {@link IncrementalEvaluation#evaluate(String)}); the end of their content is not
     * the end of the document.
     */
    private int fEvaluationDepth_;

    /** The current scanner state. */
    protected short fScannerState;

    /** The document handler. */
    protected XMLDocumentHandler fDocumentHandler;

    /** Auto-detected IANA encoding. */
    protected String fIANAEncoding;

    /** Auto-detected Java encoding. */
    protected String fJavaEncoding;

    /** Element count. */
    protected int fElementCount;

    /** Element depth. */
    protected int fElementDepth;

    /** if not empty this is the name of the tag, that requires the special scanner. */
    private String fFragmentSpecialScannerTag_;

    /**
     * True if the startDocument event still has to be sent before the first scan; used for fragments with
     * a raw text context (script, style, title, textarea, ...) where the content scanner is not used.
     */
    private boolean fStartDocumentPending_;

    /**
     * True while a fragment with a raw text context is parsed. No end tag is appropriate then
     * (no start tag was seen), so the whole input is text, as in browsers.
     */
    private boolean fFragmentRawText_;

    // scanners

    /** Content scanner. */
    protected Scanner fContentScanner = new ContentScanner();

    /**
     * Special scanner used for elements whose content needs to be scanned as plain
     * text, ignoring markup such as elements and entity references. (&lt;TITLE&gt;,
     * &lt;STYLE&gt;, &lt;TEXTAREA&gt; and &lt;XMP&gt;).
     */
    protected final SpecialScanner fSpecialScanner = new SpecialScanner();

    /** Special scanner used script tags. */
    protected final ScriptScanner fScriptScanner = new ScriptScanner();

    /** Special scanner used for plaintext content. */
    protected final PlainTextScanner fPlainTextScanner = new PlainTextScanner();

    // temp vars

    /** String buffer. */
    protected final XMLString fStringBuffer = new XMLString();

    /** String buffer used when resolving entity refs. */
    final XMLString fStringBufferEntityRef = new XMLString();
    final XMLString fStringBufferPlainAttribValue = new XMLString();

    final XMLString fScanUntilEndTag = new XMLString();

    final XMLString fScanComment = new XMLString();

    private final XMLString fScanLiteral = new XMLString();
    private final XMLString fNextContent = new XMLString(10);

    /**
     * Reusable single-element boolean array used as an out-parameter.
     * <p>
     * Performance optimization: This array is reused across method calls to avoid
     * allocating a new single-element array on every invocation of methods like
     * {@code scanStartElement} and {@code scanAttribute}. The array is reset before
     * each use to ensure correctness.</p>
     * <p>
     * Thread safety: Safe because scanner instances are single-threaded.</p>
     */
    final boolean[] fSingleBoolean = {false};

    /** Reusable parser for numeric character references (&#x...; and &#...;). */
    private final HTMLUnicodeEntitiesParser fUnicodeEntitiesParser = new HTMLUnicodeEntitiesParser();

    /** Reusable symbol table for element/attribute names and short attribute values. */
    private final NameSymbolTable fSymbolTable_ = new NameSymbolTable();

    /** Reusable namespace context passed to startDocument(). */
    private final NamespaceSupport fNamespaceSupport_ = new NamespaceSupport();

    /** Maximum buffer capacity retained across parses in cleanup(). */
    private static final int MAX_RETAINED_BUFFER_CAPACITY = 8192;

    /** Reusable character buffer for the main CurrentEntity across parses. */
    private char[] fReusableBuffer_;

    /** Reusable byte buffer for top-level FastCharsetReaders across parses. */
    private byte[] fDecodeBuffer_;

    private byte[] acquireDecodeBuffer(final boolean topLevel) {
        if (!topLevel) {
            return new byte[1024];
        }
        byte[] buf = fDecodeBuffer_;
        if (buf == null) {
            buf = new byte[FastCharsetReaders.DEFAULT_BYTE_BUFFER_SIZE];
            fDecodeBuffer_ = buf;
        }
        return buf;
    }

    final HTMLConfiguration htmlConfiguration_;

    /**
     * Our location item, to be reused because {@link Augmentations}
     * says so, so let's save on memory.
     */
    private final LocationItem fLocationItem = new LocationItem();

    /**
     * Creates a new HTMLScanner with the given configuration.
     *
     * @param htmlConfiguration the configuration to use
     */
    HTMLScanner(final HTMLConfiguration htmlConfiguration) {
        htmlConfiguration_ = htmlConfiguration;
    }

    /**
     * Pushes an input source onto the current entity stack. This enables the
     * scanner to transparently scan new content (e.g. the output written by an
     * embedded script). At the end of the current entity, the scanner returns where
     * it left off at the time this entity source was pushed.
     *
     * @param inputSource The new input source to start scanning.
     * @see #evaluateInputSource(XMLInputSource)
     */
    public void pushInputSource(final XMLInputSource inputSource) {
        final Reader reader = getReader(inputSource);

        fCurrentEntityStack.push(fCurrentEntity);
        final String encoding = inputSource.getEncoding();
        final String publicId = inputSource.getPublicId();
        final String baseSystemId = inputSource.getBaseSystemId();
        final String literalSystemId = inputSource.getSystemId();
        final String systemId = SystemIdResolver.expandSystemId(literalSystemId, baseSystemId);
        fCurrentEntity = new CurrentEntity(reader, fReaderBufferSize, encoding,
                                    publicId, baseSystemId, literalSystemId, systemId);
    }

    private Reader getReader(final XMLInputSource inputSource) {
        final Reader reader = inputSource.getCharacterStream();
        if (reader == null) {
            try {
                if (StandardEncodingTranslator.REPLACEMENT.equalsIgnoreCase(fJavaEncoding)) {
                    return new StringReader("\uFFFD");
                }
                final InputStream byteStream = inputSource.getByteStream();
                final Reader fastReader = FastCharsetReaders.tryCreate(
                        byteStream, fJavaEncoding, acquireDecodeBuffer(false));
                if (fastReader != null) {
                    return fastReader;
                }
                return new InputStreamReader(byteStream, fJavaEncoding);
            }
            catch (final UnsupportedEncodingException e) {
                // should not happen as this encoding is already used to parse the "main" source
            }
        }
        return reader;
    }

    /**
     * Immediately evaluates an input source and add the new content (e.g. the
     * output written by an embedded script).
     *
     * @param inputSource The new input source to start evaluating.
     * @see #pushInputSource(XMLInputSource)
     */
    public void evaluateInputSource(final XMLInputSource inputSource) {
        final Scanner previousScanner = fScanner;
        final short previousScannerState = fScannerState;
        final CurrentEntity previousEntity = fCurrentEntity;
        final Reader reader = getReader(inputSource);

        final String encoding = inputSource.getEncoding();
        final String publicId = inputSource.getPublicId();
        final String baseSystemId = inputSource.getBaseSystemId();
        final String literalSystemId = inputSource.getSystemId();
        final String systemId = SystemIdResolver.expandSystemId(literalSystemId, baseSystemId);
        fCurrentEntity = new CurrentEntity(reader, fReaderBufferSize, encoding,
                                            publicId, baseSystemId, literalSystemId, systemId);
        setScanner(fContentScanner);
        setScannerState(STATE_CONTENT);
        fEvaluationDepth_++;
        try {
            int scan;
            do {
                scan = fScanner.scan(false);
            }
            while (Scanner.MORE == scan);
        }
        catch (final IOException e) {
            // ignore
        }
        finally {
            fEvaluationDepth_--;
        }

        // preserve the plaintext scanning process
        setScanner(fScanner == fPlainTextScanner ? fPlainTextScanner : previousScanner);
        setScannerState(previousScannerState);
        fCurrentEntity = previousEntity;
    }

    /**
     * Starts an incremental evaluation of content inserted while the document is parsed
     * (e.g. the output written by an embedded script using document.write()).
     * <p>
     * In contrast to {@link #evaluateInputSource(XMLInputSource)} the content
     * passed to {@link IncrementalEvaluation#evaluate(String)} may end in the middle of markup
     * (e.g. <code>&lt;a href='</code>) or inside the content of a raw text element
     * (e.g. <code>&lt;script&gt;</code>, <code>&lt;style&gt;</code>, <code>&lt;textarea&gt;</code>).
     * The incomplete rest is kept and tokenized together with the content of the next call.
     * </p>
     *
     * @param systemId the system id used for the evaluated content
     * @return the evaluation
     */
    public IncrementalEvaluation startIncrementalEvaluation(final String systemId) {
        return new IncrementalEvaluation(systemId);
    }

    /**
     * Starts the document of a script-created parser (document.open()); has to be called after
     * {@link #setInputSource(XMLInputSource)} with an empty input source. The content is passed to
     * {@link IncrementalEvaluation#evaluate(String)} of the returned evaluation; to end the document
     * call {@link IncrementalEvaluation#finish()} and scan the document (e.g. using
     * {@link HTMLConfiguration#closeScriptCreatedParser(IncrementalEvaluation)}).
     *
     * @param systemId the system id used for the evaluated content
     * @return the evaluation
     */
    public IncrementalEvaluation startScriptCreatedDocument(final String systemId) {
        if (fScannerState == STATE_START_DOCUMENT) {
            startDocument();
            setScannerState(STATE_CONTENT);
        }
        return new IncrementalEvaluation(systemId);
    }

    /**
     * Thrown by the reader of an {@link IncrementalEvaluation} if the end of the available
     * content is reached in the middle of a token.
     */
    static final class IncompleteInputException extends IOException {
        static final IncompleteInputException INSTANCE = new IncompleteInputException();

        private IncompleteInputException() {
            super("incomplete input", null);
            setStackTrace(new StackTraceElement[0]);
        }

        @Override
        public synchronized Throwable fillInStackTrace() {
            return this;
        }
    }

    /**
     * Reader used for an {@link IncrementalEvaluation}; signals the end of the available
     * content with an {@link IncompleteInputException} while a token is scanned.
     */
    private static final class IncrementalReader extends Reader {
        private final String content_;
        private int position_;
        private boolean throwAtEnd_;

        IncrementalReader(final String content) {
            content_ = content;
        }

        @Override
        public int read(final char[] cbuf, final int off, final int len) throws IOException {
            if (position_ >= content_.length()) {
                if (throwAtEnd_) {
                    throw IncompleteInputException.INSTANCE;
                }
                return -1;
            }
            final int count = Math.min(len, content_.length() - position_);
            content_.getChars(position_, position_ + count, cbuf, off);
            position_ += count;
            return count;
        }

        @Override
        public void close() {
            // nothing to do
        }
    }

    /**
     * The state of an incremental evaluation started by {@link HTMLScanner#startIncrementalEvaluation(String)}.
     */
    public final class IncrementalEvaluation {
        private final String systemId_;

        /** The content not tokenized so far (incomplete markup or raw text). */
        private String unprocessed_ = "";

        /** The scanner to continue with (raw text elements); {@code null} for the content scanner. */
        private Scanner resumeScanner_;
        private short resumeScannerState_ = STATE_CONTENT;

        private IncrementalReader reader_;
        private int tokenStart_;
        private Scanner tokenScanner_;
        private short tokenScannerState_;

        IncrementalEvaluation(final String systemId) {
            systemId_ = systemId;
        }

        /**
         * Tokenizes the given content (together with the incomplete rest of the previous calls)
         * as far as possible; all complete tokens are processed immediately.
         *
         * @param content the content to evaluate
         */
        public void evaluate(final String content) {
            final String text = unprocessed_ + content;
            unprocessed_ = "";

            final Scanner previousScanner = fScanner;
            final short previousScannerState = fScannerState;
            final CurrentEntity previousEntity = fCurrentEntity;
            final IncrementalEvaluation previousEvaluation = fIncrementalEvaluation_;

            reader_ = new IncrementalReader(text);
            final String encoding = previousEntity == null ? null : previousEntity.encoding_;
            fCurrentEntity = new CurrentEntity(reader_, fReaderBufferSize, encoding,
                                                null, null, systemId_, systemId_);
            setScanner(resumeScanner_ == null ? fContentScanner : resumeScanner_);
            setScannerState(resumeScannerState_);
            resumeScanner_ = null;
            resumeScannerState_ = STATE_CONTENT;
            fIncrementalEvaluation_ = this;
            fEvaluationDepth_++;
            try {
                int scan;
                do {
                    scan = fScanner.scan(false);
                }
                while (Scanner.MORE == scan);
            }
            catch (final IncompleteInputException e) {
                // the end of the available content was reached in the middle of a token
                unprocessed_ = text.substring(tokenStart_);
                resumeScanner_ = tokenScanner_ == fContentScanner ? null : tokenScanner_;
                resumeScannerState_ = tokenScannerState_;
            }
            catch (final IOException e) {
                // ignore
            }
            finally {
                fEvaluationDepth_--;
                reader_ = null;
                fIncrementalEvaluation_ = previousEvaluation;

                // preserve the plaintext scanning process
                setScanner(fScanner == fPlainTextScanner ? fPlainTextScanner : previousScanner);
                setScannerState(previousScannerState);
                fCurrentEntity = previousEntity;
            }
        }

        /**
         * Returns the content not tokenized so far (incomplete markup at the end or the content of a raw text
         * element without end tag).
         * @return the content not tokenized so far
         */
        public String getUnprocessed() {
            return unprocessed_;
        }

        /**
         * Returns {@code true} if the evaluated content ends inside a raw text element
         * (e.g. <code>&lt;script&gt;</code>, <code>&lt;style&gt;</code>, <code>&lt;textarea&gt;</code>).
         * @return {@code true} if the evaluated content ends inside a raw text element
         */
        public boolean isInsideRawText() {
            return resumeScanner_ != null;
        }

        /**
         * Hands over the incomplete rest to the scanner of the document; the scanner continues with this
         * content followed by the content of the document (the 'insertion point' is gone).
         */
        public void finish() {
            if (resumeScanner_ != null) {
                setScanner(resumeScanner_);
                setScannerState(resumeScannerState_);
                resumeScanner_ = null;
                resumeScannerState_ = STATE_CONTENT;
            }
            if (!unprocessed_.isEmpty()) {
                // the incomplete token continues with the following content
                fCurrentEntity.insert(unprocessed_);
                unprocessed_ = "";
            }
        }

        /**
         * Marks the start of a token, the end of the available content is signaled by
         * an exception until {@link #tokenEnd()} is called.
         * @param tokenStart the start of the token as character offset in the current entity
         */
        void tokenStart(final int tokenStart) {
            tokenStart_ = tokenStart;
            tokenScanner_ = fScanner;
            tokenScannerState_ = fScanner == fContentScanner ? STATE_CONTENT : fScannerState;
            if (fScanner instanceof SpecialScanner) {
                tokenScannerState_ = STATE_CONTENT;
            }
            reader_.throwAtEnd_ = true;
        }

        /**
         * Marks the end of a token.
         */
        void tokenEnd() {
            reader_.throwAtEnd_ = false;
        }
    }

    /**
     * Called before a token (markup or script content) is scanned.
     * @param consumed the number of already consumed characters of the token
     */
    void tokenStart(final int consumed) {
        final IncrementalEvaluation evaluation = fIncrementalEvaluation_;
        if (evaluation != null && evaluation.reader_ != null
                && fCurrentEntity != null && fCurrentEntity.reader_ == evaluation.reader_) {
            evaluation.tokenStart(fCurrentEntity.getCharacterOffset() - consumed);
        }
    }

    /**
     * Called after a token (markup or script content) was scanned.
     */
    void tokenEnd() {
        final IncrementalEvaluation evaluation = fIncrementalEvaluation_;
        if (evaluation != null && evaluation.reader_ != null) {
            evaluation.tokenEnd();
        }
    }

    /**
     * Returns {@code true} if the current entity is the content of an incremental evaluation.
     */
    boolean isIncrementalEntity() {
        final IncrementalEvaluation evaluation = fIncrementalEvaluation_;
        return evaluation != null && evaluation.reader_ != null
                && fCurrentEntity != null && fCurrentEntity.reader_ == evaluation.reader_;
    }

    /**
     * Cleans up used resources. For example, if scanning is terminated early, then
     * this method ensures all remaining open streams are closed.
     *
     * @param closeall Close all streams, including the original. This is used in
     *                 cases when the application has opened the original document
     *                 stream and should be responsible for closing it.
     */
    public void cleanup(final boolean closeall) {
        final int size = fCurrentEntityStack.size();
        if (size > 0) {
            // current entity is not the original, so close it
            if (fCurrentEntity != null) {
                fCurrentEntity.closeQuietly();
            }
            // close remaining streams
            for (int i = closeall ? 0 : 1; i < size; i++) {
                fCurrentEntity = fCurrentEntityStack.pop();
                fCurrentEntity.closeQuietly();
            }
        }
        else if (closeall && fCurrentEntity != null) {
            fCurrentEntity.closeQuietly();
        }
        if (fCurrentEntity != null
                && fCurrentEntity.buffer_.length >= fReaderBufferSize
                && fCurrentEntity.buffer_.length <= Math.max(fReaderBufferSize, MAX_RETAINED_BUFFER_CAPACITY)) {
            fReusableBuffer_ = fCurrentEntity.buffer_;
        }
        fStringBuffer.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fStringBufferEntityRef.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fStringBufferPlainAttribValue.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fScanUntilEndTag.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fScanComment.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fScanLiteral.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fScriptScanner.fScanScriptContent.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fSpecialScanner.charBuffer_.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fPlainTextScanner.xmlString_.shrinkIfOversized(MAX_RETAINED_BUFFER_CAPACITY);
        fSymbolTable_.clear();
        fNamespaceSupport_.reset();
    }

    /** Returns the encoding. */
    @Override
    public String getEncoding() {
        return fCurrentEntity != null ? fCurrentEntity.encoding_ : null;
    }

    /** Returns the public identifier. */
    @Override
    public String getPublicId() {
        return fCurrentEntity != null ? fCurrentEntity.publicId : null;
    }

    /** Returns the base system identifier. */
    @Override
    public String getBaseSystemId() {
        return fCurrentEntity != null ? fCurrentEntity.baseSystemId : null;
    }

    /** Returns the literal system identifier. */
    @Override
    public String getLiteralSystemId() {
        return fCurrentEntity != null ? fCurrentEntity.literalSystemId : null;
    }

    /** Returns the expanded system identifier. */
    @Override
    public String getSystemId() {
        return fCurrentEntity != null ? fCurrentEntity.systemId : null;
    }

    /** Returns the current line number. */
    @Override
    public int getLineNumber() {
        return fCurrentEntity != null ? fCurrentEntity.getLineNumber() : -1;
    }

    /** Returns the current column number. */
    @Override
    public int getColumnNumber() {
        return fCurrentEntity != null ? fCurrentEntity.getColumnNumber() : -1;
    }

    /** Returns the XML version. */
    @Override
    public String getXMLVersion() {
        return fCurrentEntity != null ? fCurrentEntity.version : null;
    }

    /** Returns the character offset. */
    @Override
    public int getCharacterOffset() {
        return fCurrentEntity != null ? fCurrentEntity.getCharacterOffset() : -1;
    }

    /** Returns the default state for a feature. */
    @Override
    public Boolean getFeatureDefault(final String featureId) {
        final int length = RECOGNIZED_FEATURES != null ? RECOGNIZED_FEATURES.length : 0;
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
        final int length = RECOGNIZED_PROPERTIES != null ? RECOGNIZED_PROPERTIES.length : 0;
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
        fAugmentations_ = xmlParserConfiguration.getFeature(AUGMENTATIONS);
        fReportErrors_ = xmlParserConfiguration.getFeature(REPORT_ERRORS);
        fScriptStripCDATADelims_ = xmlParserConfiguration.getFeature(SCRIPT_STRIP_CDATA_DELIMS);
        fScriptStripCommentDelims_ = xmlParserConfiguration.getFeature(SCRIPT_STRIP_COMMENT_DELIMS);
        fStyleStripCDATADelims_ = xmlParserConfiguration.getFeature(STYLE_STRIP_CDATA_DELIMS);
        fStyleStripCommentDelims_ = xmlParserConfiguration.getFeature(STYLE_STRIP_COMMENT_DELIMS);
        fIgnoreSpecifiedCharset_ = xmlParserConfiguration.getFeature(IGNORE_SPECIFIED_CHARSET);
        fCDATASections_ = xmlParserConfiguration.getFeature(CDATA_SECTIONS);
        fCDATAEarlyClosing_ = xmlParserConfiguration.getFeature(CDATA_EARLY_CLOSING);
        fOverrideDoctype_ = xmlParserConfiguration.getFeature(OVERRIDE_DOCTYPE);
        fInsertDoctype_ = xmlParserConfiguration.getFeature(INSERT_DOCTYPE);
        fNormalizeAttributes_ = xmlParserConfiguration.getFeature(NORMALIZE_ATTRIBUTES);
        fPlainAttributeValues_ = xmlParserConfiguration.getFeature(PLAIN_ATTRIBUTE_VALUES);
        fParseNoScriptContent_ = xmlParserConfiguration.getFeature(PARSE_NOSCRIPT_CONTENT);
        fAllowSelfclosingIframe_ = xmlParserConfiguration.getFeature(ALLOW_SELFCLOSING_IFRAME);
        fAllowSelfclosingScript_ =  xmlParserConfiguration.getFeature(ALLOW_SELFCLOSING_SCRIPT);
        fAllowSelfclosingTags_ = xmlParserConfiguration.getFeature(ALLOW_SELFCLOSING_TAGS);

        // get properties
        fNamesElems = getNamesValue(String.valueOf(xmlParserConfiguration.getProperty(NAMES_ELEMS)));
        fNamesAttrs = getNamesValue(String.valueOf(xmlParserConfiguration.getProperty(NAMES_ATTRS)));
        fDefaultIANAEncoding = String.valueOf(xmlParserConfiguration.getProperty(DEFAULT_ENCODING));
        fErrorReporter = (HTMLErrorReporter) xmlParserConfiguration.getProperty(ERROR_REPORTER);
        fEncodingTranslator = (EncodingTranslator) xmlParserConfiguration.getProperty(ENCODING_TRANSLATOR);
        fDoctypePubid = String.valueOf(xmlParserConfiguration.getProperty(DOCTYPE_PUBID));
        fDoctypeSysid = String.valueOf(xmlParserConfiguration.getProperty(DOCTYPE_SYSID));
        final Object readerBufferSize = xmlParserConfiguration.getProperty(READER_BUFFER_SIZE);
        final int newBufferSize = readerBufferSize instanceof Integer i
                ? i.intValue() : Integer.parseInt(String.valueOf(readerBufferSize));
        if (newBufferSize != fReaderBufferSize) {
            fReaderBufferSize = newBufferSize;
            fReusableBuffer_ = null;
        }
        final Object maxPlaybackBytes = xmlParserConfiguration.getProperty(MAX_PLAYBACK_BYTES);
        fMaxPlaybackBytes_ = maxPlaybackBytes instanceof Integer i
                ? i.intValue() : Integer.parseInt(String.valueOf(maxPlaybackBytes));

        // the context may have changed since the last parse
        fFragmentSpecialScannerTag_ = null;
        final QName[] fragmentContextStack = (QName[]) xmlParserConfiguration
                            .getProperty(HTMLTagBalancer.FRAGMENT_CONTEXT_STACK);
        if (fragmentContextStack != null) {
            final int length = fragmentContextStack.length;
            if (length > 0) {
                final QName lastQname = fragmentContextStack[length - 1];
                final String name = lastQname.getLocalpart();
                final String nameLC = name.toLowerCase(Locale.ROOT);
                final Element elem = htmlConfiguration_.getHtmlElements().getElementLC(nameLC, null);
                if (elem != null && elem.isSpecial() && !isForeignContext(fragmentContextStack)) {
                    fFragmentSpecialScannerTag_ = name;
                }
            }
        }
    }

    /**
     * Checks whether the last element of the fragment context stack is a foreign (svg or MathML) element.
     * The content of a foreign {@code <title>} or {@code <style>} is not raw text.
     *
     * @param contextStack the fragment context stack, not empty
     * @return {@code true} if the context element has a non html namespace, or the nearest svg or math
     *         ancestor is not separated by an html integration point
     */
    private static boolean isForeignContext(final QName[] contextStack) {
        final String uri = contextStack[contextStack.length - 1].getUri();
        if (uri != null && !uri.isEmpty() && !"http://www.w3.org/1999/xhtml".equals(uri)) {
            return true;
        }
        for (int i = contextStack.length - 2; i >= 0; i--) {
            final String nameLC = contextStack[i].getLocalpart().toLowerCase(Locale.ROOT);
            switch (nameLC) {
                case "svg", "math" -> {
                    return true;
                }
                case "foreignobject", "desc", "title", "annotation-xml", "mi", "mo", "mn", "ms", "mtext" -> {
                    return false;
                }
                default -> { }
            }
        }
        return false;
    }

    /** Sets a feature. */
    @Override
    public void setFeature(final String featureId, final boolean state) {
        switch (featureId) {
            case AUGMENTATIONS -> fAugmentations_ = state;
            case REPORT_ERRORS -> fReportErrors_ = state;
            case IGNORE_SPECIFIED_CHARSET -> fIgnoreSpecifiedCharset_ = state;
            case SCRIPT_STRIP_CDATA_DELIMS -> fScriptStripCDATADelims_ = state;
            case SCRIPT_STRIP_COMMENT_DELIMS -> fScriptStripCommentDelims_ = state;
            case STYLE_STRIP_CDATA_DELIMS -> fStyleStripCDATADelims_ = state;
            case STYLE_STRIP_COMMENT_DELIMS -> fStyleStripCommentDelims_ = state;
            case CDATA_SECTIONS -> fCDATASections_ = state;
            case CDATA_EARLY_CLOSING -> fCDATAEarlyClosing_ = state;
            case OVERRIDE_DOCTYPE -> fOverrideDoctype_ = state;
            case INSERT_DOCTYPE -> fInsertDoctype_ = state;
            case NORMALIZE_ATTRIBUTES -> fNormalizeAttributes_ = state;
            case PLAIN_ATTRIBUTE_VALUES -> fPlainAttributeValues_ = state;
            case PARSE_NOSCRIPT_CONTENT -> fParseNoScriptContent_ = state;
            case ALLOW_SELFCLOSING_IFRAME -> fAllowSelfclosingIframe_ = state;
            case ALLOW_SELFCLOSING_SCRIPT -> fAllowSelfclosingScript_ = state;
            case ALLOW_SELFCLOSING_TAGS -> fAllowSelfclosingTags_ = state;
        }
    }

    /** Sets a property. */
    @Override
    public void setProperty(final String propertyId, final Object value) throws XMLConfigurationException {
        switch (propertyId) {
            case NAMES_ELEMS:
                fNamesElems = getNamesValue(String.valueOf(value));
                break;
            case NAMES_ATTRS:
                fNamesAttrs = getNamesValue(String.valueOf(value));
                break;
            case DEFAULT_ENCODING:
                fDefaultIANAEncoding = String.valueOf(value);
                break;
            case ERROR_REPORTER:
                fErrorReporter = (HTMLErrorReporter) value;
                break;
            case ENCODING_TRANSLATOR:
                fEncodingTranslator = (EncodingTranslator) value;
                break;
            case DOCTYPE_PUBID:
                fDoctypePubid = String.valueOf(value);
                break;
            case DOCTYPE_SYSID:
                fDoctypeSysid = String.valueOf(value);
                break;
            case READER_BUFFER_SIZE:
                final int newBufferSize = value instanceof Integer i
                        ? i.intValue() : Integer.parseInt(String.valueOf(value));
                if (newBufferSize != fReaderBufferSize) {
                    fReaderBufferSize = newBufferSize;
                    fReusableBuffer_ = null;
                }
                break;
            case MAX_PLAYBACK_BYTES:
                fMaxPlaybackBytes_ = value instanceof Integer i
                        ? i.intValue() : Integer.parseInt(String.valueOf(value));
                break;
        }
    }

    /**
     * Sets the input source.
     *
     * @param source The input source.
     *
     * @throws IOException Thrown on i/o error.
     */
    public void setInputSource(final XMLInputSource source) throws IOException {
        // reset state
        fElementCount = 0;
        fElementDepth = -1;
        fByteStream = null;
        fCurrentEntityStack.clear();
        fEvaluationDepth_ = 0;

        fBeginLineNumber = 1;
        fBeginColumnNumber = 1;
        fBeginCharacterOffset = 0;

        // reset encoding information
        fIANAEncoding = fDefaultIANAEncoding;
        fJavaEncoding = fIANAEncoding;

        // get location information
        final String encoding = source.getEncoding();
        final String publicId = source.getPublicId();
        final String baseSystemId = source.getBaseSystemId();
        final String literalSystemId = source.getSystemId();
        final String systemId = SystemIdResolver.expandSystemId(literalSystemId, baseSystemId);

        // open stream
        Reader reader = source.getCharacterStream();
        if (reader == null) {
            InputStream inputStream = source.getByteStream();
            if (inputStream == null) {
                inputStream = SystemIdResolver.toURL(systemId).openStream();
            }

            final String[] encodings = new String[2];
            // With a fixed encoding only the bytes read for BOM detection need to be buffered.
            fByteStream = new PlaybackInputStream(inputStream, fIgnoreSpecifiedCharset_ ? 0 : fMaxPlaybackBytes_);
            // always call detectBomEncoding() to skip bom in case
            // we got an input stream with bom and an encoding
            fByteStream.detectBomEncoding(encodings);

            // a BOM is certain and wins over the given encoding (HTML spec, encoding sniffing);
            // without a BOM the given encoding is tentative: a <meta> charset may still change it
            // (use the ignore-specified-charset feature to make it certain)
            final boolean bom = encodings[0] != null;
            if (encoding != null && !bom) {
                encodings[0] = encoding;
                encodings[1] = null;
            }

            if (encodings[0] == null) {
                encodings[0] = fDefaultIANAEncoding;
                if (fReportErrors_) {
                    fErrorReporter.reportWarning("HTML1000", null);
                }
            }
            if (encodings[1] == null) {
                encodings[1] = fEncodingTranslator.encodingNameFromLabel(encodings[0]);
                if (encodings[1] == null
                        || (!StandardEncodingTranslator.REPLACEMENT.equalsIgnoreCase(encodings[1])
                                && !Charset.isSupported(encodings[1]))) {
                    encodings[1] = encodings[0];
                    if (fReportErrors_) {
                        fErrorReporter.reportWarning("HTML1001", new Object[] {encodings[0]});
                    }
                }
            }
            fIANAEncoding = encodings[0];
            fJavaEncoding = encodings[1];

            if (StandardEncodingTranslator.REPLACEMENT.equalsIgnoreCase(fJavaEncoding)) {
                reader = new StringReader("\uFFFD");
            }
            else {
                final Reader fastReader = FastCharsetReaders.tryCreate(
                        fByteStream, fJavaEncoding, acquireDecodeBuffer(true));
                reader = fastReader != null ? fastReader : new InputStreamReader(fByteStream, fJavaEncoding);
            }

            if (bom || fIgnoreSpecifiedCharset_) {
                // nothing (<meta>, xml declaration) can change the encoding, no need to record for a playback
                fByteStream.clear();
                fByteStream = null;
            }
        }
        char[] buf = fReusableBuffer_;
        if (buf != null
                && buf.length >= fReaderBufferSize
                && buf.length <= Math.max(fReaderBufferSize, MAX_RETAINED_BUFFER_CAPACITY)) {
            fReusableBuffer_ = null;
        }
        else {
            buf = new char[fReaderBufferSize];
        }
        fCurrentEntity = new CurrentEntity(reader, buf, fIANAEncoding,
                                            publicId, baseSystemId, literalSystemId, systemId);

        // set scanner and state
        if (fFragmentSpecialScannerTag_ != null) {
            // the content scanner sends startDocument in STATE_START_DOCUMENT;
            // the raw text scanners have no such state, scanDocument() sends it
            fStartDocumentPending_ = true;
            fFragmentRawText_ = true;
            final String scannerTagLC = fFragmentSpecialScannerTag_.toLowerCase(Locale.ROOT);
            if ("script".equals(scannerTagLC)) {
                setScanner(fScriptScanner);
            }
            else if ("plaintext".equals(scannerTagLC)) {
                setScanner(fPlainTextScanner);
            }
            else {
                setScanner(fSpecialScanner.setElementName(fFragmentSpecialScannerTag_, scannerTagLC));
                setScannerState(STATE_CONTENT);
            }

        }
        else {
            fStartDocumentPending_ = false;
            fFragmentRawText_ = false;
            setScanner(fContentScanner);
            setScannerState(STATE_START_DOCUMENT);
        }
    }

    /**
     * Scans a document.
     *
     * @param complete True if the scanner should scan the document completely,
     *                 pushing all events to the registered document handler. A
     *                 value of false indicates that the scanner should only
     *                 scan the next portion of the document and return. A scanner
     *                 instance is permitted to completely scan a document if it
     *                 does not support this "pull" scanning model.
     *
     * @return True if there is more to scan, false otherwise.
     * @throws IOException  Thrown on i/o error.
     * @throws XNIException on error.
     */
    public boolean scanDocument(final boolean complete) throws XNIException, IOException {
        if (fStartDocumentPending_) {
            fStartDocumentPending_ = false;
            startDocument();
        }
        do {
            final int scan = fScanner.scan(complete);
            if (Scanner.DONE == scan) {
                return false;
            }
        }
        while (complete);

        return true;
    }

    /**
     * Sends the endDocument event at the end of the document; the end of the content of an
     * evaluation is not the end of the document. Independent of pull parsing
     * ({@link #scanDocument(boolean)} with {@code complete == false}).
     */
    void endDocument() {
        if (fEvaluationDepth_ == 0 && fElementCount >= fElementDepth) {
            if (DEBUG_CALLBACKS) {
                System.out.println("endDocument()");
            }
            fDocumentHandler.endDocument(locationAugs(fCurrentEntity));
        }
    }

    /**
     * Sends the startDocument event (and the inserted doctype, if configured).
     */
    private void startDocument() {
        if (fElementCount >= fElementDepth) {
            if (DEBUG_CALLBACKS) {
                System.out.println("startDocument()");
            }
            fNamespaceSupport_.reset();
            fDocumentHandler.startDocument(this,
                                            fIANAEncoding,
                                            fNamespaceSupport_,
                                            locationAugs(fCurrentEntity));
        }
        if (fInsertDoctype_) {
            fDocumentHandler.doctypeDecl(
                                NAMES_UPPERCASE == fNamesElems ? "HTML" : "html",
                                fDoctypePubid,
                                fDoctypeSysid,
                                synthesizedAugs());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setDocumentHandler(final XMLDocumentHandler handler) {
        if (handler == null) {
            throw new NullPointerException("HTMLScanner always requires a non null document handler");
        }
        fDocumentHandler = handler;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public XMLDocumentHandler getDocumentHandler() {
        return fDocumentHandler;
    }

    /**
     * Returns the value of the specified attribute, ignoring case.
     *
     * @param attrs the attributes, may be null
     * @param aname the attribute name
     * @return the value of the first attribute with that name, or null
     */
    protected static String getValue(final XMLAttributes attrs, final String aname) {
        if (attrs != null) {
            final int length = attrs.getLength();
            for (int i = 0; i < length; i++) {
                if (attrs.getQName(i).equalsIgnoreCase(aname)) {
                    return attrs.getValue(i);
                }
            }
        }
        return null;
    }

    /**
     * Notes that the head of the document is over: a {@code <body>} or a body-level start tag,
     * or text that is not whitespace. A {@code </head>} does not end it, a {@code <meta>} after
     * it is still processed with the rules of the head (HTML spec, "after head" insertion
     * mode). After the head a {@code <meta>} charset is ignored and the recording for a
     * playback stops. (Browsers also honor a {@code <meta>} found by the prescan of the first
     * 1024 bytes; replaying after body content has been reported would duplicate it, so the
     * scanner does not. HtmlUnit does the prescan itself.)
     */
    private void endOfHead() {
        if (fByteStream != null && fElementDepth == -1) {
            fByteStream.clear();
            fByteStream = null;
        }
    }

    /**
     * Returns whether the text consists of HTML whitespace only (TAB, LF, FF, CR and SPACE).
     * Unlike {@link XMLString#isWhitespace()} other Unicode spaces are text.
     *
     * @param text the text
     * @return true if all characters are HTML whitespace
     */
    static boolean isHtmlWhitespace(final XMLString text) {
        // whitespace is often at the beginning, start at the end to return early
        for (int i = text.length() - 1; i >= 0; i--) {
            if (!isHtmlWhitespace(text.unsafeCharAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Converts a names property value ("upper", "lower", anything else) to the
     * names constant.
     *
     * @param value the property value
     * @return {@link #NAMES_UPPERCASE}, {@link #NAMES_LOWERCASE} or {@link #NAMES_NO_CHANGE}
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

    // debugging

    /**
     * Sets the scanner.
     *
     * @param scanner the scanner to use from now on
     */
    protected void setScanner(final Scanner scanner) {
        fScanner = scanner;
        if (DEBUG_SCANNER) {
            System.out.print("$$$ setScanner(");
            System.out.print(scanner != null ? scanner.getClass().getName() : "null");
            System.out.println(");");
        }
    }

    /**
     * Sets the scanner state.
     *
     * @param state the new state (one of the STATE_* constants)
     */
    protected void setScannerState(final short state) {
        fScannerState = state;
        if (DEBUG_SCANNER_STATE) {
            System.out.print("$$$ setScannerState(");
            switch (fScannerState) {
                case STATE_CONTENT: {
                    System.out.print("STATE_CONTENT");
                    break;
                }
                case STATE_MARKUP_BRACKET: {
                    System.out.print("STATE_MARKUP_BRACKET");
                    break;
                }
                case STATE_START_DOCUMENT: {
                    System.out.print("STATE_START_DOCUMENT");
                    break;
                }
                case STATE_END_DOCUMENT: {
                    System.out.print("STATE_END_DOCUMENT");
                    break;
                }
            }
            System.out.println(");");
        }
    }

    // scanning

    /**
     * Scans a DOCTYPE.
     *
     * @return SCAN_OK, or SCAN_EOF if the input ended inside the doctype
     * @throws IOException in case of io problems
     */
    protected int scanDoctype() throws IOException {
        String root = null;
        String pubid = null;
        String sysid = null;

        fCurrentEntity.skipSpaces();
        root = scanName(true, fNamesElems);
        if (root == null) {
            if (fReportErrors_) {
                fErrorReporter.reportError("HTML1014", null);
            }
        }
        else if (fCurrentEntity.skipSpaces()) {
            if (fCurrentEntity.skip("PUBLIC")) {
                fCurrentEntity.skipSpaces();
                int scanLiteral = scanLiteral();
                if (SCAN_EOF == scanLiteral) {
                    return SCAN_EOF;
                }
                if (SCAN_OK == scanLiteral) {
                    pubid = fScanLiteral.toString();
                    fCurrentEntity.skipSpaces();
                    scanLiteral = scanLiteral();
                    if (SCAN_EOF == scanLiteral) {
                        return SCAN_EOF;
                    }
                    if (SCAN_OK == scanLiteral) {
                        sysid = fScanLiteral.toString();
                    }
                }
            }
            else if (fCurrentEntity.skip("SYSTEM")) {
                fCurrentEntity.skipSpaces();
                final int scanLiteral = scanLiteral();
                if (SCAN_EOF == scanLiteral) {
                    return SCAN_EOF;
                }
                if (SCAN_OK == scanLiteral) {
                    sysid = fScanLiteral.toString();
                }
            }
        }
        int c;
        while ((c = fCurrentEntity.read()) != -1) {
            if (c == '<') {
                fCurrentEntity.rewind();
                break;
            }
            if (c == '>') {
                break;
            }
            if (c == '[') {
                fCurrentEntity.skipMarkup(true);
                break;
            }
        }

        if (fOverrideDoctype_) {
            pubid = fDoctypePubid;
            sysid = fDoctypeSysid;
        }
        fDocumentHandler.doctypeDecl(root, pubid, sysid, locationAugs(fCurrentEntity));

        return c == -1 ? SCAN_EOF : SCAN_OK;
    }

    /**
     * Scans a quoted literal into {@code fScanLiteral}.
     *
     * @return SCAN_OK, SCAN_EOF if the input ended inside the literal, or SCAN_NONE if
     *         there is no quote (nothing scanned)
     * @throws IOException in case of io problems
     */
    protected int scanLiteral() throws IOException {
        final int quote = fCurrentEntity.read();

        if (quote == '"' || quote == '\'') {
            final XMLString str = fScanLiteral.clear();
            int c;
            while ((c = fCurrentEntity.read()) != -1) {
                if (c == quote) {
                    break;
                }
                if (c == '\n' || c == '\r') {
                    // NOTE: This collapses newlines to a single space.
                    // [Q] Is this the right thing to do here? -Ac
                    fCurrentEntity.skipNewlines(c);
                    str.append(' ');
                }
                else if (c == '<') {
                    fCurrentEntity.rewind();
                    break;
                }
                else if (!str.appendCodePoint(c)) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                    }
                }
            }
            if (c == -1) {
                if (fReportErrors_) {
                    fErrorReporter.reportError("HTML1007", null);
                }
                return SCAN_EOF;
            }
            return SCAN_OK;
        }
        fCurrentEntity.rewind();
        return SCAN_NONE;
    }

    /**
     * Scans a name (doctype root, processing instruction target or attribute name).
     *
     * @param strict if true, the name ends at the first character that is not a letter,
     *               digit, '-', '.', ':' or '_'; otherwise at whitespace, '=', '/' or '&gt;'
     * @param mode the case conversion ({@link #NAMES_UPPERCASE}, {@link #NAMES_LOWERCASE}
     *             or {@link #NAMES_NO_CHANGE}), applied in the buffer
     * @return the name, or null if there is none
     * @throws IOException in case of io problems
     */
    protected String scanName(final boolean strict, final short mode) throws IOException {
        if (DEBUG_BUFFER) {
            fCurrentEntity.debugBufferIfNeeded("(scanName: ");
        }
        final CurrentEntity entity = fCurrentEntity;
        if (entity.offset_ == entity.length_) {
            if (entity.loadWholeBuffer() == -1) {
                if (DEBUG_BUFFER) {
                    entity.debugBufferIfNeeded(")scanName: ");
                }
                return null;
            }
        }
        char[] buf = entity.buffer_;
        int pos = entity.offset_;
        int len = entity.length_;
        int offset = pos;
        int hash = 0;
        while (true) {
            while (pos < len) {
                char c = buf[pos];

                // ASCII fast-paths first: HTML element/attribute names are virtually
                // always lowercase ASCII letters and digits, and the JDK Character.*
                // helpers are not inlineable. Falling through to them only for c >= 0x80.
                if (strict) {
                    final boolean isNameChar;
                    if (c < 0x80) {
                        isNameChar = (c >= 'a' && c <= 'z')
                                  || (c >= 'A' && c <= 'Z')
                                  || (c >= '0' && c <= '9')
                                  || c == '-' || c == '.' || c == ':' || c == '_';
                    }
                    else {
                        isNameChar = Character.isLetterOrDigit(c);
                    }
                    if (!isNameChar) {
                        break;
                    }
                }
                // only ASCII whitespace ends the name (HTML spec, "attribute name state");
                // the regular space and newlines first, they are the norm
                else if (c == ' '
                            || c == '\n'
                            || c == '='
                            || c == '/'
                            || c == '>'
                            || c == '\t'
                            || c == '\r'
                            || c == '\f') {
                    break;
                }
                else if (c == 0) {
                    c = '\uFFFD';
                    buf[pos] = c;
                }

                if (NAMES_LOWERCASE == mode) {
                    if (c >= 'A' && c <= 'Z') {
                        c = (char) (c | 0x20);
                        buf[pos] = c;
                    }
                    else if (c >= 0x80 && !Character.isLowerCase(c)) {
                        c = Character.toLowerCase(c);
                        buf[pos] = c;
                    }
                }
                else if (NAMES_UPPERCASE == mode) {
                    if (c >= 'a' && c <= 'z') {
                        c = (char) (c & 0x5F);
                        buf[pos] = c;
                    }
                    else if (c >= 0x80 && !Character.isUpperCase(c)) {
                        c = Character.toUpperCase(c);
                        buf[pos] = c;
                    }
                }

                hash = 31 * hash + c;
                pos++;
            }
            entity.consumeTo(pos);
            if (pos == len) {
                final int copiedLen = len - offset;
                System.arraycopy(buf, offset, buf, 0, copiedLen);
                final int count = entity.load(copiedLen);
                buf = entity.buffer_;
                pos = entity.offset_;
                len = entity.length_;
                offset = 0;
                if (count == -1) {
                    break;
                }
            }
            else {
                break;
            }
        }

        final int nameLen = pos - offset;
        final String name = nameLen > 0 ? fSymbolTable_.internName(buf, offset, nameLen, hash) : null;
        if (DEBUG_BUFFER) {
            entity.debugBufferIfNeeded(")scanName: ", " -> \"" + name + '"');
        }
        return name;
    }

    /**
     * Scans a tag name, applying the configured case of element names.
     *
     * @return the tag name, or null if there is none
     * @throws IOException in case of io problems
     */
    protected String scanTagName() throws IOException {
        if (DEBUG_BUFFER) {
            fCurrentEntity.debugBufferIfNeeded("(scanTagName: ");
        }
        final CurrentEntity entity = fCurrentEntity;
        if (entity.offset_ == entity.length_) {
            if (entity.loadWholeBuffer() == -1) {
                if (DEBUG_BUFFER) {
                    entity.debugBufferIfNeeded(")scanTagName: ");
                }
                return null;
            }
        }
        char[] buf = entity.buffer_;
        int pos = entity.offset_;
        int len = entity.length_;
        int offset = pos;
        int hash = 0;
        boolean isFirst = true;
        final short mode = fNamesElems;

        while (true) {
            while (pos < len) {
                char c = buf[pos];

                if (isFirst) {
                    isFirst = false;

                    // first char has to be ASCII alpha
                    if (!('A' <= c && c <= 'Z' || 'a' <= c && c <= 'z')) {
                        break;
                    }
                }
                else {
                    if (c == '\t' || c == '\r' || c == '\n' || c == ' ' || c == '\f'
                            || c == '/' || c == '>') {
                        break;
                    }
                    if (c == 0) {
                        // HTML spec, "tag name state"
                        c = '\uFFFD';
                        buf[pos] = c;
                        hash = 31 * hash + c;
                        pos++;
                        continue;
                    }
                }

                if (NAMES_LOWERCASE == mode) {
                    if (c >= 'A' && c <= 'Z') {
                        c = (char) (c | 0x20);
                        buf[pos] = c;
                    }
                    else if (c >= 0x80 && !Character.isLowerCase(c)) {
                        c = Character.toLowerCase(c);
                        buf[pos] = c;
                    }
                }
                else if (NAMES_UPPERCASE == mode) {
                    if (c >= 'a' && c <= 'z') {
                        c = (char) (c & 0x5F);
                        buf[pos] = c;
                    }
                    else if (c >= 0x80 && !Character.isUpperCase(c)) {
                        c = Character.toUpperCase(c);
                        buf[pos] = c;
                    }
                }

                hash = 31 * hash + c;
                pos++;
            }

            entity.consumeTo(pos);
            if (pos == len) {
                final int copiedLen = len - offset;
                System.arraycopy(buf, offset, buf, 0, copiedLen);
                final int count = entity.load(copiedLen);
                buf = entity.buffer_;
                pos = entity.offset_;
                len = entity.length_;
                offset = 0;
                if (count == -1) {
                    break;
                }
            }
            else {
                break;
            }
        }

        final int nameLen = pos - offset;
        final String name = nameLen > 0 ? fSymbolTable_.internName(buf, offset, nameLen, hash) : null;
        if (DEBUG_BUFFER) {
            entity.debugBufferIfNeeded(")scanTagName: ", " -> \"" + name + '"');
        }
        return name;
    }

    /**
     * Scans a character reference (the '&amp;' is already consumed). The scanned text,
     * resolved or not, is in {@code str} afterwards; in content it is also sent to the
     * document handler.
     *
     * @param str the buffer for the text of the reference
     * @param plainValue if not null, the unresolved text is appended
     * @param content true in content, false in an attribute value
     * @throws IOException in case of io problems
     */
    protected void scanEntityRef(final XMLString str, final XMLString plainValue, final boolean content)
                        throws IOException {
        str.clearAndAppend('&');

        // use readPreservingBufferContent inside this method to be sure we can rewind

        int nextChar = fCurrentEntity.readPreservingBufferContent();
        if (nextChar == -1) {
            if (plainValue != null) {
                plainValue.append(str);
            }
            returnEntityRefString(str, content);
            return;
        }
        str.append((char) nextChar);

        if ('&' == nextChar) {
            fCurrentEntity.rewind(1);
            if (plainValue != null) {
                plainValue.append('&');
            }
            str.clearAndAppend('&');
            returnEntityRefString(str, content);
            return;
        }

        if ('#' == nextChar) {
            fUnicodeEntitiesParser.reset();

            do {
                nextChar = fCurrentEntity.readPreservingBufferContent();
                if (nextChar != -1) {
                    str.append((char) nextChar);
                }
            }
            while (nextChar != -1 && fUnicodeEntitiesParser.parseNumeric(nextChar));

            // EOF finalization for numeric character reference without semicolon
            if (nextChar == -1) {
                fUnicodeEntitiesParser.finalizeNumericAtEOF();
            }

            final String match = fUnicodeEntitiesParser.getMatch();
            if (match == null) {
                fCurrentEntity.rewind(str.length() - 1);
                if (plainValue != null) {
                    plainValue.append('&');
                }
                str.clearAndAppend('&');
            }
            else {
                fCurrentEntity.rewind(fUnicodeEntitiesParser.getRewindCount());
                if (plainValue != null) {
                    plainValue.append(str);
                }
                str.clear().append(match);
            }
            returnEntityRefString(str, content);
            return;
        }

        // we read regular entities such as &lt; here
        int readCount = 1;
        // this will be our state of the parsing, we have to feed that back to the parser
        HTMLNamedEntitiesParser.State result = null;
        // in case of incorrect entities such as &notin where we are supposed to recognize
        // &not, we have to keep the last matching state, so we can fall back to it
        HTMLNamedEntitiesParser.State lastMatchingResult = null;

        while (nextChar != -1) {
            final HTMLNamedEntitiesParser.State intermediateResult
                        = HTMLNamedEntitiesParser.get().lookup(nextChar, result);

            if (intermediateResult.endNode_) {
                result = intermediateResult;
                break;
            }
            if (intermediateResult == result) {
                // nothing changed, more characters have not done anything
                break;
            }
            if (intermediateResult.isMatch_) {
                lastMatchingResult = intermediateResult;
            }
            result = intermediateResult;

            nextChar = fCurrentEntity.readPreservingBufferContent();
            if (nextChar != -1) {
                str.append((char) nextChar);
                readCount++;
            }
        }

        // it might happen that we read &lta but need just &lt so
        // we have to go back to the last match
        if (!result.isMatch_ && lastMatchingResult != null) {
            result = lastMatchingResult;
        }

        // hopefully, we got something, otherwise we have to go
        // the error route
        if (result.isMatch_) {
            // in case we overrun because the entity was broken or
            // not terminated by a ';', we have to reset the char
            // position because we read one more char than the entity has
            fCurrentEntity.rewind(readCount - result.length_);

            // if we have a correct character that is terminated by ';'
            // we can keep things simple
            if (result.endsWithSemicolon_) {
                if (plainValue != null) {
                    plainValue.append(str);
                }
                str.clear().append(result.resolvedValue_);
            }
            else {
                if (fReportErrors_) {
                    fErrorReporter.reportWarning("HTML1004", null);
                }

                // If there is a match
                // {
                //      If the character reference was consumed as part of an attribute,
                //      and the last character matched is not
                //      a U+003B SEMICOLON character (;), and the next input character
                //      is either a U+003D EQUALS SIGN character (=)
                //      or an ASCII alphanumeric,
                //      then, for historical reasons, flush code points consumed as
                //      a character reference and switch to the return state.

                //      Otherwise:
                //      1. If the last character matched is not a U+003B SEMICOLON character (;),
                //         then this is a missing-semicolon-after-character-reference parse error.
                //      2. Set the temporary buffer to the empty string. Append one or two characters
                //         corresponding to the character reference name
                //         (as given by the second column of the named character references table)
                //         to the temporary buffer.
                //      3. Flush code points consumed as a character reference. Switch to the return state.
                // }
                // Otherwise
                // {
                //      Flush code points consumed as a character reference. Switch to the ambiguous ampersand state.
                // }
                if (content) {
                    if (plainValue != null) {
                        plainValue.append(str);
                    }
                    str.clear().append(result.resolvedValue_);
                }
                else {
                    // look ahead
                    // 13.2.5.73
                    final int matchLength = result.length_ + 1;
                    if (matchLength < str.length()) {
                        nextChar = str.charAt(matchLength);
                        if ('=' == nextChar || '0' <= nextChar && nextChar <= '9' || 'A' <= nextChar && nextChar <= 'Z'
                                || 'a' <= nextChar && nextChar <= 'z') {
                            // we just shorten our temp str instead of copying stuff around
                            str.shortenBy(str.length() - result.length_ - 1);
                            if (plainValue != null) {
                                plainValue.append(str);
                            }
                        }
                        else {
                            if (plainValue != null) {
                                plainValue.append(str);
                            }
                            str.clear().append(result.resolvedValue_);
                        }
                    }
                    else {
                        if (plainValue != null) {
                            plainValue.append(str);
                        }
                        str.clear().append(result.resolvedValue_);
                    }
                }
            }
        }
        else {
            // Entity not found, rewind and continue
            // broken from here, aka keeping everything
            fCurrentEntity.rewind(readCount);
            if (plainValue != null) {
                plainValue.append('&');
            }
            str.clearAndAppend('&');
        }

        returnEntityRefString(str, content);
    }

    private void returnEntityRefString(final XMLString str, final boolean content) {
        if (content && fElementCount >= fElementDepth) {
            fDocumentHandler.characters(str, locationAugs(fCurrentEntity));
        }
    }

    /**
     * Returns whether the given character ends the tag name of an <em>appropriate end tag</em>
     * in raw text, RCDATA and script data: ASCII whitespace, {@code '/'} or {@code '>'}
     * (HTML spec, "RCDATA end tag name state" and the corresponding raw text and script data states).
     *
     * @param c the character following the tag name
     * @return {@code true} if the tag name ends here
     */
    static boolean isEndTagNameTerminator(final int c) {
        return c == '>' || c == '/' || isHtmlWhitespace(c);
    }

    /**
     * Returns whether the given character is ASCII whitespace as defined by the HTML spec
     * (TAB, LF, FF, CR and SPACE). Unlike {@link Character#isWhitespace(char)} this does not
     * include other Unicode spaces.
     *
     * @param c the character
     * @return {@code true} for HTML whitespace
     */
    static boolean isHtmlWhitespace(final int c) {
        return c == ' ' || c == '\n' || c == '\t' || c == '\r' || c == '\f';
    }

    /**
     * Consumes the rest of an end tag after its name, up to and including the closing {@code '>'}.
     * <p>
     * End tags may carry attributes (they are ignored), so a {@code '>'} inside a quoted attribute
     * value does not end the tag: {@code </div title=">">} is one end tag. This follows the HTML
     * tokenizer; the attributes themselves are not reported.</p>
     *
     * @return {@code true} if the closing {@code '>'} was found, {@code false} at the end of the input
     * @throws IOException in case of io problems
     */
    protected boolean skipEndTagRest() throws IOException {
        final CurrentEntity entity = fCurrentEntity;
        if (entity.offset_ < entity.length_ && entity.buffer_[entity.offset_] == '>') {
            entity.consumeTo(entity.offset_ + 1);
            return true;
        }
        boolean afterEquals = false;
        while (true) {
            int c = fCurrentEntity.read();
            if (c == -1) {
                return false;
            }
            if (c == '\n' || c == '\r') {
                fCurrentEntity.skipNewlines(c);
                continue;
            }
            if (c == '>') {
                return true;
            }
            if (afterEquals) {
                if (isHtmlWhitespace(c)) {
                    continue;
                }
                afterEquals = false;
                if (c == '"' || c == '\'') {
                    final int quote = c;
                    do {
                        c = fCurrentEntity.read();
                        if (c == '\n' || c == '\r') {
                            fCurrentEntity.skipNewlines(c);
                        }
                    }
                    while (c != quote && c != -1);
                    if (c == -1) {
                        return false;
                    }
                    continue;
                }
            }
            if (c == '=') {
                afterEquals = true;
            }
        }
    }

    /**
     * Applies the configured case of element names ({@link #NAMES_ELEMS}) to the given name.
     *
     * @param name the name as found in the document
     * @return the name in the configured case
     */
    protected String modifyElementName(final String name) {
        if (NAMES_UPPERCASE == fNamesElems) {
            return name.toUpperCase(Locale.ROOT);
        }
        if (NAMES_LOWERCASE == fNamesElems) {
            return name.toLowerCase(Locale.ROOT);
        }
        return name;
    }

    // infoset utility methods

    /**
     * Returns an augmentations object with a location item added.
     *
     * @param currentEntity the entity providing the current position
     * @return the augmentations, or null if augmentations are not enabled
     */
    protected final Augmentations locationAugs(final CurrentEntity currentEntity) {
        // we don't have to create a new LocationItem all the time, because the interface says:
        // Methods that receive Augmentations are required to copy the information
        // if it is to be saved for use beyond the scope of the method.
        if (fAugmentations_) {
            fLocationItem.setValues(fBeginLineNumber, fBeginColumnNumber, fBeginCharacterOffset,
                    currentEntity.getLineNumber(),
                    currentEntity.getColumnNumber(),
                    currentEntity.getCharacterOffset());
            return fLocationItem;
        }
        return null;
    }

    /**
     * Returns an augmentations object with a synthesized item added.
     *
     * @return the augmentations, or null if augmentations are not enabled
     */
    protected final Augmentations synthesizedAugs() {
        if (fAugmentations_) {
            return SynthesizedItem.INSTANCE;
        }
        return null;
    }

    /**
     * Basic scanner interface.
     */
    public interface Scanner {

        /** Result of {@link #scan(boolean)}: there is more to scan, call scan again. */
        int MORE = 0;

        /** Result of {@link #scan(boolean)}: the document is finished. */
        int DONE = 2;

        /**
         * Scans part of the document. This interface allows scanning to be performed in
         * a pulling manner.
         *
         * @param complete True if the scanner should not return until scanning is
         *                 complete.
         *
         * @return {@link #MORE} if there is more to scan, {@link #DONE} if the document
         *         is finished
         *
         * @throws IOException Thrown if I/O error occurs.
         */
        int scan(boolean complete) throws IOException;
    }

    /**
     * Current entity.
     */
    static final class CurrentEntity {

        /** Character stream. */
        private Reader reader_;

        /** Encoding. */
        String encoding_;

        /** Public identifier. */
        public final String publicId;

        /** Base system identifier. */
        public final String baseSystemId;

        /** Literal system identifier. */
        public final String literalSystemId;

        /** Expanded system identifier. */
        final String systemId;

        /** XML version. */
        public final String version = "1.0";

        /** Line number. */
        private int lineNumber_ = 1;

        /** Column number. */
        private int columnNumber_ = 1;

        /** The number of line breaks of an inserted text (see {@link #insert(String)}) not read so far. */
        private int insertedLineBreaks_;

        /** The column after the last line break of an inserted text. */
        private int columnAfterInsertedLineBreaks_;

        /** Character offset in the file. */
        private int characterOffset_ = 0;

        // buffer

        /** Character buffer. */
        char[] buffer_;

        /** Offset into character buffer. */
        int offset_ = 0;

        /** Length of characters read into character buffer. */
        int length_ = 0;

        private boolean endReached_ = false;

        /**
         * True if the last {@link #read()} returned -1; in this case nothing was consumed,
         * so there is nothing a following {@link #rewind()} could cancel.
         */
        private boolean lastReadHitEnd_ = false;

        // Constructs an entity from the specified stream.
        CurrentEntity(final Reader reader, final int readerBufferSize, final String encoding,
                final String publicId, final String baseSystemId,
                final String literalSystemId, final String systemId) {
            this(reader, new char[readerBufferSize], encoding,
                    publicId, baseSystemId, literalSystemId, systemId);
        }

        // Constructs an entity from the specified stream reusing the provided buffer.
        CurrentEntity(final Reader reader, final char[] buffer, final String encoding,
                final String publicId, final String baseSystemId,
                final String literalSystemId, final String systemId) {
            reader_ = reader;
            buffer_ = buffer;
            encoding_ = encoding;

            this.publicId = publicId;
            this.baseSystemId = baseSystemId;
            this.literalSystemId = literalSystemId;
            this.systemId = systemId;
        }

        char getCurrentChar() {
            return buffer_[offset_];
        }

        /**
         * Returns the current character and moves to next one.
         *
         * @return the current character and moves to next one.
         */
        char getNextChar() {
            characterOffset_++;
            columnNumber_++;
            return buffer_[offset_++];
        }

        /**
         * Consumes the characters up to the given buffer index (exclusive); there must
         * be no line break among them.
         *
         * @param index the buffer index of the first character not consumed
         */
        void consumeTo(final int index) {
            final int count = index - offset_;
            characterOffset_ += count;
            columnNumber_ += count;
            offset_ = index;
        }

        void closeQuietly() {
            try {
                reader_.close();
            }
            catch (final IOException e) {
                // ignore
            }
        }

        /**
         * Indicates if there are characters left.
         */
        boolean hasNext() {
            return offset_ < length_;
        }

        /**
         * Loads a new chunk of data into the buffer and returns the number of
         * characters loaded or -1 if no additional characters were loaded.
         *
         * @param loadOffset The offset at which new characters should be loaded.
         * @return count
         * @throws IOException in case of io problems
         */
        int load(final int loadOffset) throws IOException {
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded("(load: ");
            }
            // resize buffer, if needed
            if (loadOffset == buffer_.length) {
                final int adjust = buffer_.length / 4;
                final char[] array = new char[buffer_.length + adjust];
                System.arraycopy(buffer_, 0, array, 0, length_);
                buffer_ = array;
            }
            // read a block of characters
            final int count = reader_.read(buffer_, loadOffset, buffer_.length - loadOffset);
            if (count == -1) {
                length_ = loadOffset;
                endReached_ = true;
            }
            else {
                length_ = count + loadOffset;
            }
            offset_ = loadOffset;
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded(")load: ", " -> " + count);
            }
            return count;
        }

        int loadWholeBuffer() throws IOException {
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded("(loadWholeBuffer: ");
            }
            // read a block of characters
            final int count = reader_.read(buffer_, 0, buffer_.length);
            if (count == -1) {
                length_ = 0;
                endReached_ = true;
            }
            else {
                length_ = count;
            }
            offset_ = 0;
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded(")loadWholeBuffer: ", " -> " + count);
            }
            return count;
        }

        // Reads a single character.
        int read() throws IOException {
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded("(read: ");
            }

            if (offset_ == length_) {
                if (endReached_) {
                    lastReadHitEnd_ = true;
                    return -1;
                }
                if (loadWholeBuffer() == -1) {
                    if (DEBUG_BUFFER) {
                        System.out.println(")read: -> -1");
                    }
                    lastReadHitEnd_ = true;
                    return -1;
                }
            }

            lastReadHitEnd_ = false;
            final char c = getNextChar();

            if (DEBUG_BUFFER) {
                debugBufferIfNeeded(")read: ", " -> " + c);
            }

            return c;
        }

        /**
         * Performs a non-destructive lookahead read of up to {@code len} characters,
         * filling {@code result} without advancing the current position. The offset,
         * column number, and character offset are all restored after the read, so
         * subsequent reads continue from the same position as before this call.
         *
         * <p>If EOF is reached before {@code len} characters have been read, the
         * result is shorter than requested; callers must check {@code result.length()}
         * rather than assuming it equals {@code len}.</p>
         *
         * <p>The {@code result} buffer is cleared before filling, so any previous
         * content is discarded. The caller is expected to pass a shared, reusable
         * {@link XMLString} instance to avoid allocation on every call.</p>
         *
         * @param result the buffer to fill with the lookahead characters; must not
         *               be null. Cleared before use.
         * @param len    the maximum number of characters to read
         * @throws IOException if an I/O error occurs while reading
         */
        void nextContent(final XMLString result, final int len) throws IOException {
            result.clear();

            // fast path: all requested chars are already in the buffer
            if (offset_ + len <= length_) {
                result.append(buffer_, offset_, len);
                return;
            }

            // slow path: need to load more data — save/restore position
            final int originalOffset = offset_;
            final int originalColumnNumber = columnNumber_;
            final int originalCharacterOffset = characterOffset_;

            for (int i = 0; i < len; i++) {
                if (offset_ == length_) {
                    if (load(length_) == -1) {
                        break;
                    }
                }
                final int c = read();
                if (c == -1) {
                    break;
                }
                result.append((char) c);
            }

            offset_ = originalOffset;
            columnNumber_ = originalColumnNumber;
            characterOffset_ = originalCharacterOffset;
        }

        // Reads a single character, preserving the old buffer content
        int readPreservingBufferContent() throws IOException {
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded("(readPreserving: ");
            }
            if (offset_ == length_) {
                if (load(length_) == -1) {
                    if (DEBUG_BUFFER) {
                        System.out.println(")readPreserving: -> -1");
                    }
                    return -1;
                }
            }
            final char c = getNextChar();
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded(")readPreserving: ", " -> " + c);
            }
            return c;
        }

        /** Prints the contents of the character buffer to standard out. */
        private void debugBufferIfNeeded(final String prefix) {
            debugBufferIfNeeded(prefix, "");
        }

        /** Prints the contents of the character buffer to standard out. */
        private void debugBufferIfNeeded(final String prefix, final String suffix) {
            System.out.print(prefix);
            System.out.print('[');
            System.out.print(length_);
            System.out.print(' ');
            System.out.print(offset_);
            if (length_ > 0) {
                System.out.print(" \"");
                for (int i = 0; i < length_; i++) {
                    if (i == offset_) {
                        System.out.print('^');
                    }
                    final char c = buffer_[i];
                    switch (c) {
                        case '\r':
                            System.out.print("\\r");
                            break;
                        case '\n':
                            System.out.print("\\n");
                            break;
                        case '\t':
                            System.out.print("\\t");
                            break;
                        case '"':
                            System.out.print("\\\"");
                            break;
                        default:
                            System.out.print(c);
                    }
                }
                if (offset_ == length_) {
                    System.out.print('^');
                }
                System.out.print('"');
            }
            System.out.print(']');
            System.out.print(suffix);
            System.out.println();
        }

        void setStream(final Reader inputStreamReader, final String encoding) {
            reader_ = inputStreamReader;
            offset_ = 0;
            length_ = 0;
            characterOffset_ = 0;
            lineNumber_ = 1;
            columnNumber_ = 1;
            encoding_ = encoding;
        }

        /**
         * Goes back, canceling the effect of the previous read() call.
         */
        void rewind() {
            if (lastReadHitEnd_) {
                // read() returned -1 and consumed nothing; going back would re-read the previous
                // character or, if the buffer was just reloaded, move before the start of the buffer
                lastReadHitEnd_ = false;
                return;
            }

            offset_--;
            characterOffset_--;
            columnNumber_--;
        }

        /**
         * Inserts the given text at the current position; the text is read next.
         * @param text the text to insert
         */
        void insert(final String text) {
            final int remaining = length_ - offset_;
            final char[] newBuffer = new char[Math.max(buffer_.length, text.length() + remaining)];
            text.getChars(0, text.length(), newBuffer, 0);
            System.arraycopy(buffer_, offset_, newBuffer, text.length(), remaining);
            buffer_ = newBuffer;
            offset_ = 0;
            length_ = text.length() + remaining;

            // The inserted text is not part of this entity: once it is read, the position has to be
            // the one before the insert. Subtract what reading the text adds; the column after the
            // last line break of the text is set in incLine().
            characterOffset_ -= text.length();
            int breaks = 0;
            int lastBreakEnd = -1;
            for (int i = 0; i < text.length(); i++) {
                final char c = text.charAt(i);
                if (c == '\n' || c == '\r') {
                    if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                        i++;
                    }
                    breaks++;
                    lastBreakEnd = i + 1;
                }
            }
            if (breaks == 0) {
                columnNumber_ -= text.length();
            }
            else {
                lineNumber_ -= breaks;
                insertedLineBreaks_ = breaks;
                columnAfterInsertedLineBreaks_ = columnNumber_ - (text.length() - lastBreakEnd);
            }
        }

        void rewind(final int i) {
            offset_ -= i;
            characterOffset_ -= i;
            columnNumber_ -= i;
        }

        void incLine() {
            incLine(1);
        }

        void incLine(final int nbLines) {
            lineNumber_ += nbLines;
            columnNumber_ = 1;
            if (insertedLineBreaks_ > 0) {
                insertedLineBreaks_ -= nbLines;
                if (insertedLineBreaks_ == 0) {
                    // the last line break of the inserted text: continue with the column before the insert
                    columnNumber_ = columnAfterInsertedLineBreaks_;
                }
                else if (insertedLineBreaks_ < 0) {
                    // the line breaks continue after the inserted text, the column is 1
                    insertedLineBreaks_ = 0;
                }
            }
        }

        public int getLineNumber() {
            return lineNumber_;
        }

        int getColumnNumber() {
            return columnNumber_;
        }

        int getCharacterOffset() {
            return characterOffset_;
        }

        // Returns true if the specified text is present (case-insensitive) and is skipped.
        // for performance reasons you have to provide the specified text in uppercase
        boolean skip(final String expectedInUpperCase) throws IOException {
            final int length = expectedInUpperCase != null ? expectedInUpperCase.length() : 0;
            for (int i = 0; i < length; i++) {
                if (offset_ == length_) {
                    System.arraycopy(buffer_, offset_ - i, buffer_, 0, i);
                    if (load(i) == -1) {
                        offset_ = 0;
                        return false;
                    }
                }
                final char c0 = expectedInUpperCase.charAt(i);
                final char c1 = Character.toUpperCase(getNextChar());
                if (c0 != c1) {
                    rewind(i + 1);
                    return false;
                }
            }
            return true;
        }

        // Skips markup.
        boolean skipMarkup(final boolean balance) throws IOException {
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded("(skipMarkup: ");
            }
            int depth = 1;
            boolean slashgt = false;
            OUTER: while (true) {
                if (offset_ == length_) {
                    if (loadWholeBuffer() == -1) {
                        break OUTER;
                    }
                }
                while (hasNext()) {
                    char c = getNextChar();
                    if (balance && c == '<') {
                        depth++;
                    }
                    else if (c == '>') {
                        depth--;
                        if (depth == 0) {
                            break OUTER;
                        }
                    }
                    else if (c == '/') {
                        if (offset_ == length_) {
                            if (loadWholeBuffer() == -1) {
                                break OUTER;
                            }
                        }
                        c = getNextChar();
                        if (c == '>') {
                            slashgt = true;
                            depth--;
                            if (depth == 0) {
                                break OUTER;
                            }
                        }
                        else {
                            rewind();
                        }
                    }
                    else if (c == '\r' || c == '\n') {
                        skipNewlines(c);
                    }
                }
            }
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded(")skipMarkup: ", " -> " + slashgt);
            }
            return slashgt;
        }

        // Skips whitespace.
        boolean skipSpaces() throws IOException {
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded("(skipSpaces: ");
            }
            boolean spaces = false;
            while (true) {
                if (offset_ == length_) {
                    if (loadWholeBuffer() == -1) {
                        break;
                    }
                }

                final char[] buf = buffer_;
                int pos = offset_;
                final int len = length_;
                while (pos < len) {
                    final char ch = buf[pos];
                    if (ch != ' ' && ch != '\t' && ch != '\f') {
                        break;
                    }
                    pos++;
                }
                if (pos > offset_) {
                    spaces = true;
                    consumeTo(pos);
                    if (pos == len) {
                        continue;
                    }
                }

                final char c = buf[pos];
                if (c == '\n' || c == '\r') {
                    spaces = true;
                    offset_ = pos + 1;
                    characterOffset_++;
                    columnNumber_++;
                    skipNewlines(c);
                }
                else {
                    break;
                }
            }
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded(")skipSpaces: ", " -> " + spaces);
            }
            return spaces;
        }

        // Skips newlines and returns the number of newlines skipped.
        int skipNewlines() throws IOException {
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded("(skipNewlines: ");
            }

            if (offset_ == length_) {
                if (loadWholeBuffer() == -1) {
                    if (DEBUG_BUFFER) {
                        debugBufferIfNeeded(")skipNewlines: ");
                    }
                    return 0;
                }
            }
            char c = getCurrentChar();
            if (c != '\n' && c != '\r') {
                if (DEBUG_BUFFER) {
                    debugBufferIfNeeded(")skipNewlines: ", " -> 0");
                }
                return 0;
            }

            int newlines = 0;
            do {
                c = getCurrentChar(); // peek, no advance
                if (c == '\n') {
                    newlines++;
                    // move forward
                    offset_++;
                    characterOffset_++;
                    columnNumber_++;

                    if (offset_ == length_) {
                        offset_ = newlines;
                        if (load(newlines) == -1) {
                            break;
                        }
                    }
                }
                else if (c == '\r') {
                    newlines++;
                    // move forward
                    offset_++;
                    characterOffset_++;
                    columnNumber_++;

                    if (offset_ == length_) {
                        offset_ = newlines;
                        if (load(newlines) == -1) {
                            break;
                        }
                    }

                    // \r\n pair: consume the \n
                    if (getCurrentChar() == '\n') {
                        // move forward
                        offset_++;
                        characterOffset_++;
                        columnNumber_++;
                    }
                }
                else {
                    break;
                }
            }
            while (offset_ < length_ - 1);

            incLine(newlines);

            if (DEBUG_BUFFER) {
                debugBufferIfNeeded(")skipNewlines: ", " -> " + newlines);
            }
            return newlines;
        }

        // Skips newlines and returns the number of newlines skipped.
        int skipNewlines(final int lastChar) throws IOException {
            if (DEBUG_BUFFER) {
                debugBufferIfNeeded("(skipNewlines(" + lastChar + "): ");
            }

            int newlines = 0;
            if (lastChar == '\n') {
                newlines++;
            }
            else if (lastChar == '\r') {
                newlines++;
                // \r\n pair: consume the \n if present
                if (offset_ == length_) {
                    if (loadWholeBuffer() == -1) {
                        incLine(newlines);
                        return newlines;
                    }
                }
                if (getCurrentChar() == '\n') {
                    // move forward
                    offset_++;
                    characterOffset_++;
                    columnNumber_++;
                }
            }
            else {
                return 0;
            }

            // consume any further consecutive newlines
            while (true) {
                if (offset_ == length_) {
                    if (loadWholeBuffer() == -1) {
                        break;
                    }
                }

                final char c = getCurrentChar(); // peek, no advance
                if (c == '\n') {
                    newlines++;
                    // move forward
                    offset_++;
                    characterOffset_++;
                    columnNumber_++;
                }
                else if (c == '\r') {
                    newlines++;
                    // move forward
                    offset_++;
                    characterOffset_++;
                    columnNumber_++;

                    // \r\n pair: consume the \n
                    if (offset_ == length_) {
                        if (loadWholeBuffer() == -1) {
                            break;
                        }
                    }
                    if (getCurrentChar() == '\n') {
                        // consume
                        offset_++;
                        characterOffset_++;
                        columnNumber_++;
                    }
                }
                else {
                    // non-newline: leave it unconsumed
                    break;
                }
            }

            incLine(newlines);

            if (DEBUG_BUFFER) {
                debugBufferIfNeeded(")skipNewlines: ", " -> " + newlines);
            }
            return newlines;
        }
    }

    /*
     * Script parsing states based on https://html.spec.whatwg.org/multipage/parsing.html#script-data-state
     */
    private enum ScanScriptState {
        /** Script data state. */
        DATA,
        /** Script data escaped state. */
        ESCAPED,
        /** Script data escaped less-than sign state. */
        ESCAPED_LT,
        /** Script data double escaped state. */
        DOUBLE_ESCAPED,
        /** Script data double escaped less-than sign state. */
        DOUBLE_ESCAPED_LT,
    }

    /**
     * The primary HTML document scanner.
     */
    public class ContentScanner implements Scanner {

        /** The attribute names of the current start tag, to find duplicates. */
        private final FastNameSet attributeNames_ = new FastNameSet();

        /** A qualified name. */
        private final QName qName_ = new QName();

        /** Attributes. */
        private final XMLAttributesImpl attributes_ = new XMLAttributesImpl();
        private String scanStartElement_;

        /** Scan. */
        @Override
        public int scan(final boolean complete) throws IOException {
            boolean next;
            do {
                next = false;
                switch (fScannerState) {
                    case STATE_CONTENT: {
                        fBeginLineNumber = fCurrentEntity.getLineNumber();
                        fBeginColumnNumber = fCurrentEntity.getColumnNumber();
                        fBeginCharacterOffset = fCurrentEntity.getCharacterOffset();
                        final int c = fCurrentEntity.read();
                        if (c == -1) {
                            eof();
                            continue;
                        }
                        if (c == '<') {
                            setScannerState(STATE_MARKUP_BRACKET);
                            next = true;
                        }
                        else if (c == '&') {
                            tokenStart(1);
                            try {
                                scanEntityRef(fStringBuffer, null, true);
                            }
                            finally {
                                tokenEnd();
                            }
                        }
                        else {
                            fCurrentEntity.rewind();
                            scanCharacters();
                        }
                        break;
                    }
                    case STATE_MARKUP_BRACKET: {
                        // the start tag only, the content that follows it is not part of the token
                        int scanStartElement = NO_START_TAG;
                        tokenStart(1);
                        try {
                            final int c = fCurrentEntity.read();
                            if (c == -1) {
                                if (fReportErrors_) {
                                    fErrorReporter.reportError("HTML1003", null);
                                }
                                if (fElementCount >= fElementDepth) {
                                    fStringBuffer.clearAndAppend('<');
                                    fDocumentHandler.characters(fStringBuffer, null);
                                }
                                eof();
                                continue;
                            }
                            if (c == '!') {
                                // process some strange self closing comments first
                                if (fCurrentEntity.skip("--->")
                                        || fCurrentEntity.skip("-->")
                                        || fCurrentEntity.skip("->")
                                        || fCurrentEntity.skip(">")) {
                                    // using EMPTY here is slightly dangerous but a review showed
                                    // that all implementations of comment() only read the data
                                    // never do anything else with it, so safe for now
                                    fDocumentHandler.comment(XMLString.EMPTY, locationAugs(fCurrentEntity));
                                }
                                else if (fCurrentEntity.skip("-!>")) {
                                    final XMLString str = new XMLString();
                                    str.append("-!");
                                    fDocumentHandler.comment(str, locationAugs(fCurrentEntity));
                                }
                                else if (fCurrentEntity.skip("--")) {
                                    if (SCAN_EOF == scanComment()) {
                                        eof();
                                        continue;
                                    }
                                }
                                else if (fCurrentEntity.skip("[CDATA[")) {
                                    if (SCAN_EOF == scanCDATA()) {
                                        eof();
                                        continue;
                                    }
                                }
                                else if (fCurrentEntity.skip("DOCTYPE")) {
                                    if (SCAN_EOF == scanDoctype()) {
                                        eof();
                                        continue;
                                    }
                                }
                                else {
                                    if (fReportErrors_) {
                                        fErrorReporter.reportError("HTML1002", null);
                                    }
                                    fCurrentEntity.skipMarkup(true);
                                }
                            }
                            else if (c == '?') {
                                if (SCAN_EOF == scanPI()) {
                                    eof();
                                    continue;
                                }
                            }
                            else if (c == '/') {
                                scanEndElement();
                            }
                            else {
                                fCurrentEntity.rewind();
                                fElementCount++;
                                fSingleBoolean[0] = false;

                                scanStartElement = scanStartElement(fSingleBoolean);
                            }
                        }
                        finally {
                            tokenEnd();
                        }

                        if (scanStartElement != NO_START_TAG) {
                            if (SCAN_EOF == scanStartElement) {
                                eof();
                                continue;
                            }

                            fBeginLineNumber = fCurrentEntity.getLineNumber();
                            fBeginColumnNumber = fCurrentEntity.getColumnNumber();
                            fBeginCharacterOffset = fCurrentEntity.getCharacterOffset();

                            if (SCAN_OK == scanStartElement && scanStartElement_ != null) {
                                final String ename = scanStartElement_;
                                // the balancer closes the element, so the content must not be scanned as raw text
                                final boolean selfClosed = fSingleBoolean[0] && fAllowSelfclosingTags_;
                                final Element elem =
                                        htmlConfiguration_.getHtmlElements().getElement(ename, null);
                                if (elem != null) {
                                    switch (elem.code) {
                                        case HTMLElements.SCRIPT:
                                            if (!fAllowSelfclosingScript_) {
                                                setScanner(fScriptScanner);
                                                setScannerState(STATE_CONTENT);
                                                return Scanner.MORE;
                                            }
                                            break;
                                        case HTMLElements.IFRAME:
                                            if (!fAllowSelfclosingIframe_) {
                                                scanUntilEndTag("/iframe");
                                            }
                                            break;
                                        case HTMLElements.NOSCRIPT:
                                            if (!selfClosed && !fParseNoScriptContent_) {
                                                scanUntilEndTag("/noscript");
                                            }
                                            break;
                                        case HTMLElements.NOFRAMES:
                                            if (!selfClosed) {
                                                scanUntilEndTag("/noframes");
                                            }
                                            break;
                                        case HTMLElements.NOEMBED:
                                            if (!selfClosed) {
                                                scanUntilEndTag("/noembed");
                                            }
                                            break;
                                        case HTMLElements.TITLE:
                                            // title inside svg is not raw text
                                            if (!htmlConfiguration_.getTagBalancer().isSvgOpen()
                                                    && !selfClosed && elem.isSpecial()) {
                                                setScanner(fSpecialScanner.setElementName(ename, elem.lowercaseName));
                                                setScannerState(STATE_CONTENT);
                                                return Scanner.MORE;
                                            }
                                            break;
                                        case HTMLElements.PLAINTEXT:
                                            if (!selfClosed) {
                                                setScanner(fPlainTextScanner);
                                            }
                                            break;
                                        default:
                                            if (!selfClosed && elem.isSpecial()) {
                                                setScanner(fSpecialScanner.setElementName(ename, elem.lowercaseName));
                                                setScannerState(STATE_CONTENT);
                                                return Scanner.MORE;
                                            }
                                            break;
                                    }
                                }
                            }
                        }
                        setScannerState(STATE_CONTENT);
                        break;
                    }
                    case STATE_START_DOCUMENT: {
                        startDocument();
                        setScannerState(STATE_CONTENT);
                        break;
                    }
                    case STATE_END_DOCUMENT: {
                        endDocument();
                        return Scanner.DONE;
                    }
                    default: {
                        throw new IllegalStateException("unknown scanner state: " + fScannerState);
                    }
                }

                if (fScanner != this) {
                    // e.g. plaintext or the incremental evaluation continues inside a raw text element
                    return Scanner.MORE;
                }
            }
            while (next || complete);
            return Scanner.MORE;
        }

        private void eof() {
            if (fCurrentEntityStack.isEmpty() || isIncrementalEntity()) {
                setScannerState(STATE_END_DOCUMENT);
            }
            else {
                fCurrentEntity = fCurrentEntityStack.pop();
            }
        }

        /**
         * Scans the content of &lt;iframe&gt;, &lt;noscript&gt;, &lt;noframes&gt; or &lt;noembed&gt;
         * up to the end tag as plain text; it doesn't get parsed. Used for iframe unless
         * self-closing iframes are allowed, for noscript only when the feature
         * {@link HTMLScanner#PARSE_NOSCRIPT_CONTENT} is false, and for noscript, noframes
         * and noembed only if the start tag is not self-closed.
         *
         * @param tagNameWithLeadingSlash the tag for which content is scanned (one of "/noscript",
         *                "/noframes", "/noembed", "/iframe")
         * @throws IOException on error
         */
        private void scanUntilEndTag(final String tagNameWithLeadingSlash) throws IOException {
            fScanUntilEndTag.clear();

            final int lengthToScan = tagNameWithLeadingSlash.length() + 1;
            final CurrentEntity entity = fCurrentEntity;

            while (true) {
                final char[] buf = entity.buffer_;
                final int start = entity.offset_;
                final int end = entity.length_;
                int i = start;
                while (i < end) {
                    final char ch = buf[i];
                    if (ch == '<' || ch == '\n' || ch == '\r' || ch == 0) {
                        break;
                    }
                    i++;
                }
                if (i > start) {
                    fScanUntilEndTag.append(buf, start, i - start);
                    entity.consumeTo(i);
                }

                final int c = entity.read();
                if (c == -1) {
                    break;
                }
                if (c == '<') {
                    entity.nextContent(fNextContent, lengthToScan);
                    if (fNextContent.length() >= lengthToScan
                            && fNextContent.startsWithLowerCase(tagNameWithLeadingSlash)
                            && isEndTagNameTerminator(fNextContent.unsafeCharAt(lengthToScan - 1))) {
                        entity.rewind();
                        break;
                    }
                }
                if (c == '\n' || c == '\r') {
                    final int newlines = entity.skipNewlines(c);
                    for (int n = 0; n < newlines; n++) {
                        fScanUntilEndTag.append('\n');
                    }
                }
                else if (c == 0) {
                    fScanUntilEndTag.appendReplacementChar();
                }
                else if (!fScanUntilEndTag.appendCodePoint(c)) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                    }
                }
            }
            if (fScanUntilEndTag.length() > 0) {
                fDocumentHandler.characters(fScanUntilEndTag, locationAugs(entity));
            }
        }

        /**
         * Scans characters (text content) and sends them to the document handler.
         *
         * @throws IOException in case of io problems
         */
        protected void scanCharacters() throws IOException {
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded("(scanCharacters: ");
            }
            final CurrentEntity entity = fCurrentEntity;
            fStringBuffer.clear();
            while (true) {
                final int newlines = entity.skipNewlines();
                if (newlines == 0 && entity.offset_ == entity.length_) {
                    if (DEBUG_BUFFER) {
                        entity.debugBufferIfNeeded(")scanCharacters: ");
                    }
                    break;
                }

                final char[] buf = entity.buffer_;
                int pos = entity.offset_;
                final int len = entity.length_;
                final int offset = pos - newlines;
                if (newlines > 0) {
                    for (int i = offset; i < pos; i++) {
                        buf[i] = '\n';
                    }
                }

                int sliceStart = offset;
                while (pos < len) {
                    final char c = buf[pos];
                    if (c == '<' || c == '&' || c == '\n' || c == '\r') {
                        // leave it unconsumed, no rewind needed
                        break;
                    }
                    if (c == 0) {
                        // the tree construction ignores U+0000 in body text: flush what we have and skip the character
                        if (pos > sliceStart && fElementCount >= fElementDepth) {
                            fStringBuffer.append(buf, sliceStart, pos - sliceStart);
                        }
                        pos++;
                        sliceStart = pos;
                        continue;
                    }
                    pos++;
                }
                entity.consumeTo(pos);
                if (pos > sliceStart && fElementCount >= fElementDepth) {
                    if (DEBUG_CALLBACKS) {
                        final XMLString xmlString = new XMLString(buf, sliceStart, pos - sliceStart);
                        System.out.println("characters(" + xmlString + ")");
                    }
                    fStringBuffer.append(buf, sliceStart, pos - sliceStart);
                }

                if (DEBUG_BUFFER) {
                    entity.debugBufferIfNeeded(")scanCharacters: ");
                }

                if (pos < len) {
                    final char next = buf[pos];
                    if (next == '&' || next == '<') {
                        break;
                    }
                }
                else if (pos == buf.length) {
                    break;
                }
            }

            if (fStringBuffer.length() != 0) {
                if (fByteStream != null && fElementDepth == -1 && !isHtmlWhitespace(fStringBuffer)) {
                    // text that is not whitespace ends the head (HTML spec, "in head" insertion mode)
                    endOfHead();
                }
                fDocumentHandler.characters(fStringBuffer, locationAugs(entity));
            }
        }

        /**
         * Scans a CDATA section.
         *
         * @return SCAN_OK, or SCAN_EOF if the input ended inside the section
         * @throws IOException in case of io problems
         */
        protected int scanCDATA() throws IOException {
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded("(scanCDATA: ");
            }
            fStringBuffer.clear();
            if (fCDATASections_) {
                if (fElementCount >= fElementDepth) {
                    if (DEBUG_CALLBACKS) {
                        System.out.println("startCDATA()");
                    }
                    fDocumentHandler.startCDATA(locationAugs(fCurrentEntity));
                }
            }
            else {
                fStringBuffer.append("[CDATA[");
            }
            final int scanCData = scanCDataContent(fStringBuffer);

            if (fElementCount >= fElementDepth) {
                if (fCDATASections_) {
                    if (DEBUG_CALLBACKS) {
                        System.out.println("characters(" + fStringBuffer + ")");
                    }
                    fDocumentHandler.characters(fStringBuffer, locationAugs(fCurrentEntity));
                    if (DEBUG_CALLBACKS) {
                        System.out.println("endCDATA()");
                    }
                    fDocumentHandler.endCDATA(locationAugs(fCurrentEntity));
                }
                else {
                    if (DEBUG_CALLBACKS) {
                        System.out.println("comment(" + fStringBuffer + ")");
                    }
                    fDocumentHandler.comment(fStringBuffer, locationAugs(fCurrentEntity));
                }
            }
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded(")scanCDATA: ");
            }

            return scanCData;
        }

        /**
         * Scans a comment.
         *
         * @return SCAN_OK, or SCAN_EOF if the input ended inside the comment
         * @throws IOException in case of io problems
         */
        protected int scanComment() throws IOException {
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded("(scanComment: ");
            }

            fScanComment.clear();
            final int scanComment = scanCommentContent(fScanComment);
            if (fElementCount >= fElementDepth) {
                if (DEBUG_CALLBACKS) {
                    System.out.println("comment(" + fScanComment + ")");
                }
                fDocumentHandler.comment(fScanComment, locationAugs(fCurrentEntity));
            }
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded(")scanComment: ");
            }

            return scanComment;
        }

        /**
         * Scans comment content.
         *
         * @param buffer the buffer for the content
         * @return SCAN_OK, or SCAN_EOF if the input ended inside the comment
         * @throws IOException in case of io problems
         */
        protected int scanCommentContent(final XMLString buffer) throws IOException {
            final CurrentEntity entity = fCurrentEntity;
            int c;
            while (true) {
                final char[] buf = entity.buffer_;
                final int start = entity.offset_;
                final int end = entity.length_;
                int i = start;
                while (i < end) {
                    final char ch = buf[i];
                    if (ch == '-' || ch == '\n' || ch == '\r' || ch == 0) {
                        break;
                    }
                    i++;
                }
                if (i > start) {
                    buffer.append(buf, start, i - start);
                    entity.consumeTo(i);
                }

                c = entity.read();
                if (c == -1) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1007", null);
                    }
                    return SCAN_EOF;
                }

                if (c == '-') {
                    int count = 1;
                    while (true) {
                        c = entity.read();
                        if (c == '-') {
                            count++;
                            continue;
                        }
                        break;
                    }
                    if (c == -1) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1007", null);
                        }
                        break;
                    }
                    if (count < 2) {
                        buffer.append('-');
                        entity.rewind();
                        continue;
                    }

                    if (c == '!') {
                        c = entity.read();
                        if (c == -1) {
                            if (fReportErrors_) {
                                fErrorReporter.reportError("HTML1007", null);
                            }
                            return SCAN_EOF;
                        }

                        if (c == '>') {
                            for (int n = 0; n < count - 2; n++) {
                                buffer.append('-');
                            }
                            break;
                        }

                        for (int n = 0; n < count; n++) {
                            buffer.append('-');
                        }
                        buffer.append('!');
                        entity.rewind();
                        continue;
                    }

                    if (c == '>') {
                        for (int n = 0; n < count - 2; n++) {
                            buffer.append('-');
                        }
                        break;
                    }

                    for (int n = 0; n < count; n++) {
                        buffer.append('-');
                    }
                    entity.rewind();
                    continue;
                }
                else if (c == '\n' || c == '\r') {
                    final int newlines = entity.skipNewlines(c);
                    for (int n = 0; n < newlines; n++) {
                        buffer.append('\n');
                    }
                    continue;
                }
                else if (c == 0) {
                    buffer.appendReplacementChar();
                    continue;
                }

                if (!buffer.appendCodePoint(c)) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                    }
                }
            }

            return c == -1 ? SCAN_EOF : SCAN_OK;
        }

        /**
         * Scans CDATA content.
         *
         * @param xmlString the buffer for the content
         * @return SCAN_OK, or SCAN_EOF if the input ended inside the section
         * @throws IOException in case of io problems
         */
        protected int scanCDataContent(final XMLString xmlString) throws IOException {
            final CurrentEntity entity = fCurrentEntity;
            final boolean earlyClosing = fCDATAEarlyClosing_;
            int c;
            while (true) {
                final char[] buf = entity.buffer_;
                final int start = entity.offset_;
                final int end = entity.length_;
                int i = start;
                while (i < end) {
                    final char ch = buf[i];
                    if (ch == ']' || (earlyClosing && ch == '>') || ch == '\n' || ch == '\r' || ch == 0) {
                        break;
                    }
                    i++;
                }
                if (i > start) {
                    xmlString.append(buf, start, i - start);
                    entity.consumeTo(i);
                }

                c = entity.read();
                if (c == -1) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1007", null);
                    }
                    break;
                }

                if (c == ']') {
                    int count = 1;
                    while (true) {
                        c = entity.read();
                        if (c == ']') {
                            count++;
                            continue;
                        }
                        break;
                    }
                    if (c == -1) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1007", null);
                        }
                        // the brackets are content, the section is not closed
                        for (int n = 0; n < count; n++) {
                            xmlString.append(']');
                        }
                        break;
                    }
                    if (count < 2) {
                        xmlString.append(']');
                        entity.rewind();
                        continue;
                    }
                    if (c != '>') {
                        for (int n = 0; n < count; n++) {
                            xmlString.append(']');
                        }
                        entity.rewind();
                        continue;
                    }
                    // "]]>" ends the section; as a comment the "]]" is part of the text
                    final int brackets = fCDATASections_ ? count - 2 : count;
                    for (int n = 0; n < brackets; n++) {
                        xmlString.append(']');
                    }
                    break;
                }
                else if (earlyClosing && c == '>') {
                    // don't add the ]] to the buffer
                    return SCAN_OK;
                }
                else if (c == '\n' || c == '\r') {
                    final int newlines = entity.skipNewlines(c);
                    for (int n = 0; n < newlines; n++) {
                        xmlString.append('\n');
                    }
                    continue;
                }
                else if (c == 0) {
                    xmlString.appendReplacementChar();
                    continue;
                }
                if (!xmlString.appendCodePoint(c)) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                    }
                }
            }

            return c == -1 ? SCAN_EOF : SCAN_OK;
        }

        /**
         * Scans a processing instruction.
         *
         * @return SCAN_OK, or SCAN_EOF if the input ended inside it
         * @throws IOException in case of io problems
         */
        protected int scanPI() throws IOException {
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded("(scanPI: ");
            }
            if (fReportErrors_) {
                fErrorReporter.reportWarning("HTML1008", null);
            }

            // scan processing instruction
            final String target = scanName(true, fNamesElems);
            if (target != null && !"xml".equalsIgnoreCase(target)) {
                int c;
                while (true) {
                    c = fCurrentEntity.read();
                    if (c == -1) {
                        break;
                    }
                    if (c == '\r' || c == '\n') {
                        if (c == '\r') {
                            c = fCurrentEntity.read();
                            if (c == -1) {
                                break;
                            }
                            if (c != '\n') {
                                fCurrentEntity.rewind();
                            }
                        }
                        fCurrentEntity.incLine();
                        continue;
                    }
                    if (c != ' ' && c != '\t') {
                        fCurrentEntity.rewind();
                        break;
                    }
                }
                fStringBuffer.clear();
                while (true) {
                    c = fCurrentEntity.read();
                    if (c == -1) {
                        break;
                    }
                    if (c == '?' || c == '/') {
                        final char c0 = (char) c;
                        c = fCurrentEntity.read();
                        if (c == -1 || c == '>') {
                            break;
                        }
                        fStringBuffer.append(c0);
                        fCurrentEntity.rewind();
                        continue;
                    }
                    else if (c == '\r' || c == '\n') {
                        fStringBuffer.append('\n');
                        if (c == '\r') {
                            c = fCurrentEntity.read();
                            if (c == -1) {
                                break;
                            }
                            if (c != '\n') {
                                fCurrentEntity.rewind();
                            }
                        }
                        fCurrentEntity.incLine();
                        continue;
                    }
                    else if (c == '>') {
                        // invalid processing instruction, handle as comment
                        fStringBuffer.append(target);
                        fDocumentHandler.comment(fStringBuffer, locationAugs(fCurrentEntity));
                        return SCAN_OK;
                    }
                    else if (c == 0) {
                        fStringBuffer.appendReplacementChar();
                    }
                    else if (!fStringBuffer.appendCodePoint(c)) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                        }
                    }
                }
                fDocumentHandler.processingInstruction(target, fStringBuffer, locationAugs(fCurrentEntity));

                return c == -1 ? SCAN_EOF : SCAN_OK;
            }

            // scan xml/text declaration
            final int beginLineNumber = fBeginLineNumber;
            final int beginColumnNumber = fBeginColumnNumber;
            final int beginCharacterOffset = fBeginCharacterOffset;
            attributes_.removeAllAttributes();
            int aindex = 0;

            int scanAttribute = scanAttribute(attributes_, fSingleBoolean);
            while (SCAN_OK == scanAttribute) {
                // if we haven't scanned a value, remove the entry as values have special
                // signification
                if (attributes_.getValue(aindex).isEmpty()) {
                    attributes_.removeAttributeAt(aindex);
                }
                else {
                    attributes_.getName(aindex, qName_);
                    qName_.setRawname(qName_.getRawname().toLowerCase(Locale.ROOT));
                    attributes_.setName(aindex, qName_);
                    aindex++;
                }
                scanAttribute = scanAttribute(attributes_, fSingleBoolean);
            }

            if (SCAN_EOF == scanAttribute) {
                return SCAN_EOF;
            }

            final String version = attributes_.getValue("version");
            final String encoding = attributes_.getValue("encoding");
            final String standalone = attributes_.getValue("standalone");

            // if the encoding is successfully changed, the stream will be processed again
            // with the right encoding and we will come here again but without need to change
            // the encoding
            final boolean xmlDeclNow = fIgnoreSpecifiedCharset_ || !changeEncoding(encoding);
            if (xmlDeclNow) {
                fBeginLineNumber = beginLineNumber;
                fBeginColumnNumber = beginColumnNumber;
                fBeginCharacterOffset = beginCharacterOffset;
                fDocumentHandler.xmlDecl(version, encoding, standalone, locationAugs(fCurrentEntity));
            }

            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded(")scanPI: ");
            }

            return SCAN_OK;
        }

        /**
         * Scans a start element.
         *
         * @param empty Is used for a second return value to indicate whether the start
         *              element tag is empty (e.g. "/&gt;").
         * @return SCAN_OK if a start tag was scanned, SCAN_NONE if there is no element name
         *         (the '&lt;' is text), SCAN_EOF if the input ended inside the tag
         * @throws IOException in case of io problems
         */
        protected int scanStartElement(final boolean[] empty) throws IOException {
            scanStartElement_ = scanTagName();
            final int length = scanStartElement_ != null ? scanStartElement_.length() : 0;
            if (length == 0) {
                if (fReportErrors_) {
                    fErrorReporter.reportError("HTML1009", null);
                }
                if (fElementCount >= fElementDepth) {
                    fStringBuffer.clearAndAppend('<');
                    fDocumentHandler.characters(fStringBuffer, null);
                }
                return SCAN_NONE;
            }
            if (attributes_.getLength() != 0) {
                attributes_.removeAllAttributes();
            }
            final int beginLineNumber = fBeginLineNumber;
            final int beginColumnNumber = fBeginColumnNumber;
            final int beginCharacterOffset = fBeginCharacterOffset;

            // a browser keeps the first of several attributes with the same name
            attributeNames_.clear();
            int checked = 0;
            int scanAttribute;
            do {
                scanAttribute = scanAttribute(attributes_, empty);
                final int count = attributes_.getLength();
                if (count > checked) {
                    // scanAttribute() sets qName_ to the name of the attribute it adds
                    final String name = qName_.getRawname();
                    if (!attributeNames_.add(name)) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1017", new Object[] {name});
                        }
                        attributes_.removeAttributeAt(count - 1);
                    }
                    checked = attributes_.getLength();
                }
            }
            while (SCAN_OK == scanAttribute);

            if (SCAN_EOF == scanAttribute) {
                return SCAN_EOF;
            }

            fBeginLineNumber = beginLineNumber;
            fBeginColumnNumber = beginColumnNumber;
            fBeginCharacterOffset = beginCharacterOffset;
            if (fElementDepth == -1) {
                if (fByteStream != null) {
                    final String enameLC = (fNamesElems == NAMES_LOWERCASE)
                                                ? scanStartElement_
                                                : scanStartElement_.toLowerCase(Locale.ROOT);

                    if (!fIgnoreSpecifiedCharset_ && "meta".equals(enameLC)) {
                        if (DEBUG_CHARSET) {
                            System.out.println("+++ <META>");
                        }
                        final String httpEquiv = getValue(attributes_, "http-equiv");
                        if ("content-type".equalsIgnoreCase(httpEquiv)) {
                            if (DEBUG_CHARSET) {
                                System.out.println("+++ @content-type: \"" + httpEquiv + '"');
                            }
                            String content = getValue(attributes_, "content");
                            if (content != null) {
                                content = removeSpaces(content);
                                final int index1 = content.toLowerCase(Locale.ROOT).indexOf("charset=");
                                if (index1 != -1) {
                                    final int index2 = content.indexOf(';', index1);
                                    String charset = index2 != -1 ? content.substring(index1 + 8, index2)
                                            : content.substring(index1 + 8);
                                    if (charset.length() >= 2) {
                                        final char first = charset.charAt(0);
                                        if ((first == '\'' || first == '"')
                                                && charset.charAt(charset.length() - 1) == first) {
                                            charset = charset.substring(1, charset.length() - 1);
                                        }
                                    }
                                    changeEncoding(charset);
                                }
                            }
                        }
                        else {
                            final String metaCharset = getValue(attributes_, "charset");
                            if (metaCharset != null) {
                                changeEncoding(metaCharset);
                            }
                        }
                    }
                    else if ("body".equals(enameLC)) {
                        endOfHead();
                    }
                    else {
                        final HTMLElements.Element element =
                                htmlConfiguration_.getHtmlElements().getElementLC(enameLC, null);
                        if (element == null // unknown has body as parent
                                || (element.parent != null
                                    && element.parent.length > 0
                                    && element.parent[0].code == HTMLElements.BODY)) {
                            endOfHead();
                        }
                    }
                }
            }

            if (fElementCount >= fElementDepth) {
                qName_.setValues(null, scanStartElement_, scanStartElement_, null);
                if (DEBUG_CALLBACKS) {
                    System.out.println("startElement(" + qName_ + ',' + attributes_ + ")");
                }
                if (empty[0] && !(fNamesElems == NAMES_LOWERCASE
                                    ? "br".equals(scanStartElement_)
                                    : "br".equalsIgnoreCase(scanStartElement_))) {
                    fDocumentHandler.emptyElement(qName_, attributes_, locationAugs(fCurrentEntity));
                }
                else {
                    fDocumentHandler.startElement(qName_, attributes_, locationAugs(fCurrentEntity));
                }
            }
            return SCAN_OK;
        }

        /**
         * Removes all whitespaces from the string.
         */
        private String removeSpaces(final String content) {
            StringBuilder sb = null;
            for (int i = content.length() - 1; i >= 0; --i) {
                if (isHtmlWhitespace(content.charAt(i))) {
                    if (sb == null) {
                        sb = new StringBuilder(content);
                    }
                    sb.deleteCharAt(i);
                }
            }
            return (sb == null) ? content : sb.toString();
        }

        /**
         * Tries to change the encoding used to read the input stream to the specified
         * one.
         *
         * @param charset the charset that should be used
         * @return <code>true</code> when the encoding has been changed
         */
        private boolean changeEncoding(String charset) {
            if (charset == null || fByteStream == null) {
                return false;
            }
            if (!fByteStream.canPlayback()) {
                // more than MAX_PLAYBACK_BYTES were read, the beginning can't be decoded again
                if (fReportErrors_) {
                    fErrorReporter.reportError("HTML1018",
                            new Object[] {charset.trim(), String.valueOf(fMaxPlaybackBytes_)});
                }
                fByteStream = null;
                return false;
            }
            charset = charset.trim();
            boolean encodingChanged = false;
            try {
                String javaEncoding = fEncodingTranslator.encodingNameFromLabel(charset);
                if (DEBUG_CHARSET) {
                    System.out.println("+++ ianaEncoding: " + charset);
                    System.out.println("+++ javaEncoding: " + javaEncoding);
                }
                if (javaEncoding == null
                        || (!StandardEncodingTranslator.REPLACEMENT.equalsIgnoreCase(javaEncoding)
                                && !Charset.isSupported(javaEncoding))) {
                    javaEncoding = charset;
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1001", new Object[] {charset});
                    }
                }
                // HTML5 §13.2.3.4: a <meta> charset declaring UTF-16BE/LE/UTF-16 maps to UTF-8
                if ("utf-16".equalsIgnoreCase(javaEncoding)
                        || "utf-16le".equalsIgnoreCase(javaEncoding)
                        || "utf-16be".equalsIgnoreCase(javaEncoding)) {
                    javaEncoding = "UTF-8";
                }

                if (!javaEncoding.equals(fJavaEncoding)) {
                    if (StandardEncodingTranslator.REPLACEMENT.equalsIgnoreCase(javaEncoding)) {
                        fJavaEncoding = javaEncoding;
                        // use a simple string reader to implement the charset
                        fCurrentEntity.setStream(new StringReader("\uFFFD"), javaEncoding);
                        fByteStream.playback();
                        // start from the beginning, without re-using the nodes already parsed
                        fElementDepth = 0;
                        fElementCount = 0;
                        encodingChanged = true;
                    }
                    else if (!isEncodingCompatible(javaEncoding, fJavaEncoding)) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1015", new Object[] {javaEncoding, fJavaEncoding});
                        }
                    }
                    // change the charset
                    else {
                        fJavaEncoding = javaEncoding;
                        final Reader fastReader = FastCharsetReaders.tryCreate(
                                fByteStream, javaEncoding, acquireDecodeBuffer(true));
                        fCurrentEntity.setStream(
                                fastReader != null ? fastReader : new InputStreamReader(fByteStream, javaEncoding),
                                javaEncoding);
                        fByteStream.playback();
                        // skip the already parsed elements
                        fElementDepth = fElementCount;
                        fElementCount = 0;
                        encodingChanged = true;
                    }
                }
            }
            catch (final UnsupportedEncodingException e) {
                if (fReportErrors_) {
                    fErrorReporter.reportError("HTML1010", new Object[] {charset});
                }
                // NOTE: If the encoding change doesn't work,
                // then there's no point in continuing to
                // buffer the input stream.
                fByteStream.clear();
                fByteStream = null;
            }
            return encodingChanged;
        }

        /**
         * Scans a real attribute.
         *
         * @param attributes The list of attributes.
         * @param empty      Is used for a second return value to indicate whether the
         *                   start element tag is empty (e.g. "/&gt;").
         * @return SCAN_OK if an attribute (or a stray '/') was scanned and more may follow,
         *         SCAN_NONE if the tag ends here (an attribute right before the '&gt;' is
         *         already added), SCAN_EOF if the input ended inside the tag
         * @throws IOException in case of io problems
         */
        protected int scanAttribute(final XMLAttributesImpl attributes, final boolean[] empty) throws IOException {
            boolean skippedSpaces = fCurrentEntity.skipSpaces();

            fBeginLineNumber = fCurrentEntity.getLineNumber();
            fBeginColumnNumber = fCurrentEntity.getColumnNumber();
            fBeginCharacterOffset = fCurrentEntity.getCharacterOffset();

            int c = fCurrentEntity.read();

            // a '/' that is not part of "/>" is ignored and the next attribute is scanned
            // (HTML spec, "self-closing start tag state": anything else is reconsumed in the
            // "before attribute name state"); before, the rest of the tag was skipped and all
            // following attributes were lost (e.g. <img src=x / onerror=...>)
            while (c == '/') {
                c = fCurrentEntity.read();
                if (c == '>') {
                    empty[0] = true;
                    return SCAN_NONE;
                }
                if (c == -1) {
                    break;
                }
                if (fReportErrors_) {
                    fErrorReporter.reportError("HTML1011", null);
                }
                fCurrentEntity.rewind();
                skippedSpaces = fCurrentEntity.skipSpaces() || skippedSpaces;

                fBeginLineNumber = fCurrentEntity.getLineNumber();
                fBeginColumnNumber = fCurrentEntity.getColumnNumber();
                fBeginCharacterOffset = fCurrentEntity.getCharacterOffset();
                c = fCurrentEntity.read();
            }

            // try to jump over that at once
            if (c <= '>') {
                if (c == -1) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1007", null);
                    }
                    return SCAN_EOF;
                }
                if (c == '>') {
                    return SCAN_NONE;
                }

                // https://html.spec.whatwg.org/multipage/parsing.html
                //                    #parse-error-unexpected-character-in-attribute-name
                if (c == '<') {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1016", null);
                    }
                    // report but process as part of the attrib name
                }
            }

            fCurrentEntity.rewind();
            String aname = scanName(false, fNamesAttrs);
            if (aname == null) {
                if (fReportErrors_) {
                    fErrorReporter.reportError("HTML1011", null);
                }

                // check if the next char is '=' and handle this according to the spec
                fCurrentEntity.skipSpaces();
                if (!fCurrentEntity.hasNext() || '=' != fCurrentEntity.getNextChar()) {
                    fCurrentEntity.rewind();
                    empty[0] = fCurrentEntity.skipMarkup(false);
                    return SCAN_NONE;
                }
                // "=" starts an attribute name (HTML spec, "before attribute name state")
                final String rest = scanName(false, fNamesAttrs);
                aname = rest == null ? "=" : '=' + rest;
            }
            if (fReportErrors_ && !skippedSpaces) {
                fErrorReporter.reportError("HTML1013", new Object[] {aname});
            }
            final CurrentEntity entity = fCurrentEntity;
            if (entity.offset_ < entity.length_ && entity.buffer_[entity.offset_] == '=') {
                entity.consumeTo(entity.offset_ + 1);
                c = '=';
            }
            else {
                entity.skipSpaces();
                c = entity.read();
            }
            if (c == -1) {
                if (fReportErrors_) {
                    fErrorReporter.reportError("HTML1007", null);
                }
                return SCAN_EOF;
            }
            if (c == '/') {
                qName_.setValues(null, aname, aname, null);
                attributes.addAttribute(aname, "CDATA", "", true);
                // the next call decides whether this is "/>" or a stray '/'
                entity.rewind();
                return SCAN_OK;
            }
            if (c == '>') {
                qName_.setValues(null, aname, aname, null);
                attributes.addAttribute(aname, "CDATA", "", true);
                return SCAN_NONE;
            }
            if (c == '=') {
                if (entity.offset_ < entity.length_) {
                    final char peek = entity.buffer_[entity.offset_];
                    if (peek == '"' || peek == '\'') {
                        c = peek;
                        entity.consumeTo(entity.offset_ + 1);
                    }
                    else {
                        entity.skipSpaces();
                        c = entity.read();
                    }
                }
                else {
                    entity.skipSpaces();
                    c = entity.read();
                }

                // check for the good case first, before we deal with error handling
                if (c == '"' || c == '\'') {
                    if (!fPlainAttributeValues_ && !fNormalizeAttributes_) {
                        final char[] buf = entity.buffer_;
                        final int start = entity.offset_;
                        final int end = entity.length_;
                        int i = start;
                        while (i < end) {
                            final char ch = buf[i];
                            if (ch == c || ch == '&' || ch == '\n' || ch == '\r' || ch == 0) {
                                break;
                            }
                            i++;
                        }
                        if (i < end && buf[i] == c) {
                            final String val = fSymbolTable_.internShortValue(buf, start, i - start);
                            entity.consumeTo(i + 1);
                            qName_.setValues(null, aname, aname, null);
                            attributes.addAttribute(aname, "CDATA", val, true);
                            return SCAN_OK;
                        }
                    }

                    // scan the attribute value, basically the stuff between quotes
                    final XMLString attribValue = fStringBuffer.clear();

                    if (fPlainAttributeValues_) {
                        final XMLString plainAttribValue = fStringBufferPlainAttribValue.clear();
                        if (SCAN_EOF == scanAttributeQuotedValue(c, entity, attribValue,
                                                    plainAttribValue, fNormalizeAttributes_)) {
                            return SCAN_EOF;
                        }

                        if (fNormalizeAttributes_ && attribValue.length() > 0) {
                            // trailing whitespace already normalized to single space
                            attribValue.trimTrailing();
                        }

                        qName_.setValues(null, aname, aname, null);
                        attributes.addAttribute(qName_, "CDATA", attribValue.toString(),
                                                    plainAttribValue.toString(), true);
                    }
                    else {
                        if (SCAN_EOF == scanAttributeQuotedValue(c, entity,
                                                    attribValue, null, fNormalizeAttributes_)) {
                            return SCAN_EOF;
                        }

                        if (fNormalizeAttributes_ && attribValue.length() > 0) {
                            // trailing whitespace already normalized to single space
                            attribValue.trimTrailing();
                        }

                        qName_.setValues(null, aname, aname, null);
                        attributes.addAttribute(aname, "CDATA", attribValue.toString(), true);
                    }

                    return SCAN_OK;
                }

                // no data?
                if (c == -1) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1007", null);
                    }
                    return SCAN_EOF;
                }

                // we don't have any quotes, deal with that

                // Xiaowei/Ac: Fix for <a href=/cgi-bin/myscript>...</a>
                if (c == '>') {
                    qName_.setValues(null, aname, aname, null);
                    attributes.addAttribute(aname, "CDATA", "", true);
                    return SCAN_NONE;
                }

                entity.rewind();

                final XMLString attribValue = fStringBuffer.clear();
                if (fPlainAttributeValues_) {
                    final XMLString nonNormalizedAttribValue = fStringBufferPlainAttribValue.clear();
                    if (SCAN_EOF == scanAttributeUnquotedValue(entity, attribValue, nonNormalizedAttribValue)) {
                        return SCAN_EOF;
                    }

                    qName_.setValues(null, aname, aname, null);
                    attributes.addAttribute(qName_, "CDATA",
                                                attribValue.toString(),
                                                nonNormalizedAttribValue.toString(), true);
                }
                else {
                    if (SCAN_EOF == scanAttributeUnquotedValue(entity, attribValue, null)) {
                        return SCAN_EOF;
                    }

                    qName_.setValues(null, aname, aname, null);
                    attributes.addAttribute(aname, "CDATA", attribValue.toString(), true);
                }

                return SCAN_OK;
            }

            qName_.setValues(null, aname, aname, null);
            attributes.addAttribute(aname, "CDATA", "", true);

            entity.rewind();
            return SCAN_OK;
        }

        /**
         * Scans an unquoted attribute value.
         *
         * @param currentEntity the entity to read from
         * @param attribValue the buffer for the value
         * @param plainAttribValue if not null, the buffer for the value with unresolved character references
         * @return SCAN_OK, or SCAN_EOF if the input ended inside the value
         * @throws IOException in case of io problems
         */
        protected int scanAttributeUnquotedValue(
                final CurrentEntity currentEntity,
                final XMLString attribValue,
                final XMLString plainAttribValue) throws IOException {
            while (true) {
                // fast path: copy a run of ordinary characters straight from the buffer
                final char[] buffer = currentEntity.buffer_;
                final int start = currentEntity.offset_;
                final int end = currentEntity.length_;
                int i = start;
                while (i < end) {
                    final char ch = buffer[i];
                    if (ch == '>' || ch == '&' || ch == ' ' || ch == '\n' || ch == '\r'
                            || ch == '\t' || ch == '\f' || ch == 0) {
                        break;
                    }
                    i++;
                }
                if (i > start) {
                    attribValue.append(buffer, start, i - start);
                    if (plainAttribValue != null) {
                        plainAttribValue.append(buffer, start, i - start);
                    }
                    currentEntity.consumeTo(i);
                }

                final int c = currentEntity.read();

                if (c == -1) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1007", null);
                    }
                    return SCAN_EOF;
                }

                // Xiaowei/Ac: Fix for <a href=/broken/>...</a>
                // only ASCII whitespace ends the value (HTML spec, "attribute value (unquoted) state")
                if (c == '>' || isHtmlWhitespace(c)) {
                    // fCharOffset--;
                    currentEntity.rewind();
                    break;
                }

                if (c == '&') {
                    scanEntityRef(fStringBufferEntityRef, plainAttribValue, false);
                    attribValue.append(fStringBufferEntityRef);
                }
                else if (c == 0) {
                    attribValue.appendReplacementChar();
                    if (plainAttribValue != null) {
                        plainAttribValue.appendReplacementChar();
                    }
                }
                else {
                    if (!attribValue.appendCodePoint(c)) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                        }
                    }
                    if (plainAttribValue != null) {
                        plainAttribValue.appendCodePoint(c);
                    }
                }
            }
            return SCAN_OK;
        }

        /**
         * Scans a quoted attribute value; the opening quote is already consumed.
         *
         * @param currentQuote the quote character that ends the value
         * @param currentEntity the entity to read from
         * @param attribValue the buffer for the value
         * @param plainAttribValue if not null, the buffer for the value with unresolved character references
         * @param normalizeAttributes if true, whitespace is collapsed and trimmed
         * @return SCAN_OK, or SCAN_EOF if the input ended inside the value
         * @throws IOException in case of io problems
         */
        protected int scanAttributeQuotedValue(
                final int currentQuote,
                final CurrentEntity currentEntity,
                final XMLString attribValue,
                final XMLString plainAttribValue,
                final boolean normalizeAttributes) throws IOException {

            boolean isStart = true;
            boolean prevSpace = false;

            while (true) {
                // fast path: copy a run of ordinary characters straight from the buffer
                final char[] buffer = currentEntity.buffer_;
                final int start = currentEntity.offset_;
                final int end = currentEntity.length_;
                int i = start;
                if (normalizeAttributes) {
                    while (i < end) {
                        final char ch = buffer[i];
                        if (ch == currentQuote || ch == '&' || ch == ' ' || ch == '\n' || ch == '\r'
                                || ch == '\t' || ch == 0) {
                            break;
                        }
                        i++;
                    }
                }
                else {
                    while (i < end) {
                        final char ch = buffer[i];
                        if (ch == currentQuote || ch == '&' || ch == '\n' || ch == '\r' || ch == 0) {
                            break;
                        }
                        i++;
                    }
                }
                if (i > start) {
                    final int count = i - start;
                    attribValue.append(buffer, start, count);
                    if (plainAttribValue != null) {
                        plainAttribValue.append(buffer, start, count);
                    }
                    currentEntity.consumeTo(i);
                    isStart = false;
                    prevSpace = false;
                }

                final boolean acceptSpace = !normalizeAttributes || (!isStart && !prevSpace);
                final int c = currentEntity.read();

                if (c == -1) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1007", null);
                    }
                    return SCAN_EOF;
                }
                if (c == ' ' || c == '\t') {
                    if (acceptSpace) {
                        attribValue.append(normalizeAttributes ? ' ' : (char) c);
                    }
                    if (plainAttribValue != null) {
                        plainAttribValue.append((char) c);
                    }
                    prevSpace = true;
                }
                else if (c == '\n') {
                    if (acceptSpace) {
                        attribValue.append(normalizeAttributes ? ' ' : '\n');
                    }
                    if (plainAttribValue != null) {
                        plainAttribValue.append('\n');
                    }
                    currentEntity.incLine();
                    prevSpace = true;
                }
                else if (c == '\r') {
                    final int c2 = currentEntity.read();
                    if (c2 == '\n') {
                        // c = c2;
                    }
                    else if (c2 != -1) {
                        currentEntity.rewind();
                    }
                    if (acceptSpace) {
                        attribValue.append(normalizeAttributes ? ' ' : '\n');
                    }
                    if (plainAttribValue != null) {
                        plainAttribValue.append('\n');
                    }
                    currentEntity.incLine();
                    prevSpace = true;
                }
                else if (c == '&') {
                    isStart = false;
                    scanEntityRef(fStringBufferEntityRef, plainAttribValue, false);
                    attribValue.append(fStringBufferEntityRef);
                    prevSpace = false;
                }
                else if (c == 0) {
                    isStart = false;
                    attribValue.appendReplacementChar();
                    if (plainAttribValue != null) {
                        plainAttribValue.appendReplacementChar();
                    }
                    prevSpace = false;
                }
                else if (c != currentQuote) {
                    isStart = false;
                    if (!attribValue.appendCodePoint(c)) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                        }
                    }
                    if (plainAttribValue != null) {
                        plainAttribValue.appendCodePoint(c);
                    }
                    prevSpace = false;
                }
                else {
                    // ok, we finally have found the matching quote and can end here
                    break;
                }
            }
            return SCAN_OK;
        }

        /**
         * Scans an end element; the "&lt;/" is already consumed.
         *
         * @throws IOException in case of io problems
         */
        protected void scanEndElement() throws IOException {
            final String ename = scanTagName();
            if (fReportErrors_ && ename == null) {
                fErrorReporter.reportError("HTML1012", null);
            }
            // end tags may carry attributes, a '>' inside a quoted value does not end the tag
            skipEndTagRest();
            if (ename != null) {
                if (fElementCount >= fElementDepth) {
                    qName_.setValues(null, ename, ename, null);
                    if (DEBUG_CALLBACKS) {
                        System.out.println("endElement(" + qName_ + ")");
                    }
                    fDocumentHandler.endElement(qName_, locationAugs(fCurrentEntity));
                }
            }
        }
    }

    /**
     * Special scanner used for elements whose content needs to be scanned as plain
     * text, ignoring markup such as elements and entity references.(&lt;TITLE&gt;,
     * &lt;STYLE&gt;, &lt;TEXTAREA&gt; and &lt;XMP&gt;).
     */
    public final class SpecialScanner implements Scanner {

        /** Name of element whose content needs to be scanned as text. */
        private String fElementName;

        /** True if &lt;style&gt; element. */
        private boolean fStyle;

        /** True if &lt;textarea&gt; or &lt;title&gt; element. */
        private boolean fTextareaOrTitle;

        /** A qualified name. */
        private final QName fQName_ = new QName();

        /** A string buffer. */
        private final XMLString charBuffer_ = new XMLString();

        /**
         * Sets the element whose content is scanned.
         *
         * @param ename the element name
         * @param enameLC the element name in lower case
         * @return this scanner
         */
        public Scanner setElementName(final String ename, final String enameLC) {
            fElementName = ename;

            fStyle = "style".equals(enameLC);
            fTextareaOrTitle = "textarea".equals(enameLC) || "title".equals(enameLC);

            charBuffer_.clear();

            return this;
        }

        /** Scan. */
        @Override
        public int scan(final boolean complete) throws IOException {
            do {
                switch (fScannerState) {
                    case STATE_CONTENT: {
                        fBeginLineNumber = fCurrentEntity.getLineNumber();
                        fBeginColumnNumber = fCurrentEntity.getColumnNumber();
                        fBeginCharacterOffset = fCurrentEntity.getCharacterOffset();
                        final int c = fCurrentEntity.read();
                        if (c == -1) {
                            if (isIncrementalEntity()) {
                                // more content may follow; continue with this scanner
                                fIncrementalEvaluation_.resumeScanner_ = this;
                                fIncrementalEvaluation_.resumeScannerState_ = STATE_CONTENT;
                                return Scanner.DONE;
                            }
                            if (fReportErrors_ && !fFragmentRawText_) {
                                fErrorReporter.reportError("HTML1007", null);
                            }

                            setScanner(fContentScanner);
                            if (fCurrentEntityStack.isEmpty()) {
                                setScannerState(STATE_END_DOCUMENT);
                            }
                            else {
                                fCurrentEntity = fCurrentEntityStack.pop();
                                setScannerState(STATE_CONTENT);
                            }
                            return Scanner.MORE;
                        }
                        if (c == '<') {
                            setScannerState(STATE_MARKUP_BRACKET);
                            continue;
                        }
                        if (c == '&') {
                            if (fTextareaOrTitle) {
                                scanEntityRef(charBuffer_, null, true);
                                continue;
                            }
                            charBuffer_.clearAndAppend('&');
                        }
                        else {
                            fCurrentEntity.rewind();
                            charBuffer_.clear();
                        }
                        scanCharacters(charBuffer_);
                        break;
                    }
                    case STATE_MARKUP_BRACKET: {
                        tokenStart(1);
                        final int c = fCurrentEntity.read();
                        if (c == '/') {
                            // scan the name unchanged, it ends up in the text if this is not our end tag
                            final String ename = scanName(true, NAMES_NO_CHANGE);
                            if (ename != null && !fFragmentRawText_ && ename.equalsIgnoreCase(fElementName)) {
                                // an appropriate end tag: the name is followed by whitespace, '/' or '>'
                                final int next = fCurrentEntity.read();
                                if (isEndTagNameTerminator(next)) {
                                    if (next != '>') {
                                        // attributes or a slash, the end tag ends at the next '>'
                                        fCurrentEntity.rewind();
                                        skipEndTagRest();
                                    }
                                    tokenEnd();
                                    if (fElementCount >= fElementDepth) {
                                        final String name = modifyElementName(ename);
                                        fQName_.setValues(null, name, name, null);
                                        if (DEBUG_CALLBACKS) {
                                            System.out.println("endElement(" + fQName_ + ")");
                                        }
                                        fDocumentHandler.endElement(fQName_, locationAugs(fCurrentEntity));
                                    }
                                    setScanner(fContentScanner);
                                    setScannerState(STATE_CONTENT);
                                    return Scanner.MORE;
                                }
                                fCurrentEntity.rewind();
                            }
                            charBuffer_.clear().append("</");
                            if (ename != null) {
                                charBuffer_.append(ename);
                            }
                        }
                        else {
                            // the '<' is text; the next char is processed again as content:
                            // a second '<' may start our end tag, '&' an entity (title, textarea),
                            // a CR is normalized to a newline, NUL replaced
                            charBuffer_.clearAndAppend('<');
                            if (c != -1) {
                                fCurrentEntity.rewind();
                            }
                        }
                        tokenEnd();
                        scanCharacters(charBuffer_);
                        setScannerState(STATE_CONTENT);
                        break;
                    }
                }
            }
            while (complete);

            return Scanner.MORE;
        }

        /**
         * Scans characters up to the next '&lt;' or '&amp;' and sends them to the document handler.
         *
         * @param buffer the buffer for the characters
         * @throws IOException in case of io problems
         */
        protected void scanCharacters(final XMLString buffer) throws IOException {
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded("(scanCharacters");
            }

            while (true) {
                // fast path: copy a run of ordinary characters straight from the buffer
                final char[] chars = fCurrentEntity.buffer_;
                final int start = fCurrentEntity.offset_;
                final int end = fCurrentEntity.length_;
                int stop = start;
                while (stop < end) {
                    final char ch = chars[stop];
                    if (ch == '<' || ch == '&' || ch == '\n' || ch == '\r' || ch == 0) {
                        break;
                    }
                    stop++;
                }
                if (stop > start) {
                    buffer.append(chars, start, stop - start);
                    fCurrentEntity.consumeTo(stop);
                }

                final int c = fCurrentEntity.read();

                if (c == -1 || (c == '<' || c == '&')) {
                    if (c != -1) {
                        fCurrentEntity.rewind();
                    }
                    break;
                }
                // Patch supplied by Jonathan Baxter
                else if (c == '\r' || c == '\n') {
                    final int newlines = fCurrentEntity.skipNewlines(c);
                    for (int i = 0; i < newlines; i++) {
                        buffer.append('\n');
                    }
                }
                else if (c == 0) {
                    buffer.appendReplacementChar();
                }
                else {
                    if (!buffer.appendCodePoint(c)) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                        }
                    }
                }
            }

            if (fStyle) {
                if (fStyleStripCommentDelims_) {
                    buffer.trimToContent("<!--", "-->");
                }
                if (fStyleStripCDATADelims_) {
                    buffer.trimToContent("<![CDATA[", "]]>");
                }
            }

            if (buffer.length() > 0 && fElementCount >= fElementDepth) {
                if (DEBUG_CALLBACKS) {
                    System.out.println("characters(" + buffer + ")");
                }
                fDocumentHandler.characters(buffer, locationAugs(fCurrentEntity));
            }
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded(")scanCharacters: ");
            }
        }
    }

    /**
     * Special scanner used for {@code PLAINTEXT}.
     */
    public class PlainTextScanner implements Scanner {

        /** A string buffer. */
        private final XMLString xmlString_ = new XMLString();

        @Override
        public int scan(final boolean complete) throws IOException {
            xmlString_.clear();
            scanCharacters(xmlString_);
            return Scanner.DONE;
        }

        private void scanCharacters(final XMLString buffer) throws IOException {
            while (true) {
                final char[] chars = fCurrentEntity.buffer_;
                final int start = fCurrentEntity.offset_;
                final int end = fCurrentEntity.length_;
                int stop = start;
                while (stop < end) {
                    final char ch = chars[stop];
                    if (ch == '\r' || ch == '\n' || ch == 0) {
                        break;
                    }
                    stop++;
                }
                if (stop > start) {
                    buffer.append(chars, start, stop - start);
                    fCurrentEntity.consumeTo(stop);
                }

                final int c = fCurrentEntity.read();

                if (c == -1) {
                    break;
                }

                if (c == 0) {
                    buffer.appendReplacementChar();
                    continue;
                }

                // CR and CRLF are normalized to LF (HTML spec, preprocessing the input stream)
                if (c == '\r' || c == '\n') {
                    final int newlines = fCurrentEntity.skipNewlines(c);
                    for (int i = 0; i < newlines; i++) {
                        buffer.append('\n');
                    }
                    continue;
                }

                if (!buffer.appendCodePoint(c)) {
                    if (fReportErrors_) {
                        fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                    }
                }
            }

            if (buffer.length() > 0 && fElementCount >= fElementDepth) {
                if (DEBUG_CALLBACKS) {
                    System.out.println("characters(" + buffer + ")");
                }
                fDocumentHandler.characters(buffer, locationAugs(fCurrentEntity));
            }
            endDocument();
            if (DEBUG_BUFFER) {
                fCurrentEntity.debugBufferIfNeeded(")scanCharacters: ");
            }
        }
    }

    /**
     * Special scanner used for {@code script}'s.
     */
    public class ScriptScanner implements Scanner {

        /** String buffer, larger because scripts areas are larger. */
        final XMLString fScanScriptContent = new XMLString(128);

        /**
         * Called after a {@code '<'} was read: checks, without consuming anything, whether
         * {@code /script} follows, terminated by whitespace, {@code '/'} or {@code '>'}
         * (an appropriate end tag in script data).
         */
        private boolean isScriptEndTagAhead() throws IOException {
            if (fFragmentRawText_) {
                return false;
            }
            fCurrentEntity.nextContent(fNextContent, 8);
            return fNextContent.length() >= 8
                    && fNextContent.startsWithLowerCase("/script")
                    && isEndTagNameTerminator(fNextContent.charAt(7));
        }

        @Override
        public int scan(final boolean complete) throws IOException {
            fScanScriptContent.clear();
            // the whole content of the script is one token
            tokenStart(0);

            ScanScriptState state = ScanScriptState.DATA;
            int closeIndex = 0;
            int openIndex = 0;
            boolean invalidComment = false;

            OUTER:
                while (true) {
                    if (state == ScanScriptState.DATA) {
                        // fast path: in script data only '<', '-', line breaks and NUL need a look
                        final char[] chars = fCurrentEntity.buffer_;
                        final int start = fCurrentEntity.offset_;
                        final int end = fCurrentEntity.length_;
                        int i = start;
                        while (i < end) {
                            final char ch = chars[i];
                            if (ch == '<' || ch == '-' || ch == '\n' || ch == '\r' || ch == 0) {
                                break;
                            }
                            i++;
                        }
                        if (i > start) {
                            fScanScriptContent.append(chars, start, i - start);
                            fCurrentEntity.consumeTo(i);
                        }
                    }

                    final int c = fCurrentEntity.read();
                    if (c == -1) {
                        break OUTER;
                    }

                    // a character that ends a partial match is processed again in the new state
                    // (the spec's "reconsume")
                    boolean reconsume;
                    do {
                        reconsume = false;
                        switch (state) {
                            case DATA:
                                if (c == '-' && fScanScriptContent.endsWith("<!-")) {
                                    state = ScanScriptState.ESCAPED;
                                }
                                else if (c == '<' && isScriptEndTagAhead()) {
                                    fCurrentEntity.rewind();
                                    break OUTER;
                                }
                                break;
                            case ESCAPED:
                                if (c == '>') {
                                    if (fScanScriptContent.endsWith("--")) {
                                        state = ScanScriptState.DATA;
                                    }
                                    else if (fScanScriptContent.endsWith("--!")) {
                                        state = ScanScriptState.DATA;
                                        invalidComment = true;
                                    }
                                }
                                else if (c == '<') {
                                    if (isScriptEndTagAhead()) {
                                        fCurrentEntity.rewind();
                                        break OUTER;
                                    }
                                    openIndex = 0;
                                    state = ScanScriptState.ESCAPED_LT;
                                }
                                break;
                            case ESCAPED_LT:
                                // "<script" followed by whitespace, '/' or '>' starts the double escaped state
                                if (openIndex < 6) {
                                    if (Character.toLowerCase(c) == "script".charAt(openIndex)) {
                                        openIndex++;
                                    }
                                    else {
                                        state = ScanScriptState.ESCAPED;
                                        reconsume = true;
                                    }
                                }
                                else if (isEndTagNameTerminator(c)) {
                                    state = ScanScriptState.DOUBLE_ESCAPED;
                                }
                                else {
                                    state = ScanScriptState.ESCAPED;
                                    reconsume = true;
                                }
                                break;
                            case DOUBLE_ESCAPED:
                                if (c == '>' && fScanScriptContent.endsWith("--")) {
                                    state = ScanScriptState.DATA;
                                }
                                else if (c == '<') {
                                    closeIndex = 0;
                                    state = ScanScriptState.DOUBLE_ESCAPED_LT;
                                }
                                break;
                            case DOUBLE_ESCAPED_LT:
                                // "</script" followed by whitespace, '/' or '>' ends the double escaped state
                                if (closeIndex < 7) {
                                    if (Character.toLowerCase(c) == "/script".charAt(closeIndex)) {
                                        closeIndex++;
                                    }
                                    else {
                                        state = ScanScriptState.DOUBLE_ESCAPED;
                                        reconsume = true;
                                    }
                                }
                                else if (isEndTagNameTerminator(c)) {
                                    state = ScanScriptState.ESCAPED;
                                }
                                else {
                                    state = ScanScriptState.DOUBLE_ESCAPED;
                                    reconsume = true;
                                }
                                break;
                            default:
                                break;
                        }
                    }
                    while (reconsume);

                    if (c == '\r' || c == '\n') {
                        final int newlines = fCurrentEntity.skipNewlines(c);
                        for (int i = 0; i < newlines; i++) {
                            fScanScriptContent.append('\n');
                        }
                    }
                    else if (c == 0) {
                        fScanScriptContent.append('\uFFFD');
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                        }
                    }
                    else if (!fScanScriptContent.appendCodePoint(c)) {
                        if (fReportErrors_) {
                            fErrorReporter.reportError("HTML1005", new Object[] {"&#" + c + ';'});
                        }
                    }
                }

            tokenEnd();

            if (fScriptStripCommentDelims_) {
                if (invalidComment) {
                    fScanScriptContent.trimToContent("<!--", "--!>");
                }
                else {
                    fScanScriptContent.trimToContent("<!--", "-->");
                }
            }
            if (fScriptStripCDATADelims_) {
                fScanScriptContent.trimToContent("<![CDATA[", "]]>");
            }

            if (fScanScriptContent.length() > 0 && fElementCount >= fElementDepth) {
                if (DEBUG_CALLBACKS) {
                    System.out.println("characters(" + fScanScriptContent + ")");
                }
                fDocumentHandler.characters(fScanScriptContent, locationAugs(fCurrentEntity));
            }

            setScanner(fContentScanner);
            setScannerState(STATE_CONTENT);

            return Scanner.MORE;
        }
    }

    /**
     * To detect if 2 encoding are compatible, both must be able to read the meta
     * tag specifying the new encoding. This means that the byte representation of
     * some minimal html markup must be the same in both encodings
     */
    static boolean isEncodingCompatible(final String encoding1, final String encoding2) {
        try {
            try {
                return canRoundtrip(encoding1, encoding2);
            }
            catch (final UnsupportedOperationException e) {
                // if encoding1 only supports decode, we can test it the other way to only
                // decode with it
                try {
                    return canRoundtrip(encoding2, encoding1);
                }
                catch (final UnsupportedOperationException ignored) {
                    // encoding2 only supports decode too. Time to give up.
                    return false;
                }
            }
        }
        catch (final UnsupportedEncodingException e) {
            return false;
        }
    }

    private static boolean canRoundtrip(final String encodeCharset, final String decodeCharset)
            throws UnsupportedEncodingException {
        final String reference = "<html><head><meta http-equiv=\"Content-Type\" content=\"text/html;charset=";
        final byte[] bytesEncoding1 = reference.getBytes(encodeCharset);
        final String referenceWithEncoding2 = new String(bytesEncoding1, decodeCharset);
        return reference.equals(referenceWithEncoding2);
    }
}
