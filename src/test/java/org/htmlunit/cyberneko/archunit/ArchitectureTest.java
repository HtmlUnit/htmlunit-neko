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
package org.htmlunit.cyberneko.archunit;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.util.Set;

import org.htmlunit.cyberneko.HTMLScanner;
import org.htmlunit.cyberneko.filters.HTMLWriterFilter;
import org.htmlunit.cyberneko.sax.helpers.NekoParserAdapter;
import org.htmlunit.cyberneko.sax.helpers.NekoSAXParserAdapter;
import org.htmlunit.cyberneko.xerces.util.DefaultErrorHandler;
import org.junit.jupiter.api.Test;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * Architecture rules for the main classes, checked with ArchUnit.
 *
 * @author Ronald Brill
 */
public class ArchitectureTest {

    private static final String NEKO = "org.htmlunit.cyberneko";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(NEKO);

    /** The packages below org.htmlunit.cyberneko do not depend on each other in a cycle. */
    @Test
    public void noPackageCycles() {
        slices().matching(NEKO + ".(*)..").should().beFreeOfCycles().check(CLASSES);
    }

    /** The Xerces fork does not know the HTML parser built on it. */
    @Test
    public void xercesIsIndependent() {
        noClasses().that().resideInAPackage(NEKO + ".xerces..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(NEKO, NEKO + ".filters..", NEKO + ".parsers..", NEKO + ".html..", NEKO + ".sax..")
            .check(CLASSES);
    }

    /** io and util are helpers; they do not use the scanner, the balancer, filters, parsers or the DOM. */
    @Test
    public void ioAndUtilAreHelpers() {
        noClasses().that().resideInAnyPackage(NEKO + ".io..", NEKO + ".util..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(NEKO, NEKO + ".filters..", NEKO + ".parsers..", NEKO + ".html..",
                    NEKO + ".xerces.dom..", NEKO + ".xerces.parsers..")
            .check(CLASSES);
    }

    /** The HTML DOM does not depend on the parser that fills it. */
    @Test
    public void htmlDomDoesNotUseTheParser() {
        noClasses().that().resideInAPackage(NEKO + ".html.dom..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(NEKO, NEKO + ".filters..", NEKO + ".parsers..")
            .check(CLASSES);
    }

    /** Case conversion without a locale breaks with a Turkish default locale ("TITLE" -> "tıtle"). */
    @Test
    public void caseConversionWithLocale() {
        noClasses().should().callMethod(String.class, "toLowerCase")
            .orShould().callMethod(String.class, "toUpperCase")
            .because("String.toLowerCase()/toUpperCase() use the default locale; pass Locale.ROOT")
            .check(CLASSES);
    }

    /** HTML whitespace is only TAB, LF, FF, CR and SPACE (F19); the Xerces fork keeps its XML rules. */
    @Test
    public void htmlWhitespace() {
        noClasses().that().resideOutsideOfPackage(NEKO + ".xerces..")
            .should().callMethod(Character.class, "isWhitespace", char.class)
            .orShould().callMethod(Character.class, "isWhitespace", int.class)
            .orShould().callMethod(Character.class, "isSpaceChar", char.class)
            .because("only ASCII whitespace counts in HTML, use HTMLScanner.isHtmlWhitespace()")
            .check(CLASSES);
    }

    /** No conversion between bytes and characters with the platform default charset. */
    @Test
    public void noDefaultCharset() {
        noClasses().should().callMethod(String.class, "getBytes")
            .orShould().callConstructor(String.class, byte[].class)
            .orShould().callConstructor(String.class, byte[].class, int.class, int.class)
            .orShould().callConstructor(InputStreamReader.class, InputStream.class)
            .because("the result would depend on the platform default charset")
            .check(CLASSES);
    }

    /** The standard streams are only for the debug output of the scanner and for the documented defaults. */
    @Test
    public void standardStreams() {
        noClasses().that(not(belongToAnyOf(HTMLScanner.class, HTMLWriterFilter.class, DefaultErrorHandler.class)))
            .should().accessField(System.class, "out")
            .orShould().accessField(System.class, "err")
            .orShould().callMethod(Throwable.class, "printStackTrace")
            .because("a library reports through its error handler, not on the console")
            .check(CLASSES);
    }

    /** A library does not log through java.util.logging or end the JVM. */
    @Test
    public void noLoggingNoExit() {
        NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING.check(CLASSES);
        noClasses().should().callMethod(System.class, "exit", int.class).check(CLASSES);
    }

    /** Public static fields are constants. */
    @Test
    public void publicStaticFieldsAreFinal() {
        fields().that().areStatic().and().arePublic().should().beFinal().check(CLASSES);
    }

    /** Exceptions say what went wrong: no plain Throwable, Exception or RuntimeException. */
    @Test
    public void noGenericExceptions() {
        NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS.check(CLASSES);
    }

    /** Class.newInstance() is deprecated since Java 9 and passes checked exceptions of the constructor through. */
    @Test
    public void noClassNewInstance() {
        noClasses().should().callMethod(Class.class, "newInstance")
            .because("use getDeclaredConstructor().newInstance()")
            .check(CLASSES);
    }

    /** The URL constructors are deprecated since Java 20. */
    @Test
    public void noUrlConstructors() {
        noClasses().should().callConstructorWhere(DescribedPredicate.describe("a URL constructor",
                call -> call.getTargetOwner().isEquivalentTo(URL.class)))
            .because("use SystemIdResolver.toURL() or URI.toURL()")
            .check(CLASSES);
    }

    /** Deprecated JDK API only in the SAX 1 adapters, whose purpose is to offer it. */
    @Test
    public void noDeprecatedJdkApi() {
        noClasses().that(not(belongToAnyOf(NekoParserAdapter.class, NekoSAXParserAdapter.class)))
            .should().dependOnClassesThat().areAnnotatedWith(Deprecated.class)
            .check(CLASSES);
    }

    /**
     * The public fields that are not final; they are written in hot paths of the scanner and
     * the balancer or by HTMLElements itself. No new ones.
     */
    private static final Set<String> PUBLIC_MUTABLE_FIELDS = Set.of(
            NEKO + ".HTMLElements$Element.parent",
            NEKO + ".HTMLNamedEntitiesParser$State.endNode_",
            NEKO + ".HTMLNamedEntitiesParser$State.isMatch_",
            NEKO + ".HTMLNamedEntitiesParser$State.resolvedValue_",
            NEKO + ".HTMLTagBalancer$Info.attributes",
            NEKO + ".HTMLTagBalancer$InfoStack.data",
            NEKO + ".HTMLTagBalancer$InfoStack.length",
            NEKO + ".HTMLTagBalancer$InfoStackWithOpenCounters.data",
            NEKO + ".HTMLTagBalancer$InfoStackWithOpenCounters.length");

    /** Public instance fields are final, except the known ones. */
    @Test
    public void publicFieldsAreFinal() {
        fields().that().arePublic().and().areNotStatic()
            .and(DescribedPredicate.describe("are not one of the known mutable fields",
                    (JavaField field) -> !PUBLIC_MUTABLE_FIELDS.contains(field.getFullName())))
            .should().beFinal()
            .check(CLASSES);
    }
}
