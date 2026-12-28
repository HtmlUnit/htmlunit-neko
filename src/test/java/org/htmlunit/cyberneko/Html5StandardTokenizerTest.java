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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.StringReader;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentType;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/**
 * Conformance tests verifying WHATWG HTML5 Living Standard §13.2.5 tokenization rules:
 * character references (named &amp; numeric), attribute syntax, self-closing tags,
 * rawtext/RCDATA/plaintext states, comments, and DOCTYPE declarations.
 */
public class Html5StandardTokenizerTest {

    private static Document parseDom(final String html) throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setProperty(HTMLScanner.NAMES_ELEMS, "lower");
        parser.parse(new InputSource(new StringReader(html)));
        return parser.getDocument();
    }

    private static String parseBodyText(final String bodyHtml) throws Exception {
        final Document doc = parseDom("<!DOCTYPE html><html><body>" + bodyHtml + "</body></html>");
        return doc.getElementsByTagName("body").item(0).getTextContent();
    }

    // ---- §13.2.5.72-73 Named character references ----

    @Test
    public void namedCharacterReferencesSingleAndMultiCodePoint() throws Exception {
        assertEquals("& < > \" ' \u00A0 \u00A9 \u20AC",
                parseBodyText("&amp; &lt; &gt; &quot; &apos; &nbsp; &copy; &euro;"));
        // HTML5 multi-codepoint named character references
        assertEquals("\u2242\u0338", parseBodyText("&NotEqualTilde;"));
        assertEquals("\u205F\u200A", parseBodyText("&ThickSpace;"));
        assertEquals("\u223E\u0333", parseBodyText("&acE;"));
        assertEquals("fj", parseBodyText("&fjlig;"));
        // Case sensitivity
        assertEquals("\u00A9 \u00A9 &Copy;", parseBodyText("&copy; &COPY; &Copy;"));
        // Legacy named references without semicolon in text content (maximal prefix match: &notit; -> ¬it;)
        assertEquals("\u00A9\u00A9\u00A0\u00ACit;", parseBodyText("&copy&copy;&nbsp&notit;"));
        // Maximal prefix match for legacy entities without semicolon in text content
        assertEquals("\u00ACit", parseBodyText("&notit"));
        // Ambiguous / unknown ampersands preserved verbatim
        assertEquals("& &; &unknown; &123; &a=b", parseBodyText("& &; &unknown; &123; &a=b"));
    }

    @Test
    public void namedCharacterReferencesInAttributes() throws Exception {
        // HTML5 §13.2.5.73: legacy named entity without semicolon in an attribute MUST NOT
        // be decoded when followed by '=' or an ASCII alphanumeric character
        final Document doc = parseDom(
                "<!DOCTYPE html><a"
                + " d1=\"&copy=1&copy;2&copy!3&copy_4&copy1\""
                + " d2=\"&noti;\""
                + " d3=\"&not=\""
                + " d4=\"&lang=\""
                + " d5=\"&notin;\""
                + " s1='&noti;'"
                + " s2='&not='"
                + " u1=&noti;"
                + " u2=&not=></a>");
        final Element a = (Element) doc.getElementsByTagName("a").item(0);
        assertEquals("&copy=1\u00A92\u00A9!3\u00A9_4&copy1", a.getAttribute("d1"));
        assertEquals("&noti;", a.getAttribute("d2"));
        assertEquals("&not=", a.getAttribute("d3"));
        assertEquals("&lang=", a.getAttribute("d4"));
        assertEquals("\u2209", a.getAttribute("d5"));
        assertEquals("&noti;", a.getAttribute("s1"));
        assertEquals("&not=", a.getAttribute("s2"));
        assertEquals("&noti;", a.getAttribute("u1"));
        assertEquals("&not=", a.getAttribute("u2"));
    }

    // ---- §13.2.5.74-80 Numeric character references ----

    @Test
    public void numericCharacterReferencesDecimalHexC1AndInvalid() throws Exception {
        // Basic decimal & hex (upper/lower)
        assertEquals("A A A", parseBodyText("&#65; &#x41; &#X41;"));
        // Missing semicolon & EOF termination
        assertEquals("A B", parseBodyText("&#65 &#x42"));
        // Windows-1252 C1 control mappings (HTML5 §13.2.5.80 table)
        assertEquals("\u20AC\u201A\u0192\u201E\u2026\u201C\u201D\u2022\u2014\u2122\u0178",
                parseBodyText("&#128;&#130;&#131;&#132;&#133;&#147;&#148;&#149;&#151;&#153;&#159;"));
        // NUL -> U+FFFD
        assertEquals("\uFFFD\uFFFD", parseBodyText("&#0;&#x00;"));
        // Surrogates & out-of-range -> U+FFFD
        assertEquals("\uFFFD\uFFFD\uFFFD\uFFFD",
                parseBodyText("&#xD800;&#xDFFF;&#x110000;&#999999999999;"));
        // Valid supplementary plane code points (surrogate pairs in UTF-16)
        assertEquals("\uD83D\uDE00", parseBodyText("&#x1F600;"));
        assertEquals("\uD83D\uDE00", parseBodyText("&#128512;"));
        // Malformed numeric references preserved verbatim
        assertEquals("&#; &#x; &#X; &#z;", parseBodyText("&#; &#x; &#X; &#z;"));
    }

    // ---- §13.2.5.32-40 Attributes, duplicates, NUL handling, self-closing tags ----

    @Test
    public void attributeQuotingDuplicatesAndNulReplacement() throws Exception {
        // Duplicate attributes keep the FIRST occurrence (HTML5 §13.2.5.33)
        final Document doc = parseDom(
                "<!DOCTYPE html><div id=\"first\" id=\"second\" a='single' b=unquoted c=\"\" disabled></div>");
        final Element div = (Element) doc.getElementsByTagName("div").item(0);
        assertEquals("first", div.getAttribute("id"));
        assertEquals("single", div.getAttribute("a"));
        assertEquals("unquoted", div.getAttribute("b"));
        assertEquals("", div.getAttribute("c"));
        assertEquals("", div.getAttribute("disabled"));

        // NUL character in tag name, attribute name, and attribute value replaced with U+FFFD
        final Document nulDoc = parseDom("<!DOCTYPE html><x\0y a\0b=\"c\0d\"></x\0y>");
        final Element xy = (Element) nulDoc.getElementsByTagName("x\uFFFDy").item(0);
        assertNotNull(xy);
        assertEquals("c\uFFFDd", xy.getAttribute("a\uFFFDb"));
    }

    @Test
    public void selfClosingSlashIgnoredOnNonVoidHtmlElements() throws Exception {
        // HTML5 §13.2.6.4.7: trailing '/' on non-void HTML start tags is a parse error and ignored
        final Document doc = parseDom("<!DOCTYPE html><div/><span>inside</span></div>");
        final Element div = (Element) doc.getElementsByTagName("div").item(0);
        assertEquals("span", div.getFirstChild().getNodeName());
        assertEquals("inside", div.getFirstChild().getTextContent());

        // Rawtext/script/RCDATA elements ignore self-closing slash in HTML mode
        final Document scriptDoc = parseDom("<!DOCTYPE html><script/>var x = 1;</script>");
        assertEquals("var x = 1;", scriptDoc.getElementsByTagName("script").item(0).getTextContent());

        final Document iframeDoc = parseDom("<!DOCTYPE html><iframe/>fallback</iframe>");
        assertEquals("fallback", iframeDoc.getElementsByTagName("iframe").item(0).getTextContent());

        final Document taDoc = parseDom("<!DOCTYPE html><textarea/>hello</textarea>");
        assertEquals("hello", taDoc.getElementsByTagName("textarea").item(0).getTextContent());
    }

    // ---- §13.2.5.2-6 RCDATA, RAWTEXT, PLAINTEXT ----

    @Test
    public void rcdataRawtextAndPlaintextStates() throws Exception {
        // RCDATA (<title>, <textarea>): decodes entities, treats markup tags as literal text
        final Document doc = parseDom(
                "<!DOCTYPE html><html><head><title><b>1 &amp; 2</b></title></head>"
                + "<body><textarea><i>a &lt; b</i></textarea>"
                + "<style>div > p &amp; span</style>"
                + "<xmp><p>&amp;</p></xmp></body></html>");
        assertEquals("<b>1 & 2</b>", doc.getElementsByTagName("title").item(0).getTextContent());
        assertEquals("<i>a < b</i>", doc.getElementsByTagName("textarea").item(0).getTextContent());
        // RAWTEXT (<style>, <xmp>): neither decodes entities nor parses child tags
        assertEquals("div > p &amp; span", doc.getElementsByTagName("style").item(0).getTextContent());
        assertEquals("<p>&amp;</p>", doc.getElementsByTagName("xmp").item(0).getTextContent());

        // PLAINTEXT: consumes everything until EOF literally
        final Document pt = parseDom("<!DOCTYPE html><plaintext></plaintext><b>&amp;</b>");
        assertEquals("</plaintext><b>&amp;</b>", pt.getElementsByTagName("plaintext").item(0).getTextContent());
    }

    // ---- §13.2.5.45-52 Comments ----

    @Test
    public void commentVariations() throws Exception {
        final Document doc = parseDom(
                "<!DOCTYPE html><body><!----><!-->a<!---><!-- hello --!><!-- eof");
        final Node body = doc.getElementsByTagName("body").item(0);
        int comments = 0;
        final StringBuilder sb = new StringBuilder();
        for (Node n = body.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n.getNodeType() == Node.COMMENT_NODE) {
                comments++;
                sb.append('[').append(n.getNodeValue()).append(']');
            }
            else if (n.getNodeType() == Node.TEXT_NODE) {
                sb.append('(').append(n.getNodeValue()).append(')');
            }
        }
        assertEquals(5, comments);
        assertEquals("[][](a)[][ hello ][ eof]", sb.toString());
    }

    // ---- §13.2.5.53-67 DOCTYPE ----

    @Test
    public void doctypeDeclarationsIncludingMissingWhitespace() throws Exception {
        final Document d1 = parseDom("<!DOCTYPE html><p>ok</p>");
        final DocumentType dt1 = d1.getDoctype();
        assertNotNull(dt1);
        assertEquals("html", dt1.getName());
        assertNull(dt1.getPublicId());
        assertNull(dt1.getSystemId());

        // Missing whitespace between DOCTYPE and name (HTML5 §13.2.5.53)
        final Document d2 = parseDom("<!DOCTYPEhtml><p>ok</p>");
        assertNotNull(d2.getDoctype());
        assertEquals("html", d2.getDoctype().getName());

        // Missing whitespace between PUBLIC and SYSTEM quoted literals (HTML5 §13.2.5.62)
        final Document d3 = parseDom(
                "<!DOCTYPE HTML PUBLIC \"-//W3C//DTD HTML 4.01//EN\"\"http://www.w3.org/TR/html4/strict.dtd\"><p>ok</p>");
        final DocumentType dt3 = d3.getDoctype();
        assertNotNull(dt3);
        assertEquals("html", dt3.getName());
        assertEquals("-//W3C//DTD HTML 4.01//EN", dt3.getPublicId());
        assertEquals("http://www.w3.org/TR/html4/strict.dtd", dt3.getSystemId());

        // Single-quoted SYSTEM literal adjacent to double-quoted PUBLIC literal
        final Document d4 = parseDom(
                "<!DOCTYPE HTML PUBLIC \"-//W3C//DTD HTML 4.01//EN\"'http://www.w3.org/TR/html4/strict.dtd'>");
        assertEquals("-//W3C//DTD HTML 4.01//EN", d4.getDoctype().getPublicId());
        assertEquals("http://www.w3.org/TR/html4/strict.dtd", d4.getDoctype().getSystemId());
    }
}
