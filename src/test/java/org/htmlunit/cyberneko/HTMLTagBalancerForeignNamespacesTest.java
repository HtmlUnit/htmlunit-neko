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

import java.io.StringReader;

import org.htmlunit.cyberneko.filters.NamespaceBinder;
import org.htmlunit.cyberneko.parsers.SAXParser;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.junit.jupiter.api.Test;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Tests for {@link HTMLTagBalancer#FOREIGN_NAMESPACES}. The namespaces are written as prefix: {@code s:} for svg,
 * {@code m:} for MathML and {@code h:} for xhtml.
 *
 * @author Ronald Brill
 */
public class HTMLTagBalancerForeignNamespacesTest {

    private static final String SVG_XMLNS = "<svg xmlns='http://www.w3.org/2000/svg'>";

    @Test
    public void svg() throws Exception {
        assertEquals("(s:svg(s:g(s:rect)s:rect)s:g)s:svg(p)p", parse("<svg><g><rect/></g></svg><p></p>"));
        assertEquals("(s:svg(s:a)s:a(s:title)s:title)s:svg(a)a", parse("<svg><a/><title></title></svg><a></a>"));
    }

    @Test
    public void math() throws Exception {
        assertEquals("(m:math(m:mi)m:mi)m:math", parse("<math><mi>x</mi></math>"));
        assertEquals("(s:svg(s:math)s:math)s:svg", parse("<svg><math/></svg>"));
        assertEquals("(m:math(m:annotation-xml(s:svg(s:g)s:g)s:svg(m:mo)m:mo)m:annotation-xml)m:math",
                parse("<math><annotation-xml><svg><g/></svg><mo/></annotation-xml></math>"));
    }

    /** An html element ends the svg. */
    @Test
    public void breakout() throws Exception {
        assertEquals("(s:svg(s:g)s:g)s:svg(p)p(rect)rect", parse("<svg><g><p></p><rect></rect>"));
    }

    @Test
    public void htmlInsideForeignObject() throws Exception {
        assertEquals("(s:svg(s:foreignobject(p(s:svg(s:g)s:g)s:svg)p)s:foreignobject)s:svg",
                parse("<svg><foreignObject><p><svg><g/></svg></p></foreignObject></svg>"));
        assertEquals("(s:svg(s:desc(br)br)s:desc)s:svg", parse("<svg><desc><br></desc></svg>"));
    }

    /** The html elements do not inherit the namespace of the svg. */
    @Test
    public void xmlns() throws Exception {
        assertEquals("(s:svg(s:foreignobject(h:p)h:p)s:foreignobject)s:svg",
                parse(SVG_XMLNS + "<foreignObject><p></p></foreignObject></svg>"));
        assertEquals("(s:svg(s:g)s:g)s:svg(h:p)h:p", parse(SVG_XMLNS + "<g><p></p>"));
        // the value does not matter
        assertEquals("(s:svg(s:g)s:g)s:svg", parse("<svg xmlns='http://www.w3.org/1999/xhtml'><g/></svg>"));
    }

    @Test
    public void fragment() throws Exception {
        assertEquals("(s:rect)s:rect(p)p(s:path)s:path", parse("<rect/><p></p><path/>", "svg", "g"));
        assertEquals("(p)p", parse("<p></p>", "svg", "foreignobject"));
        assertEquals("(m:mo)m:mo", parse("<mo/>", "math"));
        assertEquals("(rect)rect", parse("<rect></rect>", "div"));
    }

    /** Only the xmlns attributes matter. */
    @Test
    public void disabled() throws Exception {
        final SAXParser parser = new SAXParser();
        parser.setFeature(HTMLTagBalancer.FOREIGN_NAMESPACES, false);
        assertEquals("(svg(g)g)svg", parse(parser, "<svg><g/></svg>"));
        assertEquals("(s:svg(s:g)s:g)s:svg", parse(parser, SVG_XMLNS + "<g/></svg>"));
    }

    @Test
    public void withoutNamespaces() throws Exception {
        final SAXParser parser = new SAXParser();
        parser.setFeature("http://xml.org/sax/features/namespaces", false);
        assertEquals("(svg(g)g)svg", parse(parser, "<svg><g/></svg>"));
    }

    private static String parse(final String html, final String... context) throws Exception {
        final SAXParser parser = new SAXParser();
        if (context.length > 0) {
            final QName[] stack = new QName[context.length + 2];
            stack[0] = new QName(null, "html", "html", null);
            stack[1] = new QName(null, "body", "body", null);
            for (int i = 0; i < context.length; i++) {
                stack[i + 2] = new QName(null, context[i], context[i], null);
            }
            parser.setProperty(HTMLTagBalancer.FRAGMENT_CONTEXT_STACK, stack);
        }
        return parse(parser, html);
    }

    private static String parse(final SAXParser parser, final String html) throws Exception {
        final StringBuilder result = new StringBuilder();
        parser.setFeature("http://cyberneko.org/html/features/balance-tags/document-fragment", true);
        parser.setProperty("http://cyberneko.org/html/properties/names/elems", "lower");
        parser.setContentHandler(new DefaultHandler() {
            @Override
            public void startElement(final String uri, final String localName, final String qName,
                    final Attributes attributes) {
                result.append('(').append(prefix(uri)).append(qName);
            }

            @Override
            public void endElement(final String uri, final String localName, final String qName) {
                result.append(')').append(prefix(uri)).append(qName);
            }
        });
        parser.parse(new InputSource(new StringReader(html)));
        return result.toString();
    }

    private static String prefix(final String uri) {
        return switch (uri) {
            case "" -> "";
            case HTMLTagBalancer.SVG_URI -> "s:";
            case HTMLTagBalancer.MATHML_URI -> "m:";
            case NamespaceBinder.XHTML_1_0_URI -> "h:";
            default -> uri;
        };
    }
}
