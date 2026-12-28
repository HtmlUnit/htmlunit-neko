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

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import org.htmlunit.cyberneko.html.dom.HTMLDocumentImpl;
import org.htmlunit.cyberneko.parsers.DOMFragmentParser;
import org.htmlunit.cyberneko.parsers.DOMParser;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentFragment;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/**
 * Conformance tests verifying WHATWG HTML5 Living Standard §13.2.6 tree construction,
 * §13.2.4 fragment parsing, and §13.2.3 encoding sniffing rules.
 */
public class Html5StandardTreeConstructionTest {

    private static Document parseDom(final String html) throws Exception {
        return parseDom(html, false);
    }

    private static Document parseDom(final String html, final boolean parseNoscript) throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setProperty(HTMLScanner.NAMES_ELEMS, "lower");
        parser.setFeature(HTMLScanner.PARSE_NOSCRIPT_CONTENT, parseNoscript);
        parser.parse(new InputSource(new StringReader(html)));
        return parser.getDocument();
    }

    private static String tree(final Node node) {
        final StringBuilder sb = new StringBuilder();
        appendTree(node, sb);
        return sb.toString();
    }

    private static void appendTree(final Node node, final StringBuilder sb) {
        switch (node.getNodeType()) {
            case Node.DOCUMENT_NODE, Node.DOCUMENT_FRAGMENT_NODE -> {
                for (Node c = node.getFirstChild(); c != null; c = c.getNextSibling()) {
                    appendTree(c, sb);
                }
            }
            case Node.ELEMENT_NODE -> {
                sb.append('<').append(node.getNodeName()).append('>');
                for (Node c = node.getFirstChild(); c != null; c = c.getNextSibling()) {
                    appendTree(c, sb);
                }
                sb.append("</").append(node.getNodeName()).append('>');
            }
            case Node.TEXT_NODE -> sb.append(node.getNodeValue());
            default -> { }
        }
    }

    // ---- §13.2.6.4.1-7 Implicit document structure & block elements closing <p> ----

    @Test
    public void implicitHtmlHeadBodyStructure() throws Exception {
        assertEquals("<html><head></head><body></body></html>", tree(parseDom("")));
        assertEquals("<html><head></head><body>hello</body></html>", tree(parseDom("hello")));
        assertEquals("<html><head><title>T</title><meta></meta></head><body><p>P</p></body></html>",
                tree(parseDom("<title>T</title><meta charset=\"utf-8\"><p>P</p>")));
    }

    @Test
    public void html5BlockElementsCloseOpenParagraph() throws Exception {
        final String[] blockTags = {
            "address", "article", "aside", "blockquote", "details", "dialog",
            "div", "dl", "fieldset", "figcaption", "figure", "footer", "form",
            "h1", "h2", "h3", "h4", "h5", "h6", "header", "hgroup", "main",
            "menu", "nav", "ol", "p", "pre", "search", "section", "ul"
        };
        for (final String tag : blockTags) {
            final Document doc = parseDom("<!DOCTYPE html><p>before<" + tag + ">inside</" + tag + ">");
            final Node body = doc.getElementsByTagName("body").item(0);
            assertEquals("<body><p>before</p><" + tag + ">inside</" + tag + "></body>",
                    tree(body), "Block element <" + tag + "> must close <p>");
        }
        // <hr> is void and also closes <p>
        final Document hrDoc = parseDom("<!DOCTYPE html><p>before<hr>after");
        assertEquals("<body><p>before</p><hr></hr>after</body>",
                tree(hrDoc.getElementsByTagName("body").item(0)));
    }

    @Test
    public void searchElementHtml5Rules() throws Exception {
        // <search> closes <p>, and nested <p> stays inside <search>
        final Document d1 = parseDom("<!DOCTYPE html><p>foo<search>bar<p>baz");
        assertEquals("<body><p>foo</p><search>bar<p>baz</p></search></body>",
                tree(d1.getElementsByTagName("body").item(0)));

        // <search> isolates list items and definition list items (HTML5 special element)
        final Document d2 = parseDom("<!DOCTYPE html><li>a<search><li>b");
        assertEquals("<body><li>a<search><li>b</li></search></li></body>",
                tree(d2.getElementsByTagName("body").item(0)));

        final Document d3 = parseDom("<!DOCTYPE html><dd>a<search><dt>b");
        assertEquals("<body><dd>a<search><dt>b</dt></search></dd></body>",
                tree(d3.getElementsByTagName("body").item(0)));
    }

    // ---- §13.2.6.4.7 Void elements & optional end tags ----

    @Test
    public void voidElementsNeverHaveChildren() throws Exception {
        final String[] voids = {
            "area", "br", "embed", "hr", "img", "input", "source", "track", "wbr"
        };
        for (final String v : voids) {
            final Document doc = parseDom("<!DOCTYPE html><div><" + v + ">text</div>");
            final Element el = (Element) doc.getElementsByTagName(v).item(0);
            assertNotNull(el, "Expected <" + v + "> element");
            assertEquals(0, el.getChildNodes().getLength(), "Void element <" + v + "> must not contain children");
        }
    }

    @Test
    public void optionalEndTagsForListsOptionsHeadingsAndTables() throws Exception {
        // Lists: <li> closes <li>, <dt>/<dd> close <dt>/<dd>
        assertEquals("<body><ul><li>1</li><li>2</li></ul></body>",
                tree(parseDom("<!DOCTYPE html><ul><li>1<li>2</ul>").getElementsByTagName("body").item(0)));
        assertEquals("<body><dl><dt>k1</dt><dd>v1</dd><dt>k2</dt><dd>v2</dd></dl></body>",
                tree(parseDom("<!DOCTYPE html><dl><dt>k1<dd>v1<dt>k2<dd>v2</dl>")
                        .getElementsByTagName("body").item(0)));

        // Select: <option> closes <option>, <optgroup> closes <option> & <optgroup>
        assertEquals("<body><select><optgroup><option>a</option><option>b</option></optgroup>"
                + "<optgroup><option>c</option></optgroup></select></body>",
                tree(parseDom("<!DOCTYPE html><select><optgroup><option>a<option>b<optgroup><option>c</select>")
                        .getElementsByTagName("body").item(0)));

        // Headings h1..h6 close any open heading
        assertEquals("<body><h1>one</h1><h2>two</h2><h3>three</h3></body>",
                tree(parseDom("<!DOCTYPE html><h1>one<h2>two<h3>three</h3>")
                        .getElementsByTagName("body").item(0)));

        // Tables synthesize <tbody> and auto-close <tr>/<td>/<th>
        assertEquals("<body><table><tbody><tr><th>H1</th><th>H2</th></tr><tr><td>A</td><td>B</td></tr></tbody></table></body>",
                tree(parseDom("<!DOCTYPE html><table><tr><th>H1<th>H2<tr><td>A<td>B</table>")
                        .getElementsByTagName("body").item(0)));

        // <button> closes open <button>; nested <form> is ignored
        assertEquals("<body><button>1</button><button>2</button></body>",
                tree(parseDom("<!DOCTYPE html><button>1<button>2</button>")
                        .getElementsByTagName("body").item(0)));
        assertEquals("<body><form><input></input></form></body>",
                tree(parseDom("<!DOCTYPE html><form><form><input></form>")
                        .getElementsByTagName("body").item(0)));
    }

    // ---- §13.2.6.4.7 Inline formatting & <a> adoption ----

    @Test
    public void inlineFormattingAndAnchorAdoption() throws Exception {
        // Misnested inline formatting elements reopen
        assertEquals("<body><b><i>1</i></b><i>2</i></body>",
                tree(parseDom("<!DOCTYPE html><b><i>1</b>2</i>").getElementsByTagName("body").item(0)));

        // Directly nested <a> un-nests the outer anchor into a sibling
        final Document doc = parseDom("<!DOCTYPE html><a href=\"1\">1<a href=\"2\">2</a>");
        assertEquals("<body><a>1</a><a>2</a></body>",
                tree(doc.getElementsByTagName("body").item(0)));

        // Directly nested <nobr> un-nests into a sibling
        final Document nobrDoc = parseDom("<!DOCTYPE html><nobr>1<nobr>2</nobr>");
        assertEquals("<body><nobr>1</nobr><nobr>2</nobr></body>",
                tree(nobrDoc.getElementsByTagName("body").item(0)));
    }

    // ---- §13.2.6.4.18 <template> & <noscript> ----

    @Test
    public void templateInertContentAndNoscriptModes() throws Exception {
        // HTML5 §13.2.6.4.4: <template> before <body> is placed in <head> with inert table markup
        final Document tplHead = parseDom("<!DOCTYPE html><template><tr><td>cell</td></tr></template>");
        assertEquals("<head><template><tr><td>cell</td></tr></template></head>",
                tree(tplHead.getElementsByTagName("head").item(0)));

        // <template> inside <body> allows table rows/cells without synthesizing <table>/<tbody>
        final Document tplBody = parseDom("<!DOCTYPE html><body><template><tr><td>cell</td></tr></template></body>");
        assertEquals("<body><template><tr><td>cell</td></tr></template></body>",
                tree(tplBody.getElementsByTagName("body").item(0)));

        // <noscript> with scripting enabled (PARSE_NOSCRIPT_CONTENT=false): raw text
        final Document nsScriptOn = parseDom("<!DOCTYPE html><noscript><p>fallback</p></noscript>", false);
        assertEquals("<p>fallback</p>", nsScriptOn.getElementsByTagName("noscript").item(0).getTextContent());
        assertEquals(Node.TEXT_NODE, nsScriptOn.getElementsByTagName("noscript").item(0).getFirstChild().getNodeType());

        // <noscript> inside <body> with scripting disabled (PARSE_NOSCRIPT_CONTENT=true): parsed DOM
        final Document nsScriptOff = parseDom("<!DOCTYPE html><body><noscript><p>fallback</p></noscript></body>", true);
        assertEquals("<body><noscript><p>fallback</p></noscript></body>",
                tree(nsScriptOff.getElementsByTagName("body").item(0)));

        // HTML5 §13.2.6.4.5: <p> inside <head><noscript> closes <noscript>/<head> and opens <body>
        final Document nsInHead = parseDom("<!DOCTYPE html><noscript><p>fallback</p></noscript>", true);
        assertEquals("<body><p>fallback</p></body>",
                tree(nsInHead.getElementsByTagName("body").item(0)));
    }

    // ---- §13.2.4 Fragment parsing ----

    @Test
    public void fragmentParsingWithContextStack() throws Exception {
        final DOMFragmentParser parser = new DOMFragmentParser();
        parser.setProperty(HTMLScanner.NAMES_ELEMS, "lower");
        parser.setProperty(HTMLTagBalancer.FRAGMENT_CONTEXT_STACK, new QName[] {
            new QName(null, "html", "html", null),
            new QName(null, "body", "body", null),
            new QName(null, "table", "table", null),
            new QName(null, "tbody", "tbody", null)
        });
        final HTMLDocumentImpl doc = new HTMLDocumentImpl();
        final DocumentFragment frag = doc.createDocumentFragment();
        parser.parse(new InputSource(new StringReader("<tr><td>1<td>2")), frag);
        assertEquals("<tr><td>1</td><td>2</td></tr>", tree(frag));
    }

    // ---- §13.2.3 Encoding sniffing ----

    @Test
    public void html5EncodingSniffingMetaAndBom() throws Exception {
        // Quoted charset in <meta http-equiv="Content-Type"> (HTML5 §13.2.3.3)
        assertEquals("ä€", parseBytes(
                "<meta http-equiv=\"Content-Type\" content=\"text/html; charset='utf-8'\"><p>ä€</p>"
                        .getBytes(StandardCharsets.UTF_8)));
        assertEquals("ä€", parseBytes(
                "<meta http-equiv='Content-Type' content='text/html; charset=\"utf-8\"'><p>ä€</p>"
                        .getBytes(StandardCharsets.UTF_8)));

        // <meta charset="UTF-16"> / UTF-16LE / UTF-16BE maps to UTF-8 (HTML5 §13.2.3.4)
        for (final String label : new String[] {"UTF-16", "UTF-16LE", "UTF-16BE"}) {
            final byte[] bytes = ("<meta charset=\"" + label + "\"><p>ä€</p>").getBytes(StandardCharsets.UTF_8);
            assertEquals("ä€", parseBytes(bytes), "<meta charset=" + label + "> must decode as UTF-8");
        }

        // UTF-16LE and UTF-16BE BOMs decode as UTF-16LE / UTF-16BE (HTML5 §13.2.3.2)
        final byte[] leContent = "<p>ä€</p>".getBytes(StandardCharsets.UTF_16LE);
        final byte[] leWithBom = new byte[2 + leContent.length];
        leWithBom[0] = (byte) 0xFF;
        leWithBom[1] = (byte) 0xFE;
        System.arraycopy(leContent, 0, leWithBom, 2, leContent.length);
        assertEquals("ä€", parseBytes(leWithBom));

        final byte[] beContent = "<p>ä€</p>".getBytes(StandardCharsets.UTF_16BE);
        final byte[] beWithBom = new byte[2 + beContent.length];
        beWithBom[0] = (byte) 0xFE;
        beWithBom[1] = (byte) 0xFF;
        System.arraycopy(beContent, 0, beWithBom, 2, beContent.length);
        assertEquals("ä€", parseBytes(beWithBom));

        // x-user-defined maps to windows-1252 per WHATWG Encoding Standard
        final byte[] win1252 = new byte[] {
            '<', 'm', 'e', 't', 'a', ' ', 'c', 'h', 'a', 'r', 's', 'e', 't', '=', 'x', '-',
            'u', 's', 'e', 'r', '-', 'd', 'e', 'f', 'i', 'n', 'e', 'd', '>', '<', 'p', '>',
            (byte) 0x80, '<', '/', 'p', '>'
        };
        assertEquals("\u20AC", parseBytes(win1252));
    }

    private static String parseBytes(final byte[] bytes) throws Exception {
        final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
        parser.setProperty(HTMLScanner.NAMES_ELEMS, "lower");
        parser.parse(new XMLInputSource(null, "test", null, new ByteArrayInputStream(bytes), null));
        return parser.getDocument().getElementsByTagName("p").item(0).getTextContent();
    }
}
