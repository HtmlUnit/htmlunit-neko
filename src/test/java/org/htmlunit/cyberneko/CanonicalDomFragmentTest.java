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
import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringTokenizer;

import org.htmlunit.cyberneko.parsers.DOMFragmentParser;
import org.htmlunit.cyberneko.xerces.dom.CoreDocumentImpl;
import org.htmlunit.cyberneko.xerces.dom.DocumentFragmentImpl;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.opentest4j.AssertionFailedError;
import org.xml.sax.InputSource;

/**
 * This test generates canonical result using the <code>Writer</code> class
 * and compares it against the expected canonical output. Simple as that.
 *
 * @author Andy Clark
 * @author Marc Guillemot
 * @author Ahmed Ashour
 * @author Ronald Brill
 */
public class CanonicalDomFragmentTest extends AbstractCanonicalTest {

    @ParameterizedTest
    @MethodSource("testFiles")
    public void runTest(final File dataFile) throws Exception {
        final String dataLines = getResult(dataFile, false, false);
        test(dataFile, dataLines);
    }

    @ParameterizedTest
    @MethodSource("testFiles")
    public void runTestWithCachedElementsProvider(final File dataFile) throws Exception {
        final String dataLines = getResult(dataFile, true, false);
        test(dataFile, dataLines);
    }

    /**
     * A parser that was used before with other fragment contexts (a normal one and a raw text one)
     * has to produce the same result as a new one.
     */
    @ParameterizedTest
    @MethodSource("testFiles")
    public void runTestWithReusedParser(final File dataFile) throws Exception {
        final String dataLines = getResult(dataFile, false, true);
        test(dataFile, dataLines);
    }

    private static void test(final File dataFile, final String dataLines) throws Exception {
        try {
            // prepare for future changes where canonical files are next to test file
            File canonicalFile = new File(dataFile.getParentFile(), dataFile.getName() + ".canonical-frg");
            if (!canonicalFile.exists()) {
                canonicalFile = new File(dataFile.getParentFile(), dataFile.getName() + ".canonical-dom");

                if (!canonicalFile.exists()) {
                    canonicalFile = new File(dataFile.getParentFile(), dataFile.getName() + ".canonical");
                }
            }

            if (!canonicalFile.exists()) {
                fail("Canonical file not found for input: " + dataFile.getAbsolutePath() + ": " + dataLines);
            }

            final File nyiFile = new File(canonicalFile.getParentFile(),
                                            dataFile.getName() + ".canonical-frg.nyi");
            if (nyiFile.exists()) {
                try {
                    assertEquals(getCanonical(canonicalFile), dataLines, dataFile.toString());
                    fail("test " + dataFile.getName() + "is marked as not yet implemented but already works");
                }
                catch (final AssertionFailedError e) {
                    // expected
                }

                assertEquals(getCanonical(nyiFile), dataLines, "NYI: " + dataFile);
            }
            else {
                assertEquals(getCanonical(canonicalFile), dataLines, dataFile.toString());
            }
        }
        catch (final AssertionFailedError e) {
            String path = dataFile.getAbsolutePath();
            path = path.substring(path.indexOf("\\testfiles\\") + 11);
            final File output = new File(OUTOUT_DIR, path + ".canonical-frg");
            Files.createDirectories(Path.of(output.getParentFile().getPath()));
            try (PrintWriter pw = new PrintWriter(Files.newOutputStream(output.toPath()))) {
                pw.print(dataLines);
            }
            throw e;
        }
    }

    private static String getResult(final File infile, final boolean cached, final boolean reused)
            throws Exception {
        try (StringWriter out = new StringWriter()) {
            final DOMFragmentParser parser;
            if (cached) {
                parser = new DOMFragmentParser(new HTMLElements.HTMLElementsWithCache(new HTMLElements()));
            }
            else {
                parser = new DOMFragmentParser();
            }

            final CoreDocumentImpl document = new CoreDocumentImpl();
            final DocumentFragmentImpl fragment = (DocumentFragmentImpl) document.createDocumentFragment();

            if (reused) {
                parser.setProperty(HTMLTagBalancer.FRAGMENT_CONTEXT_STACK, contextStack("html/body/div"));
                parser.parse(new InputSource(new StringReader("<p>x<b>y")), document.createDocumentFragment());
                parser.setProperty(HTMLTagBalancer.FRAGMENT_CONTEXT_STACK, contextStack("html/body/script"));
                parser.parse(new InputSource(new StringReader("a</script><b>")), document.createDocumentFragment());
                parser.setProperty(HTMLTagBalancer.FRAGMENT_CONTEXT_STACK, null);
            }

            final String infilename = infile.toString();
            final File insettings = new File(infilename + ".settings");
            if (insettings.exists()) {
                try (BufferedReader settings = new BufferedReader(new FileReader(insettings))) {
                    String settingline;
                    while ((settingline = settings.readLine()) != null) {
                        final StringTokenizer tokenizer = new StringTokenizer(settingline);
                        final String type = tokenizer.nextToken();
                        final String id = tokenizer.nextToken();
                        final String value = tokenizer.nextToken();
                        if ("feature".equals(type)) {
                            parser.setFeature(id, "true".equals(value));
                            /* feature not implemented
                            if (HTMLScanner.REPORT_ERRORS.equals(id)) {
                                parser.setErrorHandler(new ErrorHandler() {
                                    @Override
                                    public void warning(SAXParseException exception) throws SAXException {
                                        out.append("[warning]").append(exception.getMessage());
                                    }

                                    @Override
                                    public void fatalError(SAXParseException exception) throws SAXException {
                                        out.append("[error]").append(exception.getMessage());
                                    }

                                    @Override
                                    public void error(SAXParseException exception) throws SAXException {
                                        out.append("[error]").append(exception.getMessage());
                                    }
                                });
                            }
                            */
                        }
                        else {
                            parser.setProperty(id, settingValue(id, value));
                        }
                    }
                }
            }

            // parse
            parser.parse(infilename, fragment);

            final StringBuilder sb = new StringBuilder();

            // first the error handler output
            final BufferedReader reader = new BufferedReader(new StringReader(out.toString()));
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }

            write(sb, fragment);

            return sb.toString();
        }
    }
}
