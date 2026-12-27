# Performance & Memory Optimization Summary

## Overview

This branch (`perf/scanner-balancer-dom-optimizations`, branched from `master` at `2f79d27`) delivers end-to-end CPU throughput, allocation-pressure, and retained-heap optimizations across initialization, byte decoding, scanning, namespace binding, tag balancing, and DOM construction.

**Constraints preserved:**
- **Zero existing test files modified** and **zero test regressions** (all 17,295 original tests + 11 new unit tests pass).
- All 15 ArchUnit rules in `ArchitectureTest` pass unchanged.
- `HTMLScanner.READER_BUFFER_SIZE` default (`616`) preserved to maintain `.canonical-xni` chunk boundaries.
- `SimpleArrayList` growth formula (`(length << 1) + 2`) preserved unchanged.
- `FastUtf8Reader` preserves byte-for-byte parity with `InputStreamReader(..., StandardCharsets.UTF_8)` (including surrogate and maximal-subpart `\uFFFD` decoding).
- `NamespaceSupport.reset()` semantics and `HTMLTagBalancer.Info`'s `public final` fields (`element`, `qname`) preserved.

**Environment:** Ubuntu 24.04 (Linux), OpenJDK `21.0.13.0.3`, Maven `3.9.15`, compiled targeting Java `17`.

---

## Benchmark & Memory Results

Measured against a 425 KB realistic HTML document (40 iterations) and the 990-file corpus (3 iterations):

| Metric | Baseline | Phase 1 (Init/IO) | Phase 2 (Scanner) | Phase 3 (Balancer/NS) | Phase 4 (DOM) | Final (Phase 5) | Overall Gain |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| **XNI reused (bytes, 425 KB)** | 21.570 ms/iter | 17.180 ms/iter | 15.255 ms/iter | 11.624 ms/iter | 13.716 ms/iter | 12.905–13.118 ms/iter | **-39.2% to -40.2%** |
| **XNI reused (`StringReader`, 425 KB)** | 16.168 ms/iter | 13.679 ms/iter | 11.107 ms/iter | 9.220 ms/iter | 9.573 ms/iter | 9.370–9.765 ms/iter | **-39.6% to -42.0%** |
| **SAX reused (bytes, 425 KB)** | 14.640 ms/iter | 15.539 ms/iter | 10.935 ms/iter | 10.131 ms/iter | 10.810 ms/iter | 10.387 ms/iter | **-29.1%** |
| **DOM reused (bytes, 425 KB)** | 21.261 ms/iter | 21.858 ms/iter | 19.013 ms/iter | 15.889 ms/iter | 15.698 ms/iter | 14.951 ms/iter | **-29.7% (1.42×)** |
| **DOM fresh parser (990-file corpus)** | 205.491 ms/iter | 113.382 ms/iter | 136.045 ms/iter | 88.527 ms/iter | 77.301 ms/iter | 77.627 ms/iter | **-62.2% (2.65×)** |
| **Retained DOM heap (per 425 KB doc)** | 4.07 MB | 4.06 MB | 2.28 MB | 2.30 MB | 2.06 MB | **2.05 MB** | **-49.6% (~2× smaller)** |
| **Full `mvn test` suite** | 49.936 s | 36.138 s | 29.145 s | 33.408 s | 34.079 s | 37.120 s | **-25.7%** |

*Additional JFR highlights:*
- `HTMLTagBalancer.Info` + `QName` allocation pressure in XNI dropped from **60.0%** (Phase 4 JFR) down to **5.1%** (Phase 5 JFR) after introducing element-code-indexed `Info` pooling.
- `StringUTF16.compress` allocation pressure in XNI dropped from **28.4%** (baseline) to **10.9%** (Phase 4 JFR) after adding `NameSymbolTable`.

---

## Summary of Changes

**Diff scope:** 25 existing production files modified (`+1,704 / -738` lines), 3 new production classes (`726` lines), 2 new unit test classes (`299` lines), **0 existing test files modified**.

### 1. Initialization, Lookup Maps & I/O
- **`HTMLElements.java`**
  - Moved built-in element definitions, `DEFAULT_NO_SUCH_ELEMENT`, `DEFAULT_ELEMENTS_BY_CODE`, and `DEFAULT_ELEMENTS_BY_NAME` into a shared `static {}` block with copy-on-write on `setElement()` and lazy `elementsByNameForReference_`.
  - Replaced stream/forEach setup in `setupOptimizedVersions()` with plain loops.
  - Added `needsLowerCase(String)` ASCII check in `HTMLElements` and `HTMLElementsWithCache` to avoid `toLowerCase(Locale.ROOT)` and redundant map lookups.
  - Bounded `HTMLElementsWithCache.unknownElements_` at `MAX_UNKNOWN_CACHE_SIZE = 512`.
  - Added bitmasks (`closesMask0_`, `closesMask1_`, `closesMask2_`, `hasClosesOverflow_`) for O(1) `Element.closes(short)`.
  - Unrolled `len == 1` in `Element.isParent(Element)`.
- **`FastHashMap.java`**: Added reference-identity fast path (`k == key ||`) in `get(K)`.
- **`HTMLConfiguration.java`**: Replaced `ArrayList<String>` with pre-sized `HashSet<String>` for recognized features (64) and properties (32); pre-sized internal maps/lists.
- **`StandardEncodingTranslator.java`**: Pre-sized `ENCODING_FROM_LABEL` to 512 and added pre-flattened `LABEL_TO_JAVA_ENCODING` for direct lookups before `trim().toLowerCase(Locale.ROOT)`.
- **`EncodingMap.java`**: Pre-sized `IANA_2_JAVA_MAP` to 512.
- **`PlaybackInputStream.java`**: Reduced `INITIAL_BUFFER_SIZE` from `8192` to `512`, avoided `getClass().getSimpleName()` in `detectBomEncoding()` for standard JDK streams, and skipped `Arrays.copyOf` in `releaseBuffer()` when length `<= 8`.
- **`MiniStack.java`**: Switched `push()` growth to doubling (`Math.max(8, length << 1)`) and narrowed `clear()` to `[0, pos_ + 1)`.

### 2. Scanner, Fast Readers & Symbol Table
- **`NameSymbolTable.java`** *(new)*: Shared immutable 1024-slot open-addressed table of common HTML/SVG/MathML element names (lower + upper) and attribute names, plus lazily allocated, bounded per-instance 256-slot direct-mapped caches for dynamic names (max length 64) and short attribute values (max length 32). Laziness avoids eager 4 KB allocations per fresh `HTMLScanner`.
- **`FastUtf8Reader.java`** *(new)*: Unsynchronized UTF-8 `Reader` with a 2048-byte buffer, single-bound ASCII inner loop (`Math.min(bl - bp, end - out)`), and maximal-subpart `\uFFFD` decoding matching OpenJDK's `UTF_8.Decoder` (including 3-byte surrogate sequences `0xED 0xA0..0xBF 0x80..0xBF`).
- **`FastSingleByteReader.java`** *(new)*: Unsynchronized Windows-1252 / ISO-8859-1 `Reader` with exact-match fast paths in `forEncoding()` before `equalsIgnoreCase()`.
- **`XMLString.java`**: Added `shrinkIfOversized(int)`, replaced `toCharArray()` + `Arrays.mismatch` in `endsWith(String)` with a zero-alloc `charAt` loop, and added an ASCII fast path to `startsWithLowerCase(String)`.
- **`HTMLScanner.java`**:
  - Wired `FastSingleByteReader.forEncoding(...)` in `getReader()`, `setInputSource()`, and `changeEncoding()`.
  - Recycled `fCurrentEntity.buffer_`, shrunk oversized `XMLString` temp buffers (`> 8192`), reused `fNamespaceSupport_`, and cleared `fSymbolTable_` in `cleanup()`.
  - Rewrote `scanName()` and `scanTagName()` with hoisted local registers, ASCII case folding, inline `hash = 31 * hash + c`, single `consumeTo(pos)`, and `fSymbolTable_.internName(...)`.
  - Fast-pathed `skipEndTagRest()` for immediate `'>'` and `CurrentEntity.skipSpaces()` for whitespace runs.
  - Replaced `toLowerCase` + 7 string comparisons in post-start-tag dispatch with `getElement(ename, null)` + `switch (elem.code)`.
  - Added bulk buffer run-scans in `scanUntilEndTag()`, `scanCharacters()`, `scanCommentContent()`, `scanCDataContent()`, and `PlainTextScanner.scanCharacters()`.
  - Fast-pathed `ContentScanner.scanAttribute()` for immediate `'='` and quote using `fSymbolTable_.internShortValue(...)` and the `String` overload of `XMLAttributesImpl.addAttribute(...)`.
  - Fast-pathed `instanceof Integer` in `reset()` and `setProperty()`.

### 3. Attributes, Namespaces & Tag Balancer
- **`XMLAttributesImpl.java`**: Added `String` `addAttribute` overload, bounded plain-`Attribute` pool (`MAX_POOL_SIZE = 32`) with hoisted `removeAllAttributes()`, and `copyFrom(XMLAttributesImpl)`. Added matching `UnsupportedOperationException` overrides in `EmptyXMLAttributesImpl`.
- **`NamespaceBinder.java`**:
  - Iterates `XMLAttributesImpl.getAttributes()` directly when available, quick-rejects non-`xmlns` names before `regionMatches`, skips element `getURI("")` when no custom declarations exist, and skips the second attribute pass when no `xmlns`/prefixed attributes exist.
  - Fixed `NamespaceSupport` retention leak by nulling popped/reset entries in `popContext()` and `reset()` while preserving exact reset semantics (`levels_[top_ = 1] = 0`).
- **`HTMLTagBalancer.java`**:
  - Added lazy bounded pools for owned `XMLAttributesImpl` snapshots (`ATTR_POOL_SIZE = 16`, strictly checking `getClass() == XMLAttributesImpl.class`) and element-code-indexed `Info` instances (leaving `Info.element` and `Info.qname` `final`).
  - Added lazy bounded `unknownElements_` cache (`MAX_UNKNOWN_ELEMENTS = 256`), queried only on misses from `getElement(name, null)`.
  - Eliminated double `getElement()` lookup in `emptyElement()` via a private pre-resolved `startElement(...)` helper.
  - Replaced `AFE_MARKER_ELEMENTS` array loop in `isMarkerElement(short)` with a `switch`.
  - Fast-pathed `instanceof Integer` in `getLimit()`.
  - Used `Info.withOwnedAttributes(...)` static factory to preserve package-private caller resolution for `InfoTest`.
- **`FastNameSet.java`**: Used branchless `(c | 0x20)` in `fingerprint(String)` while keeping `equalsIgnoreAsciiCase()` exact ASCII-only.

### 4. DOM Speed & Retained Heap
- **`HTMLDocumentImpl.java` & `HTMLElementImpl.java`**:
  - Replaced reflection (`Constructor.newInstance`) and dual maps with a single `ELEMENT_TYPES` method-reference map (`ElementFactory`) containing only specialized `HTMLElementImpl` subclasses.
  - Added `isMixedOrNonAscii(String)` and `toLowerAsciiFast(String)` to skip redundant case conversions in `createElement()`, `elementClass()`, `createAttribute()`, and `HTMLElementImpl` attribute getters.
  - Updated 3-arg `createElementNS()` to use `localpart` directly and delegate non-HTML namespaces to 3-arg `super.createElementNS()`.
- **`AttrImpl.java`, `AttrNSImpl.java` & `CoreDocumentImpl.java`**:
  - Removed the always-null `type` field from `AttrImpl`; non-null DTD types are stored in a lazily allocated `IdentityHashMap<AttrImpl, String>` on `CoreDocumentImpl` (0 bytes overhead for HTML docs).
  - Removed `localName_` from `AttrNSImpl` (computed on demand via `lastIndexOf(':')`), shrinking `AttrNSImpl` from **40 B to 32 B** (-20% per attribute).
  - Added `AttrImpl.initValueAndSpecified(String, boolean)` for freshly created parser attributes.
- **`NamedNodeMapImpl.java`, `AttributeMap.java`, `ElementImpl.java` & `ParentNode.java`**:
  - Flattened `List<Node>` (`SimpleArrayList` wrapper) in `NamedNodeMapImpl` / `AttributeMap` to `Node[] nodes_` + `int size_`, with `ensureCapacity()`, `insertNode()`, `removeNode()`, and fixed `precedes()` iteration (avoiding `SimpleArrayList.iterator()`).
  - Fast-pathed `size_ == 0` and sorted-append insertions in `setNamedItem()`.
  - Added `ElementImpl.ensureAttributeCapacity(int)` and `ElementImpl.addParsedAttribute(AttrImpl)` / `AttributeMap.addParsedAttribute(AttrImpl)` for pre-sized parser insertion without redundant checks.
  - Removed dead no-op document hooks (`setAttrNode`, `insertingNode`, `insertedNode`).
- **`AbstractDOMParser.java` & `DOMParser.java`**:
  - Lazily cached document constructor in `AbstractDOMParser.createDocumentInstance()` (preserving `DOMParserTest.documentClassWithoutDefaultConstructor()`) and bypassed reflection completely in `DOMParser` for `HTMLDocumentImpl.class`.
  - Pre-sized `AttributeMap`, used `attributes.getName(i)` directly, initialized attributes with `initValueAndSpecified()`, and attached via `addParsedAttribute()`.
  - Coalesced multi-chunk CDATA into `fStringBuffer` (flushed in `endCDATA()`).
  - Guarded `getLastChild()` in `setCharacterData()` behind `fStringBuffer.length() > 0`, shrunk oversized `fStringBuffer` in `reset()`, guarded `fBaseURIStack.removeAllElements()` behind `!isEmpty()`, and cleared `fDocumentType`/`fLocator` in `endDocument()`.
- **`DOMFragmentParser.java`**:
  - Disabled/restored `CoreDocumentImpl` `errorChecking` in `try/finally` and cleared `fragment_`/`currentNode_`/`document_` in `finally`.
  - Added reusable `textBuffer_` to coalesce consecutive text and CDATA chunks (eliminating O(n²) `appendData()`).
  - Fast-pathed `startElement()` attributes with `ensureAttributeCapacity()`, `initValueAndSpecified()`, and `addParsedAttribute()`.

### 5. New Unit Tests
- **`src/test/java/org/htmlunit/cyberneko/util/NameSymbolTableTest.java`**: Covers empty names, static hits and shared identity, dynamic caching and `clear()`, hash collisions and sub-ranges, max-length boundaries, non-ASCII names, and short attribute value caching.
- **`src/test/java/org/htmlunit/cyberneko/io/FastUtf8ReaderTest.java`**: Verifies byte-for-byte parity with `InputStreamReader(..., StandardCharsets.UTF_8)` across ASCII, 2/3/4-byte UTF-8, surrogates, internal 2048-byte buffer boundaries, overlongs, invalid lead/continuation bytes, truncated surrogates, EOF truncation, chunk sizes `{1, 2, 3, 7, 616}`, single-char `read()`, and empty/zero-length reads.

---

## Verification
- **`mvn test`**: `Tests run: 17306, Failures: 0, Errors: 0, Skipped: 0` (including `ArchitectureTest`: 15/15 passed, and all canonical DOM/SAX/XNI/fragment suites).
- **`git diff --stat src/test/`**: Confirmed zero modifications to existing test files (only the two new test files listed above were added).
- **`mvn spotbugs:check`**: Checked for new issues in added/modified code; the single new finding (`BC_VACUOUS_INSTANCEOF` in `HTMLTagBalancer.recycleInfoAttrs`) was fixed via exact class check (`getClass() == XMLAttributesImpl.class`). The remaining 100 findings are pre-existing baseline findings outside the new code (note: `spotbugs:check` was not re-run after that 1-line fix).
