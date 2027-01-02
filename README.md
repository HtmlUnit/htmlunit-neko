# Htmlunit-NekoHtml Parser

[![Maven Central Version](https://img.shields.io/maven-central/v/org.htmlunit/neko-htmlunit)](https://central.sonatype.com/artifact/org.htmlunit/neko-htmlunit)
[![Build Status](https://jenkins.wetator.org/buildStatus/icon?job=HtmlUnit+-+Neko)](https://jenkins.wetator.org/view/HtmlUnit/job/HtmlUnit%20-%20Neko/)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)
[![Java Version](https://img.shields.io/badge/Java-17%2B-orange.svg)](https://www.oracle.com/java/)

The **Htmlunit-NekoHtml** Parser is a HTML scanner and tag balancer that enables application programmers to parse HTML documents
and access the information using standard XML interfaces.  
The parser can scan HTML files and "fix up" many common mistakes that human (and computer) authors make in writing HTML documents.  
NekoHTML adds missing parent elements; automatically closes elements with optional end tags; and can handle mismatched inline element tags.

## Key Features

✅ **Error Tolerant** - Handles malformed HTML gracefully  
✅ **Standards Compliant** - Follows HTML parsing specifications  
✅ **Well Tested** - Over 20,000 test cases, including the HTML parser tests of the browsers (html5lib)  
✅ **No External Dependencies** - Pure Java implementation  
✅ **Java 17 Compatible** - Works with Java 17, 21 and beyond  
✅ **Android Support** - Runs on Android platforms  

The **Htmlunit-NekoHtml** Parser is used by [HtmlUnit](https://htmlunit.sourceforge.io/).

:heart: [Sponsor this project](https://github.com/sponsors/rbri)

## Contents

- [Get it!](#get-it)
- [HowTo use](#howto-use) (DOMParser, SAXParser)
- [Features](#features)
  - [Differences to the tree of a browser](#differences-to-the-tree-of-a-browser)
  - [Limits of the tag balancer](#limits-of-the-tag-balancer)
  - [Choosing the self-closing flags](#choosing-the-self-closing-flags)
  - [Security considerations](#security-considerations)
- [Properties](#properties)
- [Migrating from 5.x to 6.x](#migrating-from-5x-to-6x)
- [Upgrade notes within 5.x](#upgrade-notes-within-5x) (5.10.0: [behavior and API changes](#behavior-and-api-changes-since-5100))
- [Migrating from 4.x to 5.x](#migrating-from-4x-to-5x) / [3.x to 4.x](#migrating-from-3x-to-4x) / [2.x to 3.x](#migrating-from-2x-to-3x)
- [Development](#start-nekohtml-development)
- [History](#history)

### Project News

**[Developer Blog](https://htmlunit.github.io/htmlunit-blog/)**

[HtmlUnit@mastodon](https://fosstodon.org/@HtmlUnit) | [HtmlUnit@bsky](https://bsky.app/profile/htmlunit.bsky.social) | [HtmlUnit@Twitter](https://twitter.com/HtmlUnit)

#### Version 6

Version 6.0.0 needs much less memory and is much faster for small documents and fragments. It also has some API changes:
**code that uses the element codes of `HTMLElements` has to be recompiled.** Please read
[Migrating from 5.x to 6.x](#migrating-from-5x-to-6x).

#### Version 5

Starting with version 5.0.0, **JDK 17 or higher is required**.  
If you are still on JDK 8, see [Legacy Support (JDK 8)](#legacy-support-jdk-8) below.


#### Important behavior changes since 5.5.0

The handling of self-closing tags (`<iframe/>`, `<script/>`, `<textarea/>`, ...) and of NUL characters was
tightened to match the HTML5 parsing rules. This also applies to **fragment parsing**: a fragment of an HTML document
has to be parsed with the HTML defaults (the slash is ignored), a fragment of an XHTML document with all three
self-closing flags enabled. If you set `ALLOW_SELFCLOSING_TAGS`, parse XHTML or parse fragments, please read
[Choosing the self-closing flags](#choosing-the-self-closing-flags) and the
[upgrade notes](#upgrade-notes-within-5x).

### Latest release Version 5.10.0 / December 16, 2026

##### Security Advisories

[CVE-2026-104828](https://nvd.nist.gov/vuln/detail/CVE-2026-104828): Fixed in versions 5.5.5+  
Htmlunit-NekoHtml Parser suffers from a mutation XSS (mXSS) vulnerability on versions below 5.5.5.
`HTMLWriterFilter` wrote the content of `<textarea>` and `<title>` without entity encoding
because both elements carry the `SPECIAL` flag in `HTMLElements`. As these elements contain escapable raw text,
the parser decodes entity references inside them, and the decoded content was written back raw.
A parse-serialize round trip therefore turned entity-encoded input into live HTML markup.

[CVE-2022-29546](https://nvd.nist.gov/vuln/detail/CVE-2022-29546): Fixed in versions 2.61.0+  
Htmlunit-NekoHtml Parser suffers from a denial of service vulnerability on versions 2.60.0 and below.
A specifically crafted input regarding the parsing of processing instructions leads to heap memory consumption.

[CVE-2022-28366](https://nvd.nist.gov/vuln/detail/CVE-2022-28366): Fixed in versions 2.27+  
Htmlunit-NekoHtml Parser suffers from a denial of service via crafted Processing Instruction vulnerability on versions 2.26 and below.

## Get it!

### Maven

Add to your `pom.xml`:

```xml
<dependency>
    <groupId>org.htmlunit</groupId>
    <artifactId>neko-htmlunit</artifactId>
    <version>5.10.0</version>
</dependency>
```

### Gradle

Add to your `build.gradle`:

```groovy
implementation group: 'org.htmlunit', name: 'neko-htmlunit', version: '5.10.0'
```

## HowTo use

### DOMParser

The DOMParser can be used together with the simple build in DOM implementation or with your own.

    final String html =
                " <!DOCTYPE html>\n"
                + "<html>\n"
                + "<body>\n"
                + "<h1>NekoHtml</h1>\n"
                + "</body>\n"
                + "</html>";

    final StringReader sr = new StringReader(html);
    final XMLInputSource in = new XMLInputSource(null, "foo", null, sr, null);

    // use the provided simple DocumentImpl
    final DOMParser parser = new DOMParser(HTMLDocumentImpl.class);
    parser.parse(in);

    HTMLDocumentImpl doc = (HTMLDocumentImpl) parser.getDocument();
    NodeList headings = doc.getElementsByTagName("h1");

### SAXParser

Using the SAXParser is straigtforward - simple provide your own org.xml.sax.ContentHandler implementation.

    final String html =
                " <!DOCTYPE html>\n"
                + "<html>\n"
                + "<body>\n"
                + "<h1>NekoHtml</h1>\n"
                + "</body>\n"
                + "</html>";

    final StringReader sr = new StringReader(html);
    final XMLInputSource in = new XMLInputSource(null, "foo", null, sr, null);

    final SAXParser parser = new SAXParser();

    ContentHandler myContentHandler = new MyContentHandler();
    parser.setContentHandler(myContentHandler);

    parser.parse(in);


### Features

The behavior of the scanner/parser can be influenced via a series of feature switches that control how the parser handles various HTML constructs and edge cases.

```java
parser.setFeature(HTMLScanner.PLAIN_ATTRIBUTE_VALUES, true);
```

#### General Processing Features

| Feature | Default | Description |
|---------|---------|-------------|
| **AUGMENTATIONS** | `false` | Include infoset augmentations in the parsing output. When enabled, provides additional metadata about the parsed elements including location information (line numbers, column numbers, character offsets). |
| **REPORT_ERRORS** | `false` | Enable detailed error reporting during parsing. When enabled, the parser will report syntax errors, malformed markup, and other parsing issues through the configured error reporter. |

#### Script and Style Processing

| Feature | Default | Description |
|---------|---------|-------------|
| **SCRIPT_STRIP_COMMENT_DELIMS** | `false` | Automatically strip HTML comment delimiters (`<!--` and `-->`) from `<script>` tag contents. Useful for handling legacy JavaScript wrapped in HTML comments. |
| **SCRIPT_STRIP_CDATA_DELIMS** | `false` | Strip XHTML CDATA delimiters (`<![CDATA[` and `]]>`) from `<script>` tag contents. Enables clean processing of XHTML-style JavaScript sections. |
| **STYLE_STRIP_COMMENT_DELIMS** | `false` | Strip HTML comment delimiters (`<!--` and `-->`) from `<style>` tag contents. Handles CSS code wrapped in HTML comments for backward compatibility. |
| **STYLE_STRIP_CDATA_DELIMS** | `false` | Strip XHTML CDATA delimiters (`<![CDATA[` and `]]>`) from `<style>` tag contents. Processes XHTML-style CSS sections cleanly. |

#### Character Encoding Features

| Feature | Default | Description |
|---------|---------|-------------|
| **IGNORE_SPECIFIED_CHARSET** | `false` | Ignore charset specifications found in `<meta http-equiv='Content-Type' content='text/html;charset=...'>` tags or `<?xml ... encoding='...'>` processing instructions. Forces the parser to use the default or manually specified encoding. As the encoding cannot change any more, byte streams are not recorded for a second decoding pass either (see `MAX_PLAYBACK_BYTES`). |

#### CDATA and Comment Processing

| Feature | Default | Description |
|---------|---------|-------------|
| **CDATA_SECTIONS** | `false` | **Controls how CDATA sections (`<![CDATA[...]]>`) are processed:**<br/><br/>**When `true` (XML-style processing):**<br/>• CDATA sections follow strict XML parsing rules<br/>• Fires three distinct events: `startCDATA()`, `characters()`, `endCDATA()`<br/>• CDATA delimiters are NOT included in character content<br/>• A section that is not closed ends with the input; its trailing `]` characters are kept<br/><br/>**When `false` (HTML-style processing - default):**<br/>• CDATA sections are treated as HTML comments<br/>• Only a single `comment()` event is fired<br/>• Opening delimiter `[CDATA[` is included in comment content<br/>• More lenient parsing for malformed sections |
| **CDATA_EARLY_CLOSING** | `true` | Allow CDATA sections to be closed by a single `>` character, following HTML specification behavior. When disabled, CDATA sections must be properly closed with `]]>`. |

#### Document Structure Features

| Feature | Default | Description |
|---------|---------|-------------|
| **OVERRIDE_DOCTYPE** | `false` | Override any existing DOCTYPE declaration with the values specified in the `DOCTYPE_PUBID` and `DOCTYPE_SYSID` properties. Useful for forcing a specific document type. |
| **INSERT_DOCTYPE** | `false` | Automatically insert a DOCTYPE declaration if none is present in the document. Uses the values from `DOCTYPE_PUBID` and `DOCTYPE_SYSID` properties. |
| **FRAGMENT_QUIRKS_MODE** | `false` | (`HTMLTagBalancer`, since 6.0.0) The document around a fragment is in quirks mode: a `<table>` inside a `<p>` does not close the `p`. Only for fragments; the mode of a whole document depends on its DOCTYPE. |
| **FOREIGN_NAMESPACES** | `true` | (`HTMLTagBalancer`, since 6.0.0) Report the namespace of the `svg` and MathML elements as defined by the HTML spec. Disable this to use only the `xmlns` attributes, e.g. for XHTML. No effect if the SAX feature `namespaces` is off. |

#### Tag and Element Processing

| Feature | Default | Description |
|---------|---------|-------------|
| **PARSE_NOSCRIPT_CONTENT** | `true` | Parse the content within `<noscript>...</noscript>` tags as regular HTML markup. When disabled, noscript content is treated as raw text up to `</noscript>` (like a browser with scripting enabled). A self-closed `<noscript/>` is only treated as an empty element if `ALLOW_SELFCLOSING_TAGS` is enabled. |
| **ALLOW_SELFCLOSING_IFRAME** | `false` | Honor the trailing slash on `<iframe/>`. When `false` (default) the slash is ignored as in HTML5: `<iframe/>` opens an element and everything up to `</iframe>` is raw text, never markup. When `true` the element is empty and the following content is parsed as markup. Independent of `ALLOW_SELFCLOSING_TAGS`. **Do not enable for untrusted HTML**, see [Security considerations](#security-considerations). |
| **ALLOW_SELFCLOSING_SCRIPT** | `false` | Honor the trailing slash on `<script/>`. When `false` (default) the slash is ignored as in HTML5 and everything up to `</script>` is script text. When `true` the element is empty and the following content is parsed as markup. Independent of `ALLOW_SELFCLOSING_TAGS`. **Do not enable for untrusted HTML**, see [Security considerations](#security-considerations). |
| **ALLOW_SELFCLOSING_TAGS** | `false` | Honor the XML-style trailing slash on all elements except `iframe` and `script` (e.g., `<div/>`, `<p/>`). This includes the elements with raw text or RCDATA content: a self-closed `noembed`, `noframes`, `noscript`, `plaintext`, `title`, `textarea`, `style` or `xmp` is an empty element and does not swallow the rest of the document. `iframe` and `script` are controlled by their own flags above; this flag does not close them. |

#### Attribute Processing

| Feature | Default | Description |
|---------|---------|-------------|
| **NORMALIZE_ATTRIBUTES** | `false` | Normalize attribute values by collapsing consecutive whitespace characters into single spaces and trimming leading/trailing whitespace. Follows XML attribute value normalization rules. |
| **PLAIN_ATTRIBUTE_VALUES** | `false` | Store both the normalized and original (plain) attribute values. When enabled, provides access to attribute values exactly as they appear in the source, before any entity resolution or normalization. |

#### Usage Examples

```java
// Enable comprehensive error reporting and augmentations
parser.setFeature(HTMLScanner.REPORT_ERRORS, true);
parser.setFeature(HTMLScanner.AUGMENTATIONS, true);

// Process CDATA sections as proper XML constructs
parser.setFeature(HTMLScanner.CDATA_SECTIONS, true);

// Handle legacy script/style sections with HTML comments
parser.setFeature(HTMLScanner.SCRIPT_STRIP_COMMENT_DELIMS, true);
parser.setFeature(HTMLScanner.STYLE_STRIP_COMMENT_DELIMS, true);

// Parse XHTML/XML input: honor the slash on every element (see "Choosing the self-closing flags")
parser.setFeature(HTMLScanner.ALLOW_SELFCLOSING_TAGS, true);
parser.setFeature(HTMLScanner.ALLOW_SELFCLOSING_IFRAME, true);
parser.setFeature(HTMLScanner.ALLOW_SELFCLOSING_SCRIPT, true);

// Normalize and preserve original attribute values
parser.setFeature(HTMLScanner.NORMALIZE_ATTRIBUTES, true);
parser.setFeature(HTMLScanner.PLAIN_ATTRIBUTE_VALUES, true);
```

#### Differences to the tree of a browser

Neko follows the parsing rules of the HTML spec, but it is a **streaming parser**: every start tag, text and end tag is sent as an
event as soon as it is known, and an event can't be taken back. A browser works on the finished tree instead. For some
invalid documents the HTML spec requires to change nodes that are already part of the tree: to move them, to wrap them or to
remove them. At this point Neko has already sent the events (and the application has already used them), so the result is different.

This is also true for the `DOMParser` and the `DOMFragmentParser`, they build the tree from the same events.

| Input | Browser | Neko |
|-------|---------|------|
| `<b>1<p>2</b>3</p>`<br/>wrongly nested formatting elements | `<b>1</b><p><b>2</b>3</p>`<br/>the `p` is moved out of the `b` | `<b>1<p>2</p></b>3<p></p>`<br/>the `p` ends together with the `b` |
| `<a href="1">1<div>2<a href="2">3</a></div>`<br/>a link inside a link | the `div` is moved out of the first link | the `div` is closed and opened again, so there are two of them |
| `<table><tr><td>1</td></tr><div>2</div></table>`<br/>content between the parts of a table | the `div` is moved in front of the `table` | the `div` stays inside the `table` |
| `<p></p><frameset>...</frameset>`<br/>a frameset after the start of the body | the `body` is removed again | the `frameset` is ignored |
| `<body>1<body class="x">2`<br/>a second `html` or `body` tag | the attributes are added to the first one | the tag is ignored |

Well-formed documents are not affected, and a missing end tag alone is usually no problem either. One exception: browsers continue an
unclosed formatting element in the next block (in `<p><b>1</p><p>2</p>` the `2` is bold too), Neko does not. An application that builds its own
tree can correct some of these cases: HtmlUnit, for example, moves the misplaced content in front of the table, and adds the
attributes of the second `body` tag with the help of a `HTMLTagBalancingListener`.

If only the position of a node is not yet clear, Neko waits with the event. The comments after `</body>` are sent when the
`body` is really closed, because more content may follow.

#### Limits of the tag balancer

The tag balancer repairs misnested and unclosed markup. Doing this takes searches on the stack of open elements, and a
crafted document can make these searches walk the whole stack for every single tag (quadratic run time), or can nest
elements so deep that every recursive tree walker overflows its stack. To keep parsing time linear and the generated tree
walkable, the balancer has a few **limits**. The defaults are listed below; every limit can be changed with a
[property](#configuring-the-limits).

**All limits described here were introduced in version 5.7.0.** Earlier versions have none of them.

For real documents the limits are never reached: they count **open elements** (the entries of the element stack, counted
from the innermost one), not characters or tags, and real pages are nested a few dozen levels deep. Only pathological input
(generated documents, fuzzer output, attacks) is affected, and it degrades to a well defined behavior: an element is nested
instead of closed, an end tag is ignored, or an element is not nested any deeper.

| Limit (property) | Default | Applies to | If the limit is hit |
|------------------|:-----:|------------|---------------------|
| `MAX_ADOPTION_DEPTH` | 100 | un-nesting of `<a>` and `<nobr>` | the new element is nested inside the open one (the old behavior) |
| `MAX_PARENT_SEARCH_DEPTH` | 100 | search for the required parent of table row/cell elements (`tr`, `td`, `th`, ...) | the parent is treated as missing and is synthesized |
| `MAX_CLOSE_SEARCH_DEPTH` | 100 | search for the open elements a start tag closes implicitly (`li`, `td`, `option`, ...) | the open element is not closed, the new element is nested |
| `MAX_CONTEXT_SEARCH_DEPTH` | 100 | the element an **end tag** closes; the check whether a `<table>`/`<form>` start tag is in table structure | the end tag is ignored like an end tag without start tag; the start tag is treated as not being in table structure |
| `MAX_ELEMENT_DEPTH` | 512 | nesting depth of the generated document | the element is reported as an empty element and does not nest any deeper |

All limits are inclusive of `html` and `body`, which are on the stack too. A distance of "100" means that an element is
found if there are at most 99 other open elements above it; with 100 or more it is out of reach.

##### Configuring the limits

Each limit is an integer property of the tag balancer (the full property names are listed below). The value can be an `Integer`
or a `String`; it has to be at least 1, otherwise the parse fails with an `IllegalArgumentException`.
Use `Integer.MAX_VALUE` to remove a limit completely.

| Property | Constant | Default |
|----------|----------|:-------:|
| `http://cyberneko.org/html/properties/balance-tags/max-adoption-depth` | `HTMLTagBalancer.MAX_ADOPTION_DEPTH` | 100 |
| `http://cyberneko.org/html/properties/balance-tags/max-parent-search-depth` | `HTMLTagBalancer.MAX_PARENT_SEARCH_DEPTH` | 100 |
| `http://cyberneko.org/html/properties/balance-tags/max-close-search-depth` | `HTMLTagBalancer.MAX_CLOSE_SEARCH_DEPTH` | 100 |
| `http://cyberneko.org/html/properties/balance-tags/max-context-search-depth` | `HTMLTagBalancer.MAX_CONTEXT_SEARCH_DEPTH` | 100 |
| `http://cyberneko.org/html/properties/balance-tags/max-element-depth` | `HTMLTagBalancer.MAX_ELEMENT_DEPTH` | 512 |

```java
// allow end tags to close elements that are up to 1000 levels down
parser.setProperty(HTMLTagBalancer.MAX_CONTEXT_SEARCH_DEPTH, 1000);

// allow deeper trees (the stack of recursive tree walkers has to cope with it!)
parser.setProperty(HTMLTagBalancer.MAX_ELEMENT_DEPTH, 2000);
```

**Be careful when raising the limits for untrusted input.** The search limits are what keeps the parsing time linear:
a limit of *n* allows one start or end tag to cost up to *n* steps, so *m* tags can cost *m x n*. A limit of 1000 is
still harmless, `Integer.MAX_VALUE` brings back the quadratic parsing time for crafted input. The element depth limit protects the code that works with the generated tree: raising it moves the
stack overflow risk into your tree walkers.

##### Un-nesting of `<a>` and `<nobr>` (`MAX_ADOPTION_DEPTH`)

Like browsers, the balancer does not nest an `<a>` (or `<nobr>`) inside an open `<a>`: the open one is closed, the new one
is opened next to it and the elements in between are re-opened (a simplified version of the HTML5 *adoption agency* algorithm).

```html
<a href="1">1<div><a href="2">2</a></div>
```

If the first `<a>` is **100 or more** open elements away, nothing is un-nested and the second anchor is nested inside the first
one as before. This bounds the number of elements that are closed and re-opened (and so the number of synthesized events)
that one start tag can cause.

*Effect:* only visible for anchors separated by 100 or more unclosed elements; the result is the pre-5.x nested tree, not an error.

##### Required parents of table elements (`MAX_PARENT_SEARCH_DEPTH`)

A `<td>` needs a `<tr>`, a `<tr>` needs a `<tbody>`, and so on. If the parent is not directly on top, the balancer searches
down the stack, but not beyond the enclosing `<table>` (a nested table never sees the rows of the outer one).
The search looks at most 99 entries below the top.

```html
<table><tr> ... 100 unclosed <div> ... <td>x</td></table>
```

Here the `<tr>` is out of reach, so the balancer synthesizes a second `<tr>` (and `<tbody>`) for the cell. With up to 99 unclosed
elements in between the original `<tr>` is found and nothing is added.

*Effect:* a table cell that is buried deeper than the limit ends up in an additional, synthesized row. The cell is not lost.
Table structure nested like this is not meaningful in real documents.

##### Implicit closing (`MAX_CLOSE_SEARCH_DEPTH`)

Many start tags close an open element: `<li>` the previous `<li>`, `<td>` the previous `<td>`, `<option>` the previous
`<option>`. The search for the element to close stops at block level elements and at the
parents of the new element, but other elements (`<span>`, `<b>`, ...) do not stop it.

```html
<ul><li>a ... 100 unclosed <span> ... <li>b</ul>
```

With up to 99 elements in between the second `<li>` closes the first one (they become siblings). With 100 or more, the first
`<li>` is out of reach and the second one is **nested** inside the spans of the first.

*Effect:* a different shape of the tree for sloppy documents that leave 100 or more inline elements open before the next
list item, table cell or option. Nothing is removed.

##### End tags and table/form context (`MAX_CONTEXT_SEARCH_DEPTH`)

An end tag closes its matching start tag and all unclosed elements above it:

```html
<div><span><span>x</div>y
```

closes both spans and the div, and `y` is outside of the div. If the matching start tag is **100 or more** open elements
below the top, the end tag is treated like an end tag **without** start tag: it is ignored, nothing is closed and following
content stays inside all the open elements.

```html
<div> ... 100 unclosed <span> ... x</div>y     <!-- the </div> is ignored, y is inside the div and the spans -->
```

The end tags of `html` and `body` are exempt: both are unique and sit at the bottom of the stack, so they always work.

The same limit is used for the check whether a `<table>` or `<form>` start tag is inside table structure but outside a cell
(a new `<table>` there closes the surrounding table, a `<form>` there is closed immediately and stays empty). If the enclosing table
structure is out of reach the tag is treated as not being in a table.

*Effect:* this is the limit most likely to be noticed. A document that opens 100 or more elements and relies on a single end
tag to close all of them gets a different tree than before: the end tag does nothing and the rest of the document is nested in the
open elements. All elements are still closed at the end of the document, and the tree stays balanced. Browsers would close the elements.

##### Maximum nesting depth (`MAX_ELEMENT_DEPTH`)

Elements that are never closed nest forever: `<s><s><s>...` builds a tree as deep as the input is long. A few kilobytes are
enough to overflow the stack of any recursive tree walker (serializers, visitors, `toString()`, ...). Browsers limit the depth
of the tree, too (Chrome: 512), and so does the balancer.

Starting with 512 open elements (including `html` and `body`) a new element does **not** become a parent any more:

- it is reported as an *empty element* (SAX: `startElement` immediately followed by `endElement`, DOM: an element without children)
- its content is added to the deepest open element
- its end tag is an ordinary unmatched end tag and is ignored

```html
<div><div><div> ... 600 times ... x
```

The tree contains 600 `div` elements, but only the first ones nest; the others are leaves, and `x` is a child of the
last element that was still able to nest. The maximum depth of the generated tree is 512 plus the one level of the last
empty element.

*Effect:* none for documents that are less than 512 levels deep. For deeper documents the structure below the limit is
flattened. Elements that need a parent of their own (for example a `<td>` without an open `<tr>`) can get lost, because their
synthesized parent cannot nest either. If your application really needs deeper trees (generated documents, for example),
raise the limit with the property `MAX_ELEMENT_DEPTH`.

##### Other limits

Two further constants only concern memory and have no influence on the result: the element stacks grow geometrically and
switch to linear growth in steps of 256k entries (`MAX_STACK_GROWTH`), and stacks that grew beyond 4096 entries are shrunk
again when the parser is reset (`MAX_RETAINED_STACK_CAPACITY`), so one huge document does not keep its memory.

The limits are covered by `HTMLTagBalancerDosTest` which parses the attacks above with large sizes and checks run time,
balance of the result and the boundaries (99 entries still work, 100 do not).

#### Important Notes

- **CDATA_SECTIONS**: This is one of the most important features for XML/XHTML compatibility. Enable it when processing XHTML documents or when you need to distinguish between CDATA sections and comments.
- **Error Reporting**: Enable `REPORT_ERRORS` during development to catch malformed HTML early.
- **Self-Closing Tags**: Browsers ignore the slash on non-void HTML elements, XML parsers honor it. Pick the flags that match the kind of input, see [Choosing the self-closing flags](#choosing-the-self-closing-flags). The defaults are the HTML5 behavior and are the safe choice.
- **NUL characters**: see [NUL characters](#nul-characters) for the replacement rules.
- **Attribute Normalization**: When `NORMALIZE_ATTRIBUTES` is enabled, whitespace handling follows XML rules, which may differ from browser behavior.

#### Choosing the self-closing flags

In HTML5 the slash of `<div/>` is ignored (the div stays open), and `<iframe/>`, `<script/>`, `<textarea/>`, `<title/>`,
`<style/>` and a few more open an element whose content is **text, not markup**, up to the matching end tag.
An XML parser (XHTML) honors the slash on every element instead. The flags select which behavior you get.

**Which flag controls which element**

| Element | The slash is honored if |
|---------|-------------------------|
| `iframe` | `ALLOW_SELFCLOSING_IFRAME` is `true` |
| `script` | `ALLOW_SELFCLOSING_SCRIPT` is `true` |
| every other element, including `noembed`, `noframes`, `noscript`, `plaintext`, `title`, `textarea`, `style`, `xmp` | `ALLOW_SELFCLOSING_TAGS` is `true` |

The `iframe` and `script` flags work on their own: `ALLOW_SELFCLOSING_TAGS=true` does **not** close `iframe` and `script`, and
`ALLOW_SELFCLOSING_IFRAME=true` also works if `ALLOW_SELFCLOSING_TAGS` is `false`.

**Recommended combinations**

| Input | `ALLOW_SELFCLOSING_TAGS` | `ALLOW_SELFCLOSING_IFRAME` | `ALLOW_SELFCLOSING_SCRIPT` |
|-------|:---:|:---:|:---:|
| **HTML document** (browser compatible, the default) | `false` | `false` | `false` |
| **XHTML / XML document** | `true` | `true` | `true` |
| **Fragment in an HTML context** (what a browser does for `innerHTML`) | `false` | `false` | `false` |
| **Fragment in an XHTML context** | `true` | `true` | `true` |
| Lenient HTML, `<div/>` should be closed | `true` | `false` | `false` |

Notes:

- A fragment follows the kind of the document it will be inserted into, not the kind of the fragment text. Use the two
  fragment rows according to that document: HTML defaults for an HTML document, all three flags for an XHTML document.
- The lenient row closes every self-closed element except `iframe` and `script`, including `<textarea/>` and `<title/>`.
  Browsers would treat these as open elements. Only use it if you know your input relies on it.
- For XHTML also set the CDATA features, as HtmlUnit does:

```java
parser.setFeature(HTMLScanner.ALLOW_SELFCLOSING_TAGS, true);
parser.setFeature(HTMLScanner.ALLOW_SELFCLOSING_IFRAME, true);
parser.setFeature(HTMLScanner.ALLOW_SELFCLOSING_SCRIPT, true);
parser.setFeature(HTMLScanner.CDATA_SECTIONS, true);
parser.setFeature(HTMLScanner.CDATA_EARLY_CLOSING, false);
parser.setFeature(HTMLScanner.SCRIPT_STRIP_CDATA_DELIMS, true);
parser.setFeature(HTMLScanner.STYLE_STRIP_CDATA_DELIMS, true);
```

**Example**: the input `<iframe/><img src="x" onerror="alert(1)"></iframe>`

| `ALLOW_SELFCLOSING_IFRAME` | Result |
|:---:|--------|
| `false` (default) | one `iframe` element, the `img` markup is its text content and stays inert, exactly as in a browser |
| `true` | an empty `iframe` followed by a live `img` element with its `onerror` attribute |

**Known limitations in XML mode.** Neko always uses the HTML scanner and tag balancer, also for XHTML. The flags make the slash
behave like in XML, but elements with raw text content are still scanned as text when they are *not* self-closed:
`<title>a<b>b</b>c</title>` in an XHTML document produces one text node `a<b>b</b>c`, not a `b` element, and the HTML content
model of the balancer still applies (for example for elements inside `head`). Use a real XML parser if you need strict XML.

#### NUL characters

A NUL character (U+0000) in the input is handled like in the HTML5 tokenizer and tree construction:

| Where | Result |
|-------|--------|
| content of `title`, `textarea`, `style`, `script`, `xmp`, `iframe`, `noframes`, `noembed`, `plaintext`, and `noscript` (if `PARSE_NOSCRIPT_CONTENT` is `false`) | replaced by U+FFFD |
| a NUL right after a `<` in one of these elements | replaced by U+FFFD |
| comments, CDATA sections and processing instructions | replaced by U+FFFD |
| tag names and attribute names | replaced by U+FFFD (since 5.10.0; before, the NUL ended the name) |
| attribute values | replaced by U+FFFD |
| regular text content (for example inside a `div`) | ignored (dropped) |
| character reference `&#0;` | U+FFFD (unchanged) |

#### Security considerations

- **Parse with the same configuration that you sanitize with.** A different treatment of the slash on `iframe`, `script`,
  `textarea`, `style`, `title`, ... turns text in one parser into live markup (including event handler attributes) in another.
  Such a parser differential is the typical way a sanitizer is bypassed.
- **Keep the defaults for untrusted HTML.** `ALLOW_SELFCLOSING_IFRAME`, `ALLOW_SELFCLOSING_SCRIPT` and `ALLOW_SELFCLOSING_TAGS` are only for
  input that really is XML/XHTML. If you cannot tell, use the HTML defaults, they match what browsers do.
- **Serializer round trips.** If you serialize parsed content with `HTMLWriterFilter`, use a version that contains both fixes:
  - [CVE-2026-104828](https://nvd.nist.gov/vuln/detail/CVE-2026-104828) (5.5.5+): older versions wrote the decoded content of
    `textarea` and `title` back without entity encoding, so serializing the result of a parse could turn encoded text into markup.
  - attribute values (5.8.0+): older versions, up to and including 5.7.0, encoded only the double quote in attribute values.
    The parser decodes character references in attribute values, so parsing the serialized output decoded them a second time
    and the value changed: `href="&amp;#106;avascript:alert(1)"` (value `&#106;avascript:alert(1)`, which passes a URL scheme
    check) was written as `href="&#106;avascript:alert(1)"` and read back as `javascript:alert(1)`.
- **Denial of service.** The tag balancer limits the work per tag and the nesting depth of the generated tree, see
  [Limits of the tag balancer](#limits-of-the-tag-balancer). With the default limits the parsing time of crafted input stays linear in the input size; be careful when you raise them.
- Neko is a parser, not a sanitizer. Use a dedicated HTML sanitizer for untrusted content and re-parse its output with the
  settings of the consumer.

### Properties

The behavior of the scanner/parser can be influenced via a series of property switches that control various aspects of parsing behavior and output formatting.

```java
parser.setProperty(HTMLScanner.ENCODING_TRANSLATOR, EncodingMap.INSTANCE);
```

#### Element and Attribute Name Handling

| Property | Values | Default | Description |
|----------|--------|---------|-------------|
| **NAMES_ELEMS** | `"upper"`, `"lower"`, `"default"` | `"default"` | Controls how HTML element names are modified during parsing. `"upper"` converts all element names to uppercase, `"lower"` converts to lowercase, and `"default"` preserves the original case. |
| **NAMES_ATTRS** | `"upper"`, `"lower"`, `"default"` | `"default"` | Controls how HTML attribute names are modified during parsing. Similar to `NAMES_ELEMS` but applies to attribute names only. |

#### Character Encoding Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| **DEFAULT_ENCODING** | `String` | `"Windows-1252"` | Sets the default character encoding to use when no encoding is specified in the document or input source. Should be a valid IANA encoding name. |
| **ENCODING_TRANSLATOR** | `EncodingTranslator` | `StandardEncodingTranslator.INSTANCE` | Provides encoding name translation from HTML meta tag labels to Java encoding names. Starting with version 4.0.0, uses `StandardEncodingTranslator` for spec-compliant behavior. Can be set to `EncodingMap.INSTANCE` for legacy behavior. |
| **MAX_PLAYBACK_BYTES** | `Integer` | `65536` | Since 5.10.0. A byte stream is recorded from its beginning, so the document can be decoded again when a `<meta>` charset or an XML declaration changes the encoding. The recording stops with the first `<meta>` charset (since 6.0.0) or when the head is over (body start tag or text); this limit caps it for a very long head. A declaration after the limit is ignored and reported as error HTML1018. Use `Integer.MAX_VALUE` to remove the limit. Nothing is recorded if a BOM was found, if `IGNORE_SPECIFIED_CHARSET` is set, or for a character stream (`Reader`). |

#### Error and Debugging Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| **ERROR_REPORTER** | `HTMLErrorReporter` | `null` | Error reporter instance for handling parsing errors and warnings. Must implement `org.htmlunit.cyberneko.HTMLErrorReporter` interface. When `null`, error reporting is disabled. |

#### Document Type Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| **DOCTYPE_PUBID** | `String` | `"-//W3C//DTD HTML 4.01 Transitional//EN"` | DOCTYPE declaration public identifier used when `INSERT_DOCTYPE` or `OVERRIDE_DOCTYPE` features are enabled. |
| **DOCTYPE_SYSID** | `String` | `"http://www.w3.org/TR/html4/loose.dtd"` | DOCTYPE declaration system identifier used when `INSERT_DOCTYPE` or `OVERRIDE_DOCTYPE` features are enabled. |

#### Performance Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| **READER_BUFFER_SIZE** | `Integer` | `616` | Size of the internal character buffer used during content scanning, at least 4 (smaller values are increased). Larger values may improve performance for large documents but use more memory. Default is optimized for cache efficiency (10 × 64 - 24 bytes). |

#### Usage Examples

```java
// Configure element and attribute name casing
parser.setProperty(HTMLScanner.NAMES_ELEMS, "upper");
parser.setProperty(HTMLScanner.NAMES_ATTRS, "lower");

// Set custom encoding handling
parser.setProperty(HTMLScanner.DEFAULT_ENCODING, "UTF-8");
parser.setProperty(HTMLScanner.ENCODING_TRANSLATOR, EncodingMap.INSTANCE);

// Configure DOCTYPE for inserted declarations
parser.setProperty(HTMLScanner.DOCTYPE_PUBID, "-//W3C//DTD XHTML 1.0 Strict//EN");
parser.setProperty(HTMLScanner.DOCTYPE_SYSID, "http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd");

// Set up error reporting
HTMLErrorReporter errorReporter = new MyCustomErrorReporter();
parser.setProperty(HTMLScanner.ERROR_REPORTER, errorReporter);

// Optimize buffer size for large documents
parser.setProperty(HTMLScanner.READER_BUFFER_SIZE, 2048);

// Allow a <meta> charset further down in a very long head
parser.setProperty(HTMLScanner.MAX_PLAYBACK_BYTES, 256 * 1024);
```

### Tag Case Handling

By default, tags inserted by the parser to fix the DOM tree are created in **lowercase** to maintain XHTML compatibility. 
For example, when the parser automatically inserts missing elements like `<html>`, `<head>`, or `<body>`, these tags will be in lowercase form.

However, you can control the case of element names using the property:
```java
parser.setProperty("http://cyberneko.org/html/properties/names/elems", "upper");
```

When this property is set to `"upper"`, the parser will create all tag names in **uppercase** instead. 
This includes both tags present in the source HTML and tags automatically inserted to balance the DOM tree.

#### Important Notes

- **Encoding Translator**: The `StandardEncodingTranslator` provides WHATWG-compliant encoding name mapping. Use `EncodingMap` only if you need legacy behavior compatibility.
- **Buffer Size**: The default buffer size is optimized for cache efficiency. Increasing it may help with very large documents but will use more memory.
- **Error Reporter**: Implementing a custom error reporter allows you to handle parsing errors according to your application's needs.
- **Name Casing**: Changing element/attribute name casing affects the output and may impact CSS selectors or JavaScript that relies on specific casing.


<a name="legacy-support-jdk-8"></a>
### Legacy Support (JDK 8)

If you need to continue using **JDK 8**, versions 4.x remain available as-is.
Ongoing maintenance and fixes for JDK 8 are only available through sponsorship —
please contact me via email to discuss options. Sponsorship provides:

- Backporting security and bug fixes to the 4.x branch
- Compatibility maintenance with older Java versions
- Timely releases for critical issues

Without sponsorship, the 4.x branch will not receive further updates.


### Last CI build
The latest builds are available from our
[Jenkins CI build server](https://jenkins.wetator.org/job/HtmlUnit%20-%20Neko/ "HtmlUnit -Neko CI")

[![Build Status](https://jenkins.wetator.org/buildStatus/icon?job=HtmlUnit+-+Neko)](https://jenkins.wetator.org/view/HtmlUnit/job/HtmlUnit%20-%20Neko/)


Read on if you want to try the latest bleeding-edge snapshot.

### Maven

Add the dependency to your `pom.xml`:

    <dependency>
        <groupId>org.htmlunit</groupId>
        <artifactId>neko-htmlunit</artifactId>
        <version>6.0.0-SNAPSHOT</version>
    </dependency>

You have to add the sonatype-central snapshot repository to your pom `repositories` section also:

    <repositories>
        <repository>
            <name>Central Portal Snapshots</name>
            <id>central-portal-snapshots</id>
            <url>https://central.sonatype.com/repository/maven-snapshots/</url>
            <releases>
                <enabled>false</enabled>
            </releases>
            <snapshots>
                <enabled>true</enabled>
            </snapshots>
        </repository>
    </repositories>

### Gradle

Add the snapshot repository and dependency to your `build.gradle`:

```groovy
repositories {
  maven { url "https://central.sonatype.com/repository/maven-snapshots" }
  // ...
}
// ...
dependencies {
    implementation group: 'org.htmlunit', name: 'neko-htmlunit', version: '6.0.0-SNAPSHOT'
  // ...
}
```


## Migrating from 5.x to 6.x

### API changes

- **Recompile code that uses the element codes** (`HTMLElements.SECTION`, `HTMLElements.UNKNOWN`, ...). The new code
  `HTMLElements.SEARCH` moved all codes from `SECTION` to `UNKNOWN` up by one, and the Java compiler copies such constants into
  the class files that use them.
- **`HTMLElements.Element` objects are shared.** All `HTMLElements` instances use the same default elements. Replace an element with
  `HTMLElements.setElement(Element)`, this only changes the one instance.
- **Do not keep `XMLAttributesImpl.Attribute` objects** after `startElement()`; the scanner uses them again for the next tag.
- Internal errors are reported as `IllegalStateException` or `UncheckedIOException` instead of a plain `RuntimeException`.

| Removed | Replacement |
|---------|-------------|
| `HTMLElements.Element.parent` and `closes` | `isParent(Element)` and `closes(short)`; the values are set with the constructor |
| `AttrImpl.type`, `AttrImpl.setType(String)`, `AttrImpl.DTD_URI` | none, the type was always `null` (there is no DTD support) |
| `NamedNodeMapImpl.nodes` (protected) | `getLength()` and `item(int)` |
| `NamedNodeMapImpl.flags`, `READONLY`, `CHANGED`, `HASDEFAULTS` (protected) | none, they were not used |

New: `SystemIdResolver.toURL(String)` and `PlaybackInputStream.close()`.

### Behavior changes

- The **`search` element** is supported: it closes an open `p`, and `li`, `dd` or `dt` inside of it do not close the ones outside.
- The whitespace in a **DOCTYPE** is optional: `<!DOCTYPEhtml>` has the name `html`, and the system identifier may follow the public
  identifier directly.
- A document that declares **UTF-16** in a `<meta>` tag or in the XML declaration is decoded as UTF-8 (HTML spec), unless it is
  already decoded as UTF-16 because of a BOM or the given encoding. Before, the declaration was ignored.
- Only the **first `<meta>` charset** counts. Before, a second one could change the encoding again.
- **Streams opened by the parser** (documents parsed from a system id) are always closed. Before, they stayed open until garbage
  collection. Streams provided by the caller are still not closed.
- System ids are opened with `java.net.URI` instead of the deprecated `URL` constructor; characters not allowed in a URI are
  percent-encoded.
- `NamedNodeMap.item()` returns `null` for a negative index (DOM spec).
- The **error handler** set with `setErrorHandler()` of `SAXParser` and `DOMParser` is called if `REPORT_ERRORS` is enabled; before, it was
  ignored. `DOMFragmentParser.getErrorHandler()` returns the handler.
- Setting the **`filters` property** replaces the filters set before; until now every call added them once more. The defaults of a
  filter no longer overwrite features and properties that are already set.

The following changes bring the result closer to the HTML spec and the browsers:

- **SVG and MathML** have their own parsing rules: HTML inside `foreignObject`, `desc` and `title` stays there (before, a `div`, `p`
  or `table` closed the `svg`), every element can be self-closed (`<svg><style/>`), `title`, `style` and `script` are no
  raw text, and a CDATA section is text instead of a comment.
- The elements inside of `svg` and `math` are reported with the **SVG and MathML namespace** (SAX and XNI), also without an `xmlns`
  attribute; HTML inside `foreignObject` no longer inherits the namespace of the `svg`. See `HTMLTagBalancer.FOREIGN_NAMESPACES`.
- **Tables**: a new cell, row, section or caption closes everything in the one before. An unclosed `h1`, `pre`, `button`... no longer makes
  the next cell a child of it. With a standards mode doctype a `table` closes an open `p`.
  A fragment is parsed in standards mode too, see `HTMLTagBalancer.FRAGMENT_QUIRKS_MODE`.
- A **fragment with a table, section, row or `colgroup` as context**: tags that are not possible at this place are ignored, e.g. a `table` in
  a `tr` (its cells are used), or everything except `col` and `template` in a `colgroup`.
- An `input` in a **fragment with a `select` as context** is ignored and no longer closes the elements around it.
- **End tags** respect the scopes of the spec: `</span>`, `</label>` or `</my-element>` do not close a `div` or `p`, `</article>` closes the
  unclosed blocks inside of it, and nothing closes elements outside of the surrounding `template`, `object`, `select` or table cell.
- The slash of a self-closed **unknown element** (`<my-element/>`) is ignored like the one of `<div/>`. It is still closed inside `svg`
  and `math`, and with `ALLOW_SELFCLOSING_TAGS`.
- **Text in front of the first tag** starts the body; it is no longer lost if only end tags follow (`a</body>b`), and a script after it is
  part of the body. Whitespace after `</body>` belongs to the body, comments there to the `html` element or the document.
- `<!foo>` and `</ foo>` are **comments**; before, they were dropped.
- **Processing instructions** follow the new rules of the HTML spec (2026): `<?target data>` and `<?target data?>` are the same. The target
  starts with a letter or `_`, followed by letters, digits, `-` and `_`, and keeps its case. Everything else (`<?xml:namespace ...>`) is a comment,
  like `<?xml-stylesheet ...?>` and a `<?xml ...?>` that is not in front of the first element. An instruction that is not closed is
  ignored. `DOMFragmentParser` no longer loses them, and `HTMLWriterFilter` writes them.
- `<image>` is reported as `img`; `rb`, `rp`, `rt` and `rtc` close each other; a `hr` in a `select` closes the open `option` and `optgroup`; `link`,
  `meta` and `style` stay in a `noscript` inside the head (`PARSE_NOSCRIPT_CONTENT`); only the whitespace of a text in a `frameset` is used.
- Numeric entities like `&#x1D800;` are no longer replaced by U+FFFD.

### Performance

Compared with 5.10.0:

| | Time | Allocated memory |
|---|---|---|
| Create a parser | -83 % | -87 % |
| Small HTML snippet, `DOMFragmentParser` | -72 % | -80 % |
| Small page (5 KB), SAX / DOM | -51 % / -35 % | -60 % / -52 % |
| Comments, `iframe`, `noframes`, `noembed` content | -63 % | -55 % |
| Big real pages, SAX | -3 to -6 % | mostly -45 to -51 % |
| Big real pages, DOM | no significant change | mostly -31 to -36 % |

A DOM kept in memory is 24 to 29 % smaller. `DOMFragmentParser` no longer takes quadratic time for a text with many entities.

## Upgrade notes within 5.x

### Behavior and API changes (since 5.10.0)

Most changes bring the parser closer to the HTML parsing rules of the browsers; documents that follow
the rules give the same result as before.

**Scanner**

- A **duplicate attribute** is ignored, the first one wins (before, both were reported).
- Only **ASCII whitespace** (TAB, LF, FF, CR, SPACE) separates attributes and ends tag names, attribute names and unquoted
  attribute values. Other characters that `Character.isWhitespace()` accepts (VT, U+2003, ...) are part of the name or value:
  `<img src=x\u000Bonerror=y>` has one attribute `src`, as in a browser. Text that consists of such characters only is
  ordinary text, for example before `<html>` it starts the body.
- A stray `/` in a start tag (`<img / src=x>`) no longer drops the following attributes.
- **NUL** in tag and attribute names, CDATA sections and processing instructions is replaced by U+FFFD, see
  [NUL characters](#nul-characters).
- A **BOM** wins over the encoding given with the input source and over a `<meta>` charset.
- A **CDATA section** that is not closed at the end of the input keeps its trailing `]` characters, and as a comment no
  `]]` is added any more.
- Raw text end tags followed by `/` or attributes (`</script foo>`) are recognized; newlines and entities right after a `<`
  in raw text and CR in `plaintext` are handled like in browsers.
- **Pull parsing** (`HTMLConfiguration.parse(false)` until it returns `false`) now sends `endDocument`; before, the open
  elements were never closed and trailing text was lost.
- Byte streams no longer take quadratic time until the body starts; the recording for a second decoding pass is limited,
  see `MAX_PLAYBACK_BYTES` in [Properties](#properties).
- **Faster** on real pages: style, script and attribute values are copied in runs instead of character by character;
  depending on the page, parsing takes 5 to 50 % less time than with 5.9.0 (most for pages with large inline styles or scripts).

**Tag balancer**

- Whitespace, comments and processing instructions **between `</head>` and `<body>`** are added to the `html` element
  after the head; before, the whitespace was dropped and comments ended up in the head.
- `option` and `optgroup` start tags follow the HTML rules; an `option` closes an `option` of its own `select` only.
- A `template` inside `head` keeps its content; `svg`, `select` and `template` are tracked on the element stack.
- `endDocument()` no longer switches the feature `ignore-outside-content` on.

**DOM**

- `Document.renameNode()` works for HTML elements, including custom element names (before: `NullPointerException` or
  `ClassCastException`).
- System ids and base URIs are resolved by the new `org.htmlunit.cyberneko.util.SystemIdResolver` (RFC 3986).

**Removed or changed API** (adjust subclasses and callers):

| Removed / changed | Replacement |
|-------------------|-------------|
| `org.htmlunit.cyberneko.xerces.util.URI` (with `URI.MalformedURIException`) | `java.net.URI`, or `SystemIdResolver.resolve()` / `expandSystemId()` |
| `HTMLScanner.systemId(String, String)` | `SystemIdResolver.expandSystemId(String, String)` |
| `HTMLScanner.fixURI(String)` (protected) | `SystemIdResolver.fixURI(String)` |
| `HTMLScanner.scanEntityRef(...)` (protected) returned `int` | returns `void` |
| `HTMLTagBalancer.fTemplateFragment`, `fOpenedSvg`, `fOpenedSelect` (protected fields) | the state is taken from the element stack |

**New API**

- `HTMLConfiguration.startIncrementalEvaluation(String)`, `startScriptCreatedParser(String)`,
  `closeScriptCreatedParser(...)` and `HTMLScanner.startScriptCreatedDocument(String)` with
  `HTMLScanner.IncrementalEvaluation`: support for `document.write()` and `document.open()` (used by HtmlUnit).
- Property `HTMLScanner.MAX_PLAYBACK_BYTES`.

### Tag balancer limits and browser like un-nesting (since 5.7.0)

- **The balancer has (configurable) limits** for the search on the stack of open elements and for the nesting depth of the
  generated tree. Documents that leave 100 or more elements open and rely on one end tag (or an implicit close) to
  close them all get a different tree than before; documents nested deeper than 512 levels are flattened. Details and examples:
  [Limits of the tag balancer](#limits-of-the-tag-balancer).

### Self-closing flags and NUL handling (since 5.6.0)

- **`ALLOW_SELFCLOSING_TAGS` no longer closes `iframe` and `script`.** Before, the general flag also closed `<iframe/>` and
  `<script/>` (a self-closed `script` was even left half closed). Now the slash on these two elements is only honored if
  `ALLOW_SELFCLOSING_IFRAME` / `ALLOW_SELFCLOSING_SCRIPT` is enabled; otherwise the content is raw text, as in HTML5.
  **If you parse XHTML/XML**, enable all three flags (see [Choosing the self-closing flags](#choosing-the-self-closing-flags)).
- **Self-closed special elements are empty elements with `ALLOW_SELFCLOSING_TAGS`.** `<noembed/>`, `<noframes/>`,
  `<noscript/>`, `<plaintext/>`, `<title/>`, `<textarea/>`, `<style/>` and `<xmp/>` no longer swallow the rest of the document as
  raw text when the flag is enabled. Without the flag nothing changes: the slash is ignored and the content is raw text.
- **NUL characters** are replaced by U+FFFD in raw text, RCDATA, comments and attribute values, and dropped in regular text
  (see [NUL characters](#nul-characters)). Before, they were passed on unchanged.
- **Fragment parsing** (`innerHTML`-like use): the flags have to match the document the fragment belongs to.
  For fragments of an **HTML** document use the HTML defaults; if you enabled `ALLOW_SELFCLOSING_TAGS` for all fragments only to
  be lenient (HtmlUnit, for example, did so before), switch it off to get the browser behavior. For fragments of an **XHTML**
  document enable all three self-closing flags, exactly as for a full XHTML page. See the table above.

## Migrating from 4.x to 5.x

Version 5.0.0 is a major release. The changes below cover everything you need to update when upgrading from any 4.x release.

### Java version requirement

5.x requires **JDK 17 or higher**. Java 8 and Java 11 are no longer supported.
If you cannot upgrade your JDK, stay on the [4.x branch](#legacy-support-jdk-8).

### HTMLElements thread-safety fix (since 4.17.0)

The shared `HTMLElements` instance no longer caches unknown elements because that cache was not thread-safe. If your code relied on the unknown-element cache, switch to `HTMLElementsWithCache` and create a new instance per parse run:

```java
// 4.x — relied on shared cache in HTMLElements (not thread-safe)
DOMParser parser = new DOMParser(HTMLDocumentImpl.class);

// 5.x — use a fresh HTMLElementsWithCache per parse run if you need the cache
HTMLElementsProvider provider = new HTMLElementsWithCache();
DOMParser parser = new DOMParser(HTMLDocumentImpl.class, provider);
```

### HTMLScanner document handler is now required (since 4.12.0)

`HTMLScanner` now enforces that a document handler is set before parsing. The null check was moved to the setter, so passing `null` will throw immediately rather than failing silently mid-parse. Ensure you always call `setContentHandler` (SAXParser) or provide a handler via the `DOMParser` constructor before calling `parse()`.

### Tag name casing for auto-inserted tags (since 4.20.0 / 4.21.0)

Auto-inserted tags (e.g. `<html>`, `<head>`, `<body>`) are now consistently produced in **lowercase** by default. If your code compared tag names assuming uppercase auto-inserted tags, update those comparisons or set the `NAMES_ELEMS` property explicitly:

```java
// Force uppercase if your code depends on it
parser.setProperty(HTMLScanner.NAMES_ELEMS, "upper");

// Or update comparisons to be case-insensitive
String name = element.getTagName().toLowerCase(Locale.ROOT);
```

### EOF handling changed from exceptions to return codes (since 4.19.0)

EOF conditions inside the scanner are now signalled via return codes rather than exceptions. This is an internal change that should not affect typical parser usage, but if you have custom `HTMLScanner` subclasses that override scanning methods and catch internal exceptions for EOF detection, review those overrides.

### SAXParser factory added (since 4.15.0)

`NekoSAXParserFactory` was added as a standard `javax.xml.parsers.SAXParserFactory` entry point. If you were constructing `SAXParser` directly and want to align with the standard JAXP pattern going forward:

```java
// New in 4.15 / available in 5.x
SAXParserFactory factory = new NekoSAXParserFactory();
javax.xml.parsers.SAXParser saxParser = factory.newSAXParser();
```

### Removed and unsupported features

- **`XMLLocator`** was simplified and some internal fields removed in 4.5.0. Custom subclasses that accessed internal locator fields will need to be updated.
- **`XMLAttributesImpl`** was simplified in 4.5.0; direct field access patterns in custom subclasses should be replaced with the public API.


## Migrating from 3.x to 4.x

Version 4.x introduces a major change in the handling of encodings - the mapping from the encoding
label found in the meta tag to the encoding to be used for parsing the document got some significant
changes. Starting with version 4.0 the mapping is now in sync with the [spec](https://encoding.spec.whatwg.org/#names-and-labels).

For this also

 * a new interface org.htmlunit.cyberneko.xerces.util.EncodingTranslator was introduced
 * a new property 'http://cyberneko.org/html/properties/encoding-translator' is now supported
   * set the property to a different EncodingTranslator if you like
 * the new class org.htmlunit.cyberneko.xerces.util.StandardEncodingTranslator implements the new mapping
 * the (old) class org.htmlunit.cyberneko.xerces.util.EncodingMap is still there; you can use this as
   encoding translator if you like to have the old translation behavior (parser.setProperty(HTMLScanner.ENCODING_TRANSLATOR, EncodingMap.INSTANCE))


## Migrating from 2.x to 3.x

Usually the upgrade should be simple:

 * change your pom.xml to switch to the new artifact
 * adjust the imports
   * net.sourceforge.htmlunit.cyberneko -> org.htmlunit.cyberneko
   * net.sourceforge.htmlunit.xerces -> org.htmlunit.cyberneko.xerces

But we have removed some features and some classes in version 3.
If you have any problems or if you miss something important for your project, please open an issue.


## Start NekoHtml Development

These instructions will get you a copy of the project up and running on your local machine for development and testing purposes. See deployment for notes on how to deploy the project on a live system.

These instructions will get you a copy of the project up and running on your local machine for development and testing purposes. See deployment for notes on how to deploy the project on a live system.

### Prerequisites

You simply only need a local maven installation.


### Building

Create a local clone of the repository and you are ready to start.

Open a command line window from the root folder of the project and call

```
mvn compile
```

### Running the tests

```
mvn test
```

`Html5LibTest` runs the HTML parser tests of the web-platform-tests project (html5lib). The tests with a different result are listed in
`src/test/resources/org/htmlunit/cyberneko/html5lib/known-failures.txt`; a test of this list that works has to be removed from it.

## Contributing

Pull Requests and and all other Community Contributions are essential for open source software.
Every contribution - from bug reports to feature requests, typos to full new features - are greatly appreciated.

## Deployment and Versioning

This part is intended for committer who are packaging a release.

* Check all your files are checked in
* Execute these mvn commands to be sure all tests are passing and everything is up to data

```
   mvn versions:display-plugin-updates
   mvn versions:display-dependency-updates
   mvn -U clean test
```

* Update the version number in pom.xml and README.md
* Commit the changes


* Build and deploy the artifacts 

```
   mvn -up clean deploy
```

* Go to [Maven Central Portal](https://central.sonatype.com/) and process the deploy
  - publish the package and wait until it is processed

* Create the version on Github
    * login to Github and open project https://github.com/HtmlUnit/htmlunit-neko
    * click Releases > Draft new release
    * fill the tag and title field with the release number (e.g. 5.0.0)
    * append 
        * neko-htmlunit-5.xx.jar
        * neko-htmlunit-5.xx.jar.asc
        * neko-htmlunit-5.xx.pom
        * neko-htmlunit-5.xx.pom.asc 
        * neko-htmlunit-5.xx-javadoc.jar
        * neko-htmlunit-5.xx-javadoc.jar.asc
        * neko-htmlunit-5.xx-sources.jar
        * neko-htmlunit-5.xx-sources.jar.asc
        * neko-htmlunit-5.xx-tests.jar
        * neko-htmlunit-5.xx-tests.jar.asc
    * and publish the release 

* Update the version number in pom.xml to start next snapshot development
* Update the htmlunit pom to use the new release

## History

HtmlUnit has been using CyberNeko HTML parser (http://nekohtml.sourceforge.net/) for a long time.
But since the development was discontinued around 2014, we started our own fork, which now has many improvements.

As of version 2.68.0, neko-htmlunit also uses its own fork of Xerces (https://github.com/apache/xerces2-j).
This forked code is integrated into the code base to further reduce the external dependencies.  
This made it possible to remove many unneeded parts and dependencies to ensure e.g. compatibility with Android.

## Authors

* **Andy Clark** (author of CyberNeko)
* **Marc Guillemot** (CyberNeko and NekoHtml)
* **Ahmed Ashour** (NekoHtml)
* **RBRi** (NekoHtml)

## License

This project is licensed under the Apache 2.0 License

## Acknowledgments

Many thanks to all of you contributing to CyberNeko/NekoHtml in the past.

## Development Tools

Special thanks to:

<a href="https://www.jetbrains.com/community/opensource/"><img src="https://resources.jetbrains.com/storage/products/company/brand/logos/jb_beam.svg" alt="JetBrains" width="42"></a>
<a href="https://www.jetbrains.com/idea/"><img src="https://resources.jetbrains.com/storage/products/company/brand/logos/IntelliJ_IDEA_icon.svg" alt="IntelliJ IDEA" width="42"></a>  
**[JetBrains](https://www.jetbrains.com/)** for providing IntelliJ IDEA under their [open source development license](https://www.jetbrains.com/community/opensource/) and

<a href="https://www.eclipse.org/"><img src="https://www.eclipse.org/eclipse.org-common/themes/solstice/public/images/logo/eclipse-foundation-grey-orange.svg" alt="Eclipse Foundation" width="80"></a>  
Eclipse Foundation for their Eclipse IDE

<a href="https://www.syntevo.com/smartgit/"><img src="https://www.syntevo.com/assets/images/logos/smartgit-8c1aa1e2.svg" alt="SmartGit" width="54"></a>  
to **[Syntevo](https://www.syntevo.com/)** for their excellent [SmartGit](https://www.smartgit.dev/)!