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

import java.io.BufferedReader;
import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import org.htmlunit.cyberneko.util.TestUtils;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.dom.CDATASectionImpl;
import org.htmlunit.cyberneko.xerces.dom.CommentImpl;
import org.htmlunit.cyberneko.xerces.dom.CoreDocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.DocumentFragmentImpl;
import org.htmlunit.cyberneko.xerces.dom.DocumentTypeImpl;
import org.htmlunit.cyberneko.xerces.dom.NodeImpl;
import org.htmlunit.cyberneko.xerces.dom.ProcessingInstructionImpl;
import org.htmlunit.cyberneko.xerces.dom.TextImpl;
import org.junit.jupiter.params.provider.Arguments;
import org.w3c.dom.Attr;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * This test generates canonical result using the <code>Writer</code> class
 * and compares it against the expected canonical output. Simple as that.
 *
 * @author Andy Clark
 * @author Marc Guillemot
 * @author Ahmed Ashour
 * @author Ronald Brill
 */
public abstract class AbstractCanonicalTest {
    protected static final File DATA_DIR
                        = new File("src/test/resources/org/htmlunit/cyberneko/testfiles");
    protected static final File OUTOUT_DIR
                        = new File("target/data/output");

    protected static Stream<Arguments> testFiles() {
        OUTOUT_DIR.mkdirs();

        final List<File> dataFiles = new ArrayList<>();
        DATA_DIR.listFiles(new FileFilter() {
            @Override
            public boolean accept(final File file) {
                final String name = file.getName();
                if (file.isDirectory() && !"canonical".equals(name)) {
                    file.listFiles(this);
                }
                else if (name.startsWith("test") && name.endsWith(".html")) {
                    dataFiles.add(file);
                }
                return false; // we don't care to listFiles' result
            }
        });
        Collections.sort(dataFiles);
        return dataFiles.stream().map(f -> Arguments.of(f));
    }

    /**
     * Converts the value of a property from a {@code .settings} file. The fragment context stack is given
     * as path of element names, e.g. {@code html/body/script}.
     *
     * @param id the property id
     * @param value the value from the settings file
     * @return the value to pass to {@code setProperty}
     */
    protected static Object settingValue(final String id, final String value) {
        if (HTMLTagBalancer.FRAGMENT_CONTEXT_STACK.equals(id)) {
            return contextStack(value);
        }
        return value;
    }

    /**
     * @param path element names separated by {@code '/'}, e.g. {@code html/body/script}
     * @return the fragment context stack
     */
    protected static QName[] contextStack(final String path) {
        final String[] names = path.split("/");
        final QName[] stack = new QName[names.length];
        for (int i = 0; i < names.length; i++) {
            stack[i] = new QName(null, names[i], names[i], null);
        }
        return stack;
    }

    protected static String getCanonical(final File infile) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                Files.newInputStream(infile.toPath()), StandardCharsets.UTF_8))) {
            final StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString();
        }
    }

    protected static void write(final StringBuilder out, final CoreDocumentImpl doc) {
        if (doc.getXmlEncoding() != null && doc.getXmlEncoding().length() > 0) {
            out.append("xencoding ");
            out.append(TestUtils.normalize(doc.getXmlEncoding()));
            out.append('\n');
        }

        final NodeList childNodes = doc.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            final Node childNode = childNodes.item(i);

            if (childNode instanceof CDATASectionImpl impl5) {
                write(out, impl5);
            }
            else if (childNode instanceof TextImpl impl4) {
                write(out, impl4);
            }
            else if (childNode instanceof CommentImpl impl3) {
                write(out, impl3);
            }
            else if (childNode instanceof DocumentTypeImpl impl2) {
                write(out, impl2);
            }
            else if (childNode instanceof ProcessingInstructionImpl impl1) {
                write(out, impl1);
            }
            else if (childNode instanceof NodeImpl impl) {
                write(out, impl);
            }
        }
    }

    protected static void write(final StringBuilder out, final DocumentFragmentImpl doc) {
        final NodeList childNodes = doc.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            final Node childNode = childNodes.item(i);

            if (childNode instanceof CDATASectionImpl impl5) {
                write(out, impl5);
            }
            else if (childNode instanceof TextImpl impl4) {
                write(out, impl4);
            }
            else if (childNode instanceof CommentImpl impl3) {
                write(out, impl3);
            }
            else if (childNode instanceof DocumentTypeImpl impl2) {
                write(out, impl2);
            }
            else if (childNode instanceof ProcessingInstructionImpl impl1) {
                write(out, impl1);
            }
            else if (childNode instanceof NodeImpl impl) {
                write(out, impl);
            }
        }
    }

    private static void write(final StringBuilder out, final NodeImpl node) {
        out.append('(')
            .append(node.getNodeName())
            .append("\n");

        // attributes
        final NamedNodeMap attributes = node.getAttributes();
        if (attributes != null) {
            for (int i = 0; i < attributes.getLength(); i++) {
                final Node attribute = attributes.item(i);

                if (attribute instanceof Attr attr) {
                    write(out, attr);
                }
                else {
                    throw new RuntimeException("");
                }
            }
        }

        // child nodes
        final NodeList childNodes = node.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            final Node childNode = childNodes.item(i);

            if (childNode instanceof CDATASectionImpl impl5) {
                write(out, impl5);
            }
            else if (childNode instanceof TextImpl impl4) {
                write(out, impl4);
            }
            else if (childNode instanceof CommentImpl impl3) {
                write(out, impl3);
            }
            else if (childNode instanceof DocumentTypeImpl impl2) {
                write(out, impl2);
            }
            else if (childNode instanceof ProcessingInstructionImpl impl1) {
                write(out, impl1);
            }
            else if (childNode instanceof NodeImpl impl) {
                write(out, impl);
            }
            else {
                throw new RuntimeException("");
            }
        }

        out.append(')')
            .append(node.getNodeName())
            .append('\n');
    }

    private static void write(final StringBuilder out, final TextImpl text) {
        out.append('"')
            .append(TestUtils.normalize(text.getTextContent()))
            .append('\n');
    }

    private static void write(final StringBuilder out, final CDATASectionImpl cdata) {
        out.append("((CDATA\n\"")
            .append(TestUtils.normalize(cdata.getTextContent()))
            .append('\n')
            .append("))CDATA\n");
    }

    private static void write(final StringBuilder out, final CommentImpl comment) {
        out.append('#')
            .append(TestUtils.normalize(comment.getNodeValue()))
            .append('\n');
    }

    private static void write(final StringBuilder out, final ProcessingInstructionImpl processingInstruction) {
        out.append('?')
            .append(processingInstruction.getTarget());
        if (processingInstruction.getData() != null && processingInstruction.getData().length() > 0) {
            out.append(' ')
                .append(TestUtils.normalize(processingInstruction.getData()));
        }
        out.append('\n');
    }

    private static void write(final StringBuilder out, final DocumentTypeImpl documentType) {
        out.append('!');
        boolean addNl = true;
        if (documentType.getName() != null && documentType.getName().length() > 0) {
            out.append(TestUtils.normalize(documentType.getName()));
            out.append('\n');
            addNl = false;
        }
        if (documentType.getPublicId() != null && documentType.getPublicId().length() > 0) {
            out.append('p');
            out.append(TestUtils.normalize(documentType.getPublicId()));
            out.append('\n');
            addNl = false;
        }
        if (documentType.getSystemId() != null && documentType.getSystemId().length() > 0) {
            out.append('s');
            out.append(TestUtils.normalize(documentType.getSystemId()));
            out.append('\n');
            addNl = false;
        }
        if (addNl) {
            out.append('\n');
        }
    }

    private static void write(final StringBuilder out, final Attr attr) {
        out.append('A');
        if (attr.getNamespaceURI() != null && attr.getNamespaceURI().length() > 0) {
            out.append('{')
                .append(attr.getNamespaceURI())
                .append('}');
        }

        out.append(TestUtils.normalize(attr.getName()))
            .append(' ')
            .append(TestUtils.normalize(attr.getValue()))
            .append('\n');
    }
}
