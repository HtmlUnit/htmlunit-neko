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
package org.htmlunit.cyberneko.html5libtests;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.htmlunit.cyberneko.HTMLScanner;
import org.htmlunit.cyberneko.HTMLTagBalancer;
import org.htmlunit.cyberneko.parsers.SAXParser;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.xml.sax.Attributes;
import org.xml.sax.ContentHandler;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.ext.LexicalHandler;

/**
 * Test runner that executes html5lib tests against htmlunit-neko SAX parser.
 *
 * @author Ronald Brill
 */
public class Html5LibTestRunner {

    /**
     * SAX ContentHandler that builds a tree structure compatible with html5lib
     * output format.
     */
    public static class TreeBuildingHandler implements ContentHandler, LexicalHandler {
        private List<TreeNode> nodes_ = new ArrayList<>();
        private List<TreeNode> stack_ = new ArrayList<>();
        private int errorCount_ = 0;
        private StringBuilder currentText = null;

        public TreeBuildingHandler() {
            // Document root
            final TreeNode doc = new TreeNode(TreeNode.NodeType.DOCUMENT, "#document", 0);
            nodes_.add(doc);
            stack_.add(doc);
        }

        public List<TreeNode> getNodes() {
            return nodes_;
        }

        public int getErrorCount() {
            return errorCount_;
        }

        private int getCurrentDepth() {
            return stack_.size() - 1;
        }

        private void flushText() {
            if (currentText != null && currentText.length() > 0) {
                final TreeNode textNode =
                        new TreeNode(TreeNode.NodeType.TEXT, currentText.toString(), getCurrentDepth());
                nodes_.add(textNode);
                currentText = null;
            }
        }

        @Override
        public void startElement(final String uri, final String localName,
                        final String qName, final Attributes atts) throws SAXException {
            flushText();

            final TreeNode element = new TreeNode(TreeNode.NodeType.ELEMENT,
                                        qName.toLowerCase(Locale.ROOT), getCurrentDepth());

            // Add attributes sorted lexicographically
            final List<TreeNode.Attribute> attributes = new ArrayList<>();
            for (int i = 0; i < atts.getLength(); i++) {
                final String attrName = atts.getQName(i).toLowerCase(Locale.ROOT);
                String attrValue = atts.getValue(i);
                if (attrValue == null) {
                    attrValue = "";
                }
                attributes.add(new TreeNode.Attribute(attrName, attrValue));
            }

            // Sort attributes by name (lexicographically)
            attributes.sort(Comparator.comparing(TreeNode.Attribute::getName));

            for (final TreeNode.Attribute attr : attributes) {
                element.addAttribute(attr);
            }

            nodes_.add(element);
            stack_.add(element);

            // html5lib writes the children of a template as children of its content
            // document fragment: "content" one level below the template (after the
            // attributes), the children one level below "content"
            if ("template".equals(element.getValue()) && !isInForeignContent()) {
                final TreeNode content = new TreeNode(TreeNode.NodeType.TEMPLATE_CONTENT, "content",
                                                        getCurrentDepth());
                nodes_.add(content);
                stack_.add(content);
            }
        }

        // the parser runs without namespaces; a template inside svg or math (and not inside
        // an html integration point) is a foreign element without content fragment
        private boolean isInForeignContent() {
            // the template itself is on top of the stack
            for (int i = stack_.size() - 2; i > 0; i--) {
                final TreeNode node = stack_.get(i);
                if (node.getType() != TreeNode.NodeType.ELEMENT) {
                    continue;
                }
                switch (node.getValue()) {
                    case "foreignObject", "foreignobject", "desc", "title", "annotation-xml":
                        return false;
                    case "svg", "math":
                        return true;
                    default:
                }
            }
            return false;
        }

        @Override
        public void endElement(String uri, String localName, String qName) throws SAXException {
            flushText();
            if (!stack_.isEmpty() && stack_.size() > 1) { // Don't remove document root
                final TreeNode node = stack_.remove(stack_.size() - 1);
                // the content fragment of a template ends with the template
                if (node.getType() == TreeNode.NodeType.TEMPLATE_CONTENT && stack_.size() > 1) {
                    stack_.remove(stack_.size() - 1);
                }
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) throws SAXException {
            String text = new String(ch, start, length);
            if (!text.isEmpty()) {
                if (currentText == null) {
                    currentText = new StringBuilder();
                }
                currentText.append(text);
            }
        }

        @Override
        public void comment(char[] ch, int start, int length) throws SAXException {
            flushText();
            String comment = new String(ch, start, length);
            TreeNode commentNode = new TreeNode(TreeNode.NodeType.COMMENT, comment, getCurrentDepth());
            nodes_.add(commentNode);
        }

        @Override
        public void startDTD(String name, String publicId, String systemId) throws SAXException {
            StringBuilder doctype = new StringBuilder();
            if (name != null && !name.isEmpty()) {
                doctype.append(name);
            }

            // Format: name "publicId" "systemId"
            if (publicId != null && !publicId.isEmpty()) {
                if (doctype.length() > 0) {
                    doctype.append(" ");
                }
                doctype.append("\"").append(publicId).append("\"");

                if (systemId != null && !systemId.isEmpty()) {
                    doctype.append(" \"").append(systemId).append("\"");
                }
            }
            else if (systemId != null && !systemId.isEmpty()) {
                if (doctype.length() > 0) {
                    doctype.append(" ");
                }
                // Empty publicId before systemId
                doctype.append("\"\" \"").append(systemId).append("\"");
            }

            TreeNode doctypeNode = new TreeNode(TreeNode.NodeType.DOCTYPE, doctype.toString(), 0);
            nodes_.add(doctypeNode);
        }

        @Override
        public void endDTD() throws SAXException {
            // Nothing to do
        }

        @Override
        public void startCDATA() throws SAXException {
            // CDATA sections are treated as text
        }

        @Override
        public void endCDATA() throws SAXException {
            // CDATA sections are treated as text
        }

        @Override
        public void startEntity(String name) throws SAXException {
            // Not needed for tree construction
        }

        @Override
        public void endEntity(String name) throws SAXException {
            // Not needed for tree construction
        }

        @Override
        public void setDocumentLocator(Locator locator) {
            // Not needed for basic tree construction
        }

        @Override
        public void startDocument() throws SAXException {
            // Already initialized in constructor
        }

        @Override
        public void endDocument() throws SAXException {
            flushText();
        }

        @Override
        public void startPrefixMapping(String prefix, String uri) throws SAXException {
            // Not needed for basic tree construction
        }

        @Override
        public void endPrefixMapping(String prefix) throws SAXException {
            // Not needed for basic tree construction
        }

        @Override
        public void ignorableWhitespace(char[] ch, int start, int length) throws SAXException {
            // Treat as regular characters for html5lib compatibility
            characters(ch, start, length);
        }

        @Override
        public void processingInstruction(final String target, final String data) throws SAXException {
            // Processing instructions are rare in HTML but could be added if needed
        }

        @Override
        public void skippedEntity(final String name) throws SAXException {
            // Not typically needed for HTML parsing
        }
    }

    /**
     * Tree node for building the parsed structure.
     */
    public static class TreeNode {
        public enum NodeType {
            DOCUMENT, DOCTYPE, COMMENT, ELEMENT, TEXT,
            /** The content document fragment of a template, a child of the template element. */
            TEMPLATE_CONTENT
        }

        private NodeType type_;
        private String value_;
        private List<Attribute> attributes_;
        private int depth_;

        public TreeNode(final NodeType type, final String value, final int depth) {
            type_ = type;
            value_ = value;
            depth_ = depth;
            attributes_ = new ArrayList<>();
        }

        public NodeType getType() {
            return type_;
        }

        public String getValue() {
            return value_;
        }

        public List<Attribute> getAttributes() {
            return attributes_;
        }

        public int getDepth() {
            return depth_;
        }

        public void addAttribute(final Attribute attr) {
            attributes_.add(attr);
        }

        /**
         * Convert to html5lib output format. Format: "| " + (depth * " ") + content
         */
        public List<String> toOutputLines() {
            final List<String> lines = new ArrayList<>();

            switch (type_) {
                case DOCUMENT:
                    // Document node is implicit in html5lib format, not printed
                    return lines;

                case DOCTYPE:
                    lines.add(formatLine("<!DOCTYPE " + value_ + ">"));
                    break;

                case COMMENT:
                    lines.add(formatLine("<!-- " + value_ + " -->"));
                    break;

                case ELEMENT:
                    lines.add(formatLine("<" + value_ + ">"));

                    // Add attribute lines (one level deeper)
                    for (final Attribute attr : attributes_) {
                        lines.add(formatLine(attr.getName() + "=\"" + attr.getValue() + "\"", depth_ + 1));
                    }
                    break;

                case TEXT:
                    lines.add(formatLine("\"" + value_ + "\""));
                    break;

                case TEMPLATE_CONTENT:
                    lines.add(formatLine("content"));
                    break;
            }

            return lines;
        }

        private String formatLine(final String content) {
            return formatLine(content, this.depth_);
        }

        private String formatLine(final String content, final int lineDepth) {
            final StringBuilder sb = new StringBuilder("| ");
            for (int i = 0; i < lineDepth; i++) {
                sb.append("  ");
            }
            sb.append(content);
            return sb.toString();
        }

        @Override
        public String toString() {
            final List<String> lines = toOutputLines();
            return lines.isEmpty() ? "" : lines.get(0);
        }

        /**
         * Attribute of an element.
         */
        public static class Attribute {
            private String name_;
            private String value_;

            public Attribute(final String name, final String value) {
                name_ = name;
                value_ = value;
            }

            public String getName() {
                return name_;
            }

            public String getValue() {
                return value_;
            }

            @Override
            public String toString() {
                return name_ + "=\"" + value_ + "\"";
            }
        }

    }

    /**
     * Result of running a single test.
     */
    public static class TestResult {
        private boolean passed_;
        private String message_;
        private List<String> expectedOutput_;
        private List<String> actualOutput_;
        private Exception exception_;

        public TestResult(final boolean passed, final String message) {
            passed_ = passed;
            message_ = message;
        }

        public boolean isPassed() {
            return passed_;
        }

        public String getMessage() {
            return message_;
        }

        public void setExpectedOutput(final List<String> expected) {
            expectedOutput_ = expected;
        }

        public void setActualOutput(final List<String> actual) {
            actualOutput_ = actual;
        }

        public List<String> getExpectedOutput() {
            return expectedOutput_;
        }

        public List<String> getActualOutput() {
            return actualOutput_;
        }

        public void setException(final Exception e) {
            exception_ = e;
        }

        public Exception getException() {
            return exception_;
        }
    }

    /**
     * Run a single test case.
     */
    public static TestResult runTest(final Html5LibTestParser.TestCase test) {
        try {
            final SAXParser parser = new SAXParser();
            final TreeBuildingHandler handler = new TreeBuildingHandler();

            // Set up handlers
            parser.setContentHandler(handler);
            parser.setProperty(HTMLScanner.NAMES_ELEMS, "lower");
            parser.setProperty("http://xml.org/sax/properties/lexical-handler", handler);

            if (test.getScriptingEnabled() != null) {
                final boolean scriptingEnabled = test.getScriptingEnabled();
                parser.setFeature(HTMLScanner.PARSE_NOSCRIPT_CONTENT, !scriptingEnabled);
            }

            // Fragment parsing support.
            // When a test specifies a #document-fragment context element, the #data must be
            // parsed using the HTML fragment parsing algorithm with that element as context.
            // We model this by enabling the document-fragment balance-tags feature and
            // providing a FRAGMENT_CONTEXT_STACK that reflects the ancestor chain of the
            // context element so the parser adopts the correct initial insertion mode.
            final String fragmentContext = test.getFragmentContext();
            if (fragmentContext != null) {
                parser.setFeature(
                    "http://cyberneko.org/html/features/balance-tags/document-fragment", true);
                parser.setProperty(
                    HTMLTagBalancer.FRAGMENT_CONTEXT_STACK,
                    buildFragmentContextStack(fragmentContext));
            }

            // Parse the HTML
            String html = test.getData();
            if (html == null) {
                html = "";
            }

            final StringReader reader = new StringReader(html);
            final XMLInputSource source = new XMLInputSource(null, "test", null, reader, null);
            parser.parse(source);

            // Build output from parsed tree
            final List<String> actualOutput = new ArrayList<>();
            for (final TreeNode node : handler.getNodes()) {
                actualOutput.addAll(node.toOutputLines());
            }

            // Get expected output
            final List<String> expectedOutput = normalize(test.getExpectedTree());

            // Compare tree structures
            return compareTreeOutput(expectedOutput, actualOutput);

        }
        catch (final Exception e) {
            final TestResult result = new TestResult(false, "Exception during parsing: " + e.getMessage());
            result.setException(e);
            return result;
        }
    }

    /**
     * Build the FRAGMENT_CONTEXT_STACK QName array for a given html5lib fragment context string.
     *
     * <p>Per the html5lib spec the context string takes one of three forms:
     * <ul>
     *   <li>{@code "svg <localname>"} – context element is in the SVG namespace</li>
     *   <li>{@code "math <localname>"} – context element is in the MathML namespace</li>
     *   <li>{@code "<localname>"} – context element is in the HTML namespace</li>
     * </ul>
     *
     * <p>The returned stack represents the already-open ancestor elements that the parser
     * should assume when it starts, from outermost to innermost (matching what
     * {@link HTMLTagBalancer#FRAGMENT_CONTEXT_STACK} expects).  We always include the
     * context element itself as the innermost entry, and prepend the minimal HTML ancestor
     * chain needed for correct insertion-mode initialisation:
     * <ul>
     *   <li>{@code html} context → {@code [html]}</li>
     *   <li>{@code head} context → {@code [html, head]}</li>
     *   <li>everything else → {@code [html, body, <context>]}</li>
     * </ul>
     */
    private static QName[] buildFragmentContextStack(final String fragmentContext) {
        String namespace = null; // null → HTML namespace
        String localName = fragmentContext.trim();

        if (localName.startsWith("svg ")) {
            namespace = "http://www.w3.org/2000/svg";
            localName = localName.substring(4);
        }
        else if (localName.startsWith("math ")) {
            namespace = "http://www.w3.org/1998/Math/MathML";
            localName = localName.substring(5);
        }

        final QName contextQName = new QName(null, localName, localName, namespace);

        switch (localName.toLowerCase(Locale.ROOT)) {
            case "html":
                // Context is the root element itself – no further ancestors needed.
                return new QName[] { contextQName };

            case "head":
                // Context is inside <html> but before <body>.
                return new QName[] {
                    new QName(null, "html", "html", null),
                    contextQName
                };

            default:
                // For all other HTML/SVG/MathML elements use the standard
                // html > body > <context> ancestor chain.  This covers the
                // majority of tree-construction test cases (div, table, tr,
                // td, select, template, svg elements, math elements, …).
                return new QName[] {
                    new QName(null, "html", "html", null),
                    new QName(null, "body", "body", null),
                    contextQName
                };
        }
    }

    /**
     * Removes the details of the expected tree the SAX events do not have: the svg/math prefix and
     * the case of the names inside svg and math, and the empty system id of a doctype.
     */
    private static List<String> normalize(final List<String> expected) {
        final List<String> result = new ArrayList<>(expected.size());
        final List<String> attributes = new ArrayList<>();
        for (final String line : expected) {
            final String content = line.substring(2).stripLeading();
            final String indent = line.substring(0, line.length() - content.length());
            final int equals = content.indexOf("=\"");
            if (!content.startsWith("<") && !content.startsWith("\"") && equals > 0) {
                final String name = content.substring(0, equals).toLowerCase(Locale.ROOT);
                attributes.add(indent + name.replaceFirst("^(xlink|xml|xmlns) ", "$1:") + content.substring(equals));
                continue;
            }
            // the changed names have a different order
            Collections.sort(attributes);
            result.addAll(attributes);
            attributes.clear();

            if (content.startsWith("<svg ") || content.startsWith("<math ")) {
                result.add(indent + "<" + content.substring(content.indexOf(' ') + 1).toLowerCase(Locale.ROOT));
            }
            else if (content.startsWith("<!DOCTYPE ") && content.endsWith("\" \"\">")) {
                result.add(indent + content.substring(0, content.length() - 4) + ">");
            }
            else {
                result.add(line);
            }
        }
        Collections.sort(attributes);
        result.addAll(attributes);
        return result;
    }

    /**
     * Compare expected and actual tree output.
     */
    private static TestResult compareTreeOutput(final List<String> expected, final List<String> actual) {
        // Check size first
        if (actual.size() != expected.size()) {
            final TestResult result = new TestResult(false, String
                    .format("Tree size mismatch: expected %d lines, got %d lines", expected.size(), actual.size()));
            result.setExpectedOutput(expected);
            result.setActualOutput(actual);
            return result;
        }

        // Compare line by line
        for (int i = 0; i < expected.size(); i++) {
            final String expectedLine = expected.get(i);
            final String actualLine = actual.get(i);

            if (!expectedLine.equals(actualLine)) {
                final TestResult result = new TestResult(false, String
                        .format("Line %d mismatch:%n  Expected: %s%n  Actual:   %s", i + 1, expectedLine, actualLine));
                result.setExpectedOutput(expected);
                result.setActualOutput(actual);
                return result;
            }
        }

        // All lines match
        final TestResult result = new TestResult(true, "Test passed");
        result.setExpectedOutput(expected);
        result.setActualOutput(actual);
        return result;
    }

    /**
     * Run a test with detailed output for debugging.
     */
    public static TestResult runTestVerbose(Html5LibTestParser.TestCase test) {
        System.out.println("=== Running Test ===");
        System.out.println("Input HTML:");
        System.out.println(test.getData());
        if (test.getFragmentContext() != null) {
            System.out.println("Fragment context: " + test.getFragmentContext());
        }
        System.out.println();

        TestResult result = runTest(test);

        System.out.println("Expected Output:");
        if (result.getExpectedOutput() != null) {
            for (String line : result.getExpectedOutput()) {
                System.out.println(line);
            }
        }
        System.out.println();

        System.out.println("Actual Output:");
        if (result.getActualOutput() != null) {
            for (String line : result.getActualOutput()) {
                System.out.println(line);
            }
        }
        System.out.println();

        System.out.println("Result: " + (result.isPassed() ? "PASSED" : "FAILED"));
        if (!result.isPassed()) {
            System.out.println("Reason: " + result.getMessage());
            if (result.getException() != null) {
                result.getException().printStackTrace();
            }
        }
        System.out.println();

        return result;
    }
}
