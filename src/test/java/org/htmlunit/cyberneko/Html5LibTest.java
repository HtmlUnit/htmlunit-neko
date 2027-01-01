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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.htmlunit.cyberneko.parsers.SAXParser;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.ext.DefaultHandler2;

/**
 * Runs the tree construction tests of the browsers (html5lib), see the README.md next to the files.
 * The case of the names is not compared, the parser does not restore the one of names like {@code foreignObject}.
 *
 * @author Ronald Brill
 */
public class Html5LibTest {

    private static final File DIRECTORY = new File("src/test/resources/org/htmlunit/cyberneko/html5lib");
    private static final Path CURRENT_FAILURES = Path.of("target", "html5lib-known-failures.txt");

    private static final Set<String> KNOWN_FAILURES = new HashSet<>();
    private static final Map<Integer, String> FAILURES = new TreeMap<>();

    /** One test of a file; scripting is null if the result is the same with and without. */
    private record TestCase(int number, String id, String data, String context, Boolean scripting, String expected) {
        @Override
        public String toString() {
            return id + "  " + shorten(data);
        }
    }

    static List<TestCase> testCases() throws IOException {
        for (final String line : readFile(new File(DIRECTORY, "known-failures.txt")).split("\n")) {
            if (!line.isBlank()) {
                KNOWN_FAILURES.add(line.split(" ", 2)[0]);
            }
        }

        final File[] files = DIRECTORY.listFiles((dir, name) -> name.endsWith(".dat"));
        Arrays.sort(files);
        final List<TestCase> tests = new ArrayList<>();
        for (final File file : files) {
            readTests(file, tests);
        }
        return tests;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("testCases")
    public void run(final TestCase test) throws Exception {
        String actual = null;
        for (final boolean scripting : new boolean[] {false, true}) {
            if (test.scripting == null || test.scripting == scripting) {
                actual = parse(test, scripting);
                if (!test.expected.equals(actual)) {
                    FAILURES.put(test.number, test.toString());
                    break;
                }
            }
        }

        if (KNOWN_FAILURES.contains(test.id)) {
            assertNotEquals(test.expected, actual, test.id + " works, please remove it from known-failures.txt");
        }
        else {
            assertEquals(test.expected, actual, test.id + ": " + test.data);
        }
    }

    /** The list contains only tests that exist. */
    @Test
    public void knownFailures() throws Exception {
        final Set<String> ids = new HashSet<>();
        for (final TestCase test : testCases()) {
            ids.add(test.id);
        }
        assertTrue(ids.size() > 1900, "only " + ids.size() + " tests");

        final Set<String> unknown = new HashSet<>(KNOWN_FAILURES);
        unknown.removeAll(ids);
        assertEquals(Set.of(), unknown);
    }

    @AfterAll
    static void writeFailures() throws IOException {
        Files.write(CURRENT_FAILURES, FAILURES.values(), StandardCharsets.UTF_8);
    }

    private static String readFile(final File file) throws IOException {
        // git may change the line ends
        return Files.readString(file.toPath()).replace("\r", "");
    }

    private static void readTests(final File file, final List<TestCase> tests) throws IOException {
        final String name = file.getName().replace(".dat", "");
        final String content = ('\n' + readFile(file))
                // a few tests have a description in front
                .replaceAll("\n#description\n.*", "")
                .replace("\\x00", "\u0000").replace("\\x0C", "\f").replace("\\x0D", "\r");

        int index = 0;
        for (final String test : content.split("\n#data\n")) {
            if (test.isBlank()) {
                continue;
            }
            index++;

            final int errors = ('\n' + test).indexOf("\n#errors\n");
            final String data = test.substring(0, Math.max(0, errors - 1));
            final int document = test.indexOf("\n#document\n");
            final String options = test.substring(errors, document + 1);

            String context = null;
            final int contextStart = options.indexOf("#document-fragment\n");
            if (contextStart != -1) {
                context = options.substring(contextStart).split("\n")[1];
            }
            Boolean scripting = null;
            if (options.contains("\n#script-on\n")) {
                scripting = Boolean.TRUE;
            }
            else if (options.contains("\n#script-off\n")) {
                scripting = Boolean.FALSE;
            }

            final String expected = normalize(test.substring(document + "\n#document\n".length()));
            tests.add(new TestCase(tests.size(), name + '#' + index, data, context, scripting, expected));
        }
    }

    /** Converts the expected tree: names in lower case, the prefix of the attributes like in the source. */
    private static String normalize(final String tree) {
        final List<String> nodes = new ArrayList<>();
        for (final String line : tree.split("\n", -1)) {
            if (line.startsWith("| ")) {
                nodes.add(line);
            }
            // there are also empty lines between the nodes
            else if (!nodes.isEmpty() && !(line.isEmpty() && nodes.get(nodes.size() - 1).matches("(?s).*[\">]"))) {
                // text with line breaks
                nodes.add(nodes.remove(nodes.size() - 1) + '\n' + line);
            }
        }

        final StringBuilder result = new StringBuilder();
        final List<String> attributes = new ArrayList<>();
        for (String node : nodes) {
            final String value = node.substring(2).stripLeading();
            final String indent = node.substring(0, node.length() - value.length());
            if (value.startsWith("<") && !value.startsWith("<!") && !value.startsWith("<?")) {
                node = indent + value.stripTrailing().toLowerCase(Locale.ROOT);
            }
            else if (!value.startsWith("\"") && !value.startsWith("<") && value.contains("=\"")) {
                final int end = value.indexOf("=\"");
                final String name = value.substring(0, end).toLowerCase(Locale.ROOT)
                                        .replaceFirst("^(xlink|xml|xmlns) ", "$1:");
                attributes.add(indent + name + value.substring(end));
                continue;
            }
            addAttributes(attributes, result);
            result.append(node).append('\n');
        }
        addAttributes(attributes, result);
        return result.toString().stripTrailing();
    }

    private static void addAttributes(final List<String> attributes, final StringBuilder result) {
        attributes.sort(null);
        for (final String attribute : attributes) {
            result.append(attribute).append('\n');
        }
        attributes.clear();
    }

    private static String parse(final TestCase test, final boolean scripting) throws Exception {
        final SAXParser parser = new SAXParser();
        parser.setProperty("http://cyberneko.org/html/properties/names/elems", "lower");
        parser.setFeature(HTMLScanner.PARSE_NOSCRIPT_CONTENT, !scripting);
        if (test.context != null) {
            parser.setFeature("http://cyberneko.org/html/features/balance-tags/document-fragment", true);
            parser.setProperty(HTMLTagBalancer.FRAGMENT_CONTEXT_STACK, createContextStack(test.context));
        }

        final TreeBuilder builder = new TreeBuilder();
        parser.setContentHandler(builder);
        parser.setProperty("http://xml.org/sax/properties/lexical-handler", builder);
        parser.parse(new InputSource(new StringReader(test.data)));
        return builder.getResult();
    }

    private static QName[] createContextStack(final String context) {
        final List<String> names = new ArrayList<>(List.of("html"));
        if (!"html".equals(context)) {
            if (!"head".equals(context) && !"frameset".equals(context)) {
                names.add("body");
            }
            // 'svg desc' is a desc inside of a svg
            for (final String name : context.split(" ")) {
                if (!name.equals(names.get(names.size() - 1))) {
                    names.add(name);
                }
            }
        }
        return names.stream().map(name -> new QName(null, name, name, null)).toArray(QName[]::new);
    }

    private static String shorten(final String data) {
        final StringBuilder result = new StringBuilder();
        for (int i = 0; i < data.length() && result.length() < 90; i++) {
            final char c = data.charAt(i);
            if (c == '\n') {
                result.append("\\n");
            }
            else if (c < ' ' || c > '~') {
                result.append(String.format("\\u%04X", (int) c));
            }
            else {
                result.append(c);
            }
        }
        return result.toString().stripTrailing();
    }

    /** Builds the tree like it is part of the test files. */
    private static final class TreeBuilder extends DefaultHandler2 {
        private final StringBuilder result_ = new StringBuilder();
        private final StringBuilder text_ = new StringBuilder();
        private int depth_;

        private void add(final int depth, final String node) {
            result_.append("| ").append("  ".repeat(depth)).append(node).append('\n');
        }

        private void flushText() {
            if (text_.length() > 0) {
                final String text = text_.toString();
                text_.setLength(0);
                add(depth_, '"' + text + '"');
            }
        }

        String getResult() {
            flushText();
            return result_.toString().stripTrailing();
        }

        @Override
        public void startElement(final String uri, final String localName, final String qName,
                final Attributes attributes) {
            flushText();
            final String prefix = HTMLTagBalancer.SVG_URI.equals(uri) ? "svg "
                                    : HTMLTagBalancer.MATHML_URI.equals(uri) ? "math " : "";
            add(depth_++, '<' + prefix + qName.toLowerCase(Locale.ROOT) + '>');

            final List<String> list = new ArrayList<>();
            for (int i = 0; i < attributes.getLength(); i++) {
                list.add("| " + "  ".repeat(depth_) + attributes.getQName(i).toLowerCase(Locale.ROOT)
                            + "=\"" + attributes.getValue(i) + '"');
            }
            addAttributes(list, result_);

            if (isTemplate(uri, qName)) {
                add(depth_++, "content");
            }
        }

        @Override
        public void endElement(final String uri, final String localName, final String qName) {
            flushText();
            depth_ -= isTemplate(uri, qName) ? 2 : 1;
        }

        private static boolean isTemplate(final String uri, final String qName) {
            return "template".equals(qName) && !HTMLTagBalancer.SVG_URI.equals(uri)
                    && !HTMLTagBalancer.MATHML_URI.equals(uri);
        }

        @Override
        public void characters(final char[] ch, final int start, final int length) {
            text_.append(ch, start, length);
        }

        @Override
        public void ignorableWhitespace(final char[] ch, final int start, final int length) {
            text_.append(ch, start, length);
        }

        @Override
        public void comment(final char[] ch, final int start, final int length) {
            flushText();
            add(depth_, "<!-- " + new String(ch, start, length) + " -->");
        }

        @Override
        public void processingInstruction(final String target, final String data) {
            flushText();
            add(depth_, "<?" + target + ' ' + data + "?>");
        }

        @Override
        public void startDTD(final String name, final String publicId, final String systemId) {
            final String ids = '"' + toText(publicId) + "\" \"" + toText(systemId) + '"';
            add(0, "<!DOCTYPE " + toText(name) + ("\"\" \"\"".equals(ids) ? "" : ' ' + ids) + '>');
        }

        private static String toText(final String value) {
            return value == null ? "" : value;
        }
    }
}
