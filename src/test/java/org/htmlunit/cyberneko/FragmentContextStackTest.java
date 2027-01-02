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

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link HTMLTagBalancer}'s property {@link HTMLTagBalancer#FRAGMENT_CONTEXT_STACK}.
 *
 * @author Marc Guillemot
 * @author Ronald Brill
 */
public class FragmentContextStackTest {

    private static final String NL = System.lineSeparator();
    private static final String[] FEATURES = {"http://cyberneko.org/html/features/balance-tags/document-fragment"};

    @Test
    public void simple() throws Exception {
        String expected = "(div" + NL
            + "(span" + NL
            + "\"hello" + NL
            + ")span" + NL
            + ")div" + NL;
        GeneralTest.doTest("<div><span>hello</span>", new String[] {"html", "body"}, expected, FEATURES);

        GeneralTest.doTest("<div><span>hello</span>", new String[]{}, expected, FEATURES);
        GeneralTest.doTest("<div><span>hello</span>", null, expected, FEATURES);

        expected = "(head" + NL
                + ")head" + NL
                + "(body" + NL
                + "(div" + NL
                + "(span" + NL
                + "\"hello" + NL
                + ")span" + NL
                + ")div" + NL
                + ")body" + NL;
        GeneralTest.doTest("<div><span>hello</span>", new String[] {"html"}, expected, FEATURES);
    }

    @Test
    public void tr() throws Exception {
        String expected = "(tr" + NL
            + "(td" + NL
            + "\"hello" + NL
            + ")td" + NL
            + ")tr" + NL;
        GeneralTest.doTest("<tr><td>hello</td></tr>",
                        new String[] {"html", "body", "table", "tbody"}, expected, FEATURES);
        expected = "(tbody" + NL
            + expected
            + ")tbody\n";
        GeneralTest.doTest("<tr><td>hello</td></tr>", new String[] {"html", "body", "table"}, expected, FEATURES);
        GeneralTest.doTest("<tr><td>hello</td></tr>", new String[] {"html", "body"}, "\"hello", FEATURES);
    }

    @Test
    public void fragmentShouldNotCloseContextStack() throws Exception {
        final String expected = "\"helloworld\n";
        GeneralTest.doTest("hello</div>world", new String[] {"html", "body", "div"}, expected, FEATURES);
        GeneralTest.doTest("hello</span>world", new String[] {"html", "body", "div", "span"}, expected, FEATURES);
    }

    @Test
    public void fragmentShouldNotCloseContextStackPHack() throws Exception {
        GeneralTest.doTest("<p>hello world</p>",
                            new String[] {"html", "body", "p" },
                            ")null" + NL + "(p" + NL + "\"hello world" + NL + ")p", FEATURES);
        GeneralTest.doTest("<p>hello world",
                            new String[] {"html", "body", "p" },
                            ")null" + NL + "(p" + NL + "\"hello world" + NL + ")p", FEATURES);

        GeneralTest.doTest("<p>hello world</p>",
                            new String[] {"html", "body", "p", "span"},
                            ")null" + NL + ")null" + NL + "(p" + NL + "\"hello world" + NL + ")p", FEATURES);
    }

    @Test
    public void fragmentSelect() throws Exception {
        GeneralTest.doTest("<select><option>Two</option>", new String[] {"html", "body"},
                "(select" + NL + "(option" + NL + "\"Two" + NL + ")option" + NL + ")select",
                FEATURES);
    }

    @Test
    public void fragmentOptionSelectFromStack() throws Exception {
        GeneralTest.doTest("<option>Two</option>", new String[] {"html", "body", "select"},
                "(option" + NL + "\"Two" + NL + ")option",
                FEATURES);
    }

    @Test
    public void fragmentShouldCloseSelectFromStack() throws Exception {
        GeneralTest.doTest("<select><option>Two</option>", new String[] {"html", "body", "select"},
                "(option" + NL + "\"Two" + NL + ")option",
                FEATURES);
    }

    /** An input is ignored if the select is the context, the open option is not closed. */
    @Test
    public void fragmentInputInSelect() throws Exception {
        GeneralTest.doTest("<input><option>1<input>2<option>3", new String[] {"html", "body", "select"},
                "(option" + NL + "\"12" + NL + ")option" + NL + "(option" + NL + "\"3" + NL + ")option",
                FEATURES);
    }

    /** An input closes a select inside of the fragment. */
    @Test
    public void fragmentInputClosesSelect() throws Exception {
        GeneralTest.doTest("<select><option>1<input>2", new String[] {"html", "body"},
                "(select" + NL + "(option" + NL + "\"1" + NL + ")option" + NL + ")select" + NL
                        + "(input" + NL + ")input" + NL + "\"2",
                FEATURES);
    }

    @Test
    public void fragmentTitle() throws Exception {
        GeneralTest.doTest("</> HtmlUnit", new String[] {"html", "head", "title"},
                "\"</> HtmlUnit",
                FEATURES);
    }

    @Test
    public void fragmentTextarea() throws Exception {
        GeneralTest.doTest("</> HtmlUnit", new String[] {"html", "body", "textarea"},
                "\"</> HtmlUnit",
                FEATURES);
    }

    @Test
    public void fragmentXmp() throws Exception {
        GeneralTest.doTest("</> &euro;<span>HtmlUnit<span>", new String[] {"html", "body", "xmp"},
                "\"</> &euro;<span>HtmlUnit<span>",
                FEATURES);
    }

    @Test
    public void fragmentStyle() throws Exception {
        GeneralTest.doTest(":before { content: \"</> <span>HtmlUnit<span>\" }",
                        new String[] {"html", "body", "style"},
                "\":before { content: \"</> <span>HtmlUnit<span>\" }",
                FEATURES);
    }

    @Test
    public void fragmentPlaintext() throws Exception {
        GeneralTest.doTest("</> &euro;<span>HtmlUnit<span>", new String[] {"html", "body", "plaintext"},
                "\"</> &euro;<span>HtmlUnit<span>",
                FEATURES);
    }

    @Test
    public void fragmentScript() throws Exception {
        // no end tag ends the context of a fragment, the whole input is text (as in browsers)
        GeneralTest.doTest("log('test </script>');", new String[] {"html", "body", "script"},
                "\"log('test </script>');",
                FEATURES);
    }

    @Test
    public void fragmentScript2() throws Exception {
        GeneralTest.doTest("document.section1.innerHTML = '<p>Section 1</p>';",
                        new String[] {"html", "body", "script"},
                "\"document.section1.innerHTML = '<p>Section 1</p>';",
                FEATURES);
    }

    /** Only col, template, whitespace, and comments are possible inside of a colgroup. */
    @Test
    public void colgroupIgnoresCell() throws Exception {
        final String expected = "(col" + NL
            + ")col" + NL
            + "(col" + NL
            + ")col" + NL;
        GeneralTest.doTest("<col><td>a</td><col>",
                        new String[] {"html", "body", "table", "colgroup"}, expected, FEATURES);
    }

    /** The text is ignored, the whitespace is part of the colgroup. */
    @Test
    public void colgroupIgnoresText() throws Exception {
        final String expected = "(col" + NL
            + ")col" + NL
            + "\" " + NL;
        GeneralTest.doTest("x<col>y z", new String[] {"html", "body", "table", "colgroup"}, expected, FEATURES);
    }

    /** The end tags do not create elements. */
    @Test
    public void colgroupIgnoresEndTags() throws Exception {
        final String expected = "(col" + NL
            + ")col" + NL;
        GeneralTest.doTest("</p></br></colgroup><col>",
                        new String[] {"html", "body", "table", "colgroup"}, expected, FEATURES);
    }

    /** The content of a template inside of the colgroup is not limited. */
    @Test
    public void colgroupTemplate() throws Exception {
        final String expected = "(template" + NL
            + "(p" + NL
            + "\"a" + NL
            + ")p" + NL
            + ")template" + NL;
        GeneralTest.doTest("<template><p>a</p></template>x",
                        new String[] {"html", "body", "table", "colgroup"}, expected, FEATURES);
    }

    /** The table is not part of the fragment, only the rows of the ignored one are used. */
    @Test
    public void tableIgnoresTable() throws Exception {
        final String expected = "(tbody" + NL
            + "(tr" + NL
            + "(td" + NL
            + "\"a" + NL
            + ")td" + NL
            + ")tr" + NL
            + ")tbody" + NL;
        GeneralTest.doTest("<table><tr><td>a</table>", new String[] {"html", "body", "table"}, expected, FEATURES);
    }

    /** The end tag of the ignored table ends the section. */
    @Test
    public void tableEndTagOfIgnoredTable() throws Exception {
        final String expected = "(tbody" + NL
            + "(tr" + NL
            + "(td" + NL
            + "\"a" + NL
            + ")td" + NL
            + ")tr" + NL
            + ")tbody" + NL
            + "(tbody" + NL
            + "(tr" + NL
            + "(td" + NL
            + "\"b" + NL
            + ")td" + NL
            + ")tr" + NL
            + ")tbody" + NL;
        GeneralTest.doTest("<table><tr><td>a</td></tr></table><td>b",
                        new String[] {"html", "body", "table"}, expected, FEATURES);
    }

    /** The start tags of the table and the col are ignored. */
    @Test
    public void tbodyIgnoresTableAndCol() throws Exception {
        final String expected = "(tr" + NL
            + "(td" + NL
            + "\"a" + NL
            + ")td" + NL
            + ")tr" + NL;
        GeneralTest.doTest("<table><col><tr><td>a",
                        new String[] {"html", "body", "table", "tbody"}, expected, FEATURES);
    }

    /** The start tags of the table, the section, and the row are ignored. */
    @Test
    public void trIgnoresTableSectionAndRow() throws Exception {
        final String expected = "(td" + NL
            + "\"a" + NL
            + ")td" + NL;
        GeneralTest.doTest("<table><tbody><tr><td>a",
                        new String[] {"html", "body", "table", "tr"}, expected, FEATURES);
    }

    /** An ignored start tag closes the open cell. */
    @Test
    public void trIgnoredColClosesCell() throws Exception {
        final String expected = "(td" + NL
            + "\"a" + NL
            + ")td" + NL
            + "\"b" + NL;
        GeneralTest.doTest("<td>a<col>b", new String[] {"html", "body", "table", "tr"}, expected, FEATURES);
    }

    /** An ignored start tag closes the open row. */
    @Test
    public void tbodyIgnoredCaptionClosesRow() throws Exception {
        final String expected = "(tr" + NL
            + "(td" + NL
            + "\"a" + NL
            + ")td" + NL
            + ")tr" + NL
            + "\"b" + NL;
        GeneralTest.doTest("<tr><td>a<caption>b",
                        new String[] {"html", "body", "table", "tbody"}, expected, FEATURES);
    }

    /** The end tag of a table outside of the fragment is ignored inside of a cell. */
    @Test
    public void trTableEndTagInCell() throws Exception {
        final String expected = "(td" + NL
            + "\"ab" + NL
            + ")td" + NL;
        GeneralTest.doTest("<td>a</table>b", new String[] {"html", "body", "table", "tr"}, expected, FEATURES);
    }

    /** A table inside of a cell of the fragment is a normal one. */
    @Test
    public void trNestedTable() throws Exception {
        final String expected = "(td" + NL
            + "(table" + NL
            + "(tbody" + NL
            + "(tr" + NL
            + "(td" + NL
            + "\"a" + NL
            + ")td" + NL
            + ")tr" + NL
            + ")tbody" + NL
            + ")table" + NL
            + "\"b" + NL
            + ")td" + NL;
        GeneralTest.doTest("<td><table><tr><td>a</table>b",
                        new String[] {"html", "body", "table", "tr"}, expected, FEATURES);
    }

    /** The table around the context is not needed. */
    @Test
    public void trWithoutTable() throws Exception {
        final String expected = "(td" + NL
            + "\"a" + NL
            + ")td" + NL;
        GeneralTest.doTest("<table><td>a", new String[] {"html", "body", "tr"}, expected, FEATURES);
    }
}
