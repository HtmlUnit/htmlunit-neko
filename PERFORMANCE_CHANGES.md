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

### Apples-to-Apples Multi-Scenario Suite (`master` `2f79d27` vs `f3f3c0f`)

**Methodology:**
- Both baseline (`2f79d27`, exported cleanly via `git archive`) and optimized (`f3f3c0f`) were executed in separate fresh JVMs with identical flags: `java -Xms512m -Xmx512m`.
- All payloads (including the 990 `.html` files from `src/test/resources/org/htmlunit/cyberneko/testfiles`, totaling 564,748 bytes) were preloaded into `byte[]`/`String` arrays before timing so disk I/O is excluded.
- Each scenario ran warmup iterations followed by **3 timed runs** (reporting median latency in ms/iter, throughput in MB/s, and exact thread-allocated memory per op via `com.sun.management.ThreadMXBean.getCurrentThreadAllocatedBytes()`).
- Output checksum matched exactly across both JVMs (`SINK=72480912`).

#### 1. Small HTML Fragment (~1.1 KB)

| Scenario | Baseline Latency | Optimized Latency | Speedup | Throughput (MB/s) | Baseline Alloc/op | Optimized Alloc/op | Alloc Change |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `Fragment reused (StringReader)` | 0.0738 ms | **0.0679 ms** | **1.09×** (-8.0%) | 14.25 → **15.49** | 17.7 KB | **8.1 KB** | **-54.2%** |
| `Fragment fresh parser (StringReader)` | 0.3025 ms | **0.1035 ms** | **2.92×** (-65.8%) | 3.48 → **10.16** | 61.6 KB | **21.6 KB** | **-64.9%** |

#### 2. Medium Realistic Webpage (50,182 B UTF-8)

| Scenario | Baseline Latency | Optimized Latency | Speedup | Throughput (MB/s) | Baseline Alloc/op | Optimized Alloc/op | Alloc Change |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `DOM HTMLDocument reused (50KB UTF-8)`* | 5.4828 ms | **1.8998 ms** | **2.89×** (-65.3%) | 8.73 → **25.19** | 809.8 KB | **287.1 KB** | **-64.5%** |
| `DOM HTMLDocument fresh (50KB UTF-8)` | 1.9628 ms | **1.4413 ms** | **1.36×** (-26.6%) | 24.38 → **33.20** | 854.3 KB | **301.3 KB** | **-64.7%** |
| `SAX reused (50KB UTF-8)` | 1.3291 ms | **1.0295 ms** | **1.29×** (-22.5%) | 36.01 → **46.48** | 520.5 KB | **34.0 KB** | **-93.5%** |
| `XNI reused (50KB UTF-8)` | 1.2678 ms | **1.0046 ms** | **1.26×** (-20.8%) | 37.75 → **47.64** | 520.4 KB | **34.0 KB** | **-93.5%** |

#### 3. Large Realistic Webpage (425,245 B UTF-8)

| Scenario | Baseline Latency | Optimized Latency | Speedup | Throughput (MB/s) | Baseline Alloc/op | Optimized Alloc/op | Alloc Change |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `DOM HTMLDocument reused (425KB UTF-8)` | 14.9478 ms | **12.2096 ms** | **1.22×** (-18.3%) | 27.13 → **33.22** | 6,513.1 KB | **2,370.0 KB** | **-63.6%** |
| `DOM DocumentImpl reused (425KB UTF-8)` | 14.5011 ms | **11.4165 ms** | **1.27×** (-21.3%) | 27.97 → **35.52** | 6,593.6 KB | **2,450.4 KB** | **-62.8%** |
| `SAX reused (425KB UTF-8)` | 10.5815 ms | **8.5286 ms** | **1.24×** (-19.4%) | 38.33 → **47.55** | 4,077.2 KB | **237.5 KB** | **-94.2%** |
| `XNI reused (425KB UTF-8)` | 10.4717 ms | **8.4738 ms** | **1.24×** (-19.1%) | 38.73 → **47.86** | 4,077.2 KB | **237.5 KB** | **-94.2%** |
| `XNI reused (425KB StringReader)` | 10.6545 ms | **8.0892 ms** | **1.32×** (-24.1%) | 38.06 → **50.13** | 4,048.4 KB | **232.7 KB** | **-94.3%** |

#### 4. Character Encodings

| Scenario | Payload | Baseline Latency | Optimized Latency | Speedup | Throughput (MB/s) | Baseline Alloc/op | Optimized Alloc/op | Alloc Change |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `DOM UTF-8 multibyte/CJK/emoji` | 150,884 B | 2.1465 ms | **1.7564 ms** | **1.22×** (-18.2%) | 67.04 → **81.92** | 816.4 KB | **494.7 KB** | **-39.4%** |
| `DOM Windows-1252 (0x80–0xFF)` | 200,090 B | 5.1644 ms | **3.6269 ms** | **1.42×** (-29.8%) | 36.95 → **52.61** | 2,374.7 KB | **1,107.4 KB** | **-53.4%** |
| `DOM ISO-8859-1 (0xA0–0xFF)` | 200,115 B | 4.5812 ms | **3.2984 ms** | **1.39×** (-28.0%) | 41.66 → **57.86** | 1,708.6 KB | **790.2 KB** | **-53.8%** |

#### 5. Document Shape Stress Workloads

| Scenario | Payload | Baseline Latency | Optimized Latency | Speedup | Throughput (MB/s) | Baseline Alloc/op | Optimized Alloc/op | Alloc Change |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `DOM attr-heavy (10 attrs/elem)` | 200,174 B | 6.2309 ms | **4.8120 ms** | **1.29×** (-22.8%) | 30.64 → **39.67** | 3,237.0 KB | **698.2 KB** | **-78.4%** |
| `DOM malformed / tag-balancing` | 150,066 B | 11.3957 ms | **8.1892 ms** | **1.39×** (-28.1%) | 12.56 → **17.48** | 3,907.0 KB | **2,059.7 KB** | **-47.3%** |
| `DOM script/style/comment/CDATA` | 250,278 B | 3.9637 ms | **3.7459 ms** | **1.06×** (-5.5%) | 60.22 → **63.72** | 1,212.8 KB | **873.4 KB** | **-28.0%** |
| `DOM custom elements & SVG` | 180,319 B | 8.2011 ms | **5.8632 ms** | **1.40×** (-28.5%) | 20.97 → **29.33** | 4,748.9 KB | **1,197.8 KB** | **-74.8%** |
| `DOM namespaced XHTML/XMLNS` | 180,096 B | 7.1056 ms | **5.8378 ms** | **1.22×** (-17.8%) | 24.17 → **29.42** | 4,013.4 KB | **1,314.1 KB** | **-67.3%** |

#### 6. Real Test Corpus (990 `.html` files, 564,748 B preloaded in memory)

| Scenario | Baseline Latency | Optimized Latency | Speedup | Throughput (MB/s) | Baseline Alloc/op | Optimized Alloc/op | Alloc Change |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `Corpus 990 files - DOM fresh` | 119.1809 ms | **47.8590 ms** | **2.49×** (-59.8%) | 4.52 → **11.25** | 67,890.8 KB | **18,408.0 KB** | **-72.9%** |
| `Corpus 990 files - DOM reused`* | 29.0928 ms | 32.0176 ms | 0.91× (+10.1%) | 18.51 → 16.82 | 21,912.2 KB | **7,403.1 KB** | **-66.2%** |
| `Corpus 990 files - SAX reused`* | 21.5850 ms | **21.0159 ms** | **1.03×** (-2.6%) | 24.95 → **25.63** | 20,169.5 KB | **3,843.9 KB** | **-80.9%** |
| `Corpus 990 files - Fragment reused` | 86.5596 ms | **23.3722 ms** | **3.70×** (-73.0%) | 6.22 → **23.04** | 165,210.6 KB | **7,594.1 KB** | **-95.4%** |

*\*5-round cross-check (after 5 warmup rounds, `-Xms512m -Xmx512m`) confirmed the 3-round medians for the three rows above were affected by GC timing variance:*

| Scenario (5-round cross-check) | Baseline Median (min) | Optimized Median (min) | Speedup | Baseline Alloc/op | Optimized Alloc/op | Alloc Change |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: |
| `DOM HTMLDocument reused (50KB)` | 2.6915 ms (2.4114) | **2.2323 ms** (2.1488) | **1.21×** (-17.1%) | 1,091.7 KB | **480.0 KB** | **-56.0%** |
| `Corpus 990 files - DOM reused` | 28.7636 ms (25.2037) | **26.2637 ms** (22.0884) | **1.10×** (-8.7%) | 21,898.8 KB | **7,403.2 KB** | **-66.2%** |
| `Corpus 990 files - SAX reused` | 23.5096 ms (21.7902) | **17.7271 ms** (17.0024) | **1.33×** (-24.6%) | 20,169.5 KB | **3,871.8 KB** | **-80.8%** |

#### 7. Retained DOM Heap (Live Tree After Forced GC)

| Scenario | Docs Held | Baseline / doc | Optimized / doc | Reduction |
| :--- | ---: | ---: | ---: | ---: |
| `425KB realistic doc (HTMLDocumentImpl)` | 5 | 3.058 MB (3,131.8 KB) | **1.623 MB** (1,662.0 KB) | **-46.9% (1.88× smaller)** |
| `425KB realistic doc (DocumentImpl)` | 5 | 3.218 MB (3,295.4 KB) | **1.786 MB** (1,828.7 KB) | **-44.5% (1.80× smaller)** |
| `200KB attr-heavy doc (HTMLDocumentImpl)` | 8 | 1.660 MB (1,699.4 KB) | **0.598 MB** (612.0 KB) | **-64.0% (2.78× smaller)** |
| `50KB medium webpage (HTMLDocumentImpl)` | 20 | 0.445 MB (455.3 KB) | **0.245 MB** (250.4 KB) | **-44.9% (1.82× smaller)** |

---

### Earlier Phase-by-Phase Progression (Initial 425 KB HTML / Disk-Backed Corpus)

| Metric | Baseline | Phase 1 (Init/IO) | Phase 2 (Scanner) | Phase 3 (Balancer/NS) | Phase 4 (DOM) | Phase 5 (JFR Tuning) |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: |
| **XNI reused (bytes, 425 KB)** | 21.570 ms | 17.180 ms | 15.255 ms | 11.624 ms | 13.716 ms | 12.905–13.118 ms |
| **XNI reused (`StringReader`, 425 KB)** | 16.168 ms | 13.679 ms | 11.107 ms | 9.220 ms | 9.573 ms | 9.370–9.765 ms |
| **SAX reused (bytes, 425 KB)** | 14.640 ms | 15.539 ms | 10.935 ms | 10.131 ms | 10.810 ms | 10.387 ms |
| **DOM reused (bytes, 425 KB)** | 21.261 ms | 21.858 ms | 19.013 ms | 15.889 ms | 15.698 ms | 14.951 ms |
| **DOM fresh parser (990-file corpus)** | 205.491 ms | 113.382 ms | 136.045 ms | 88.527 ms | 77.301 ms | 77.627 ms |
| **Retained DOM heap (425 KB doc)** | 4.07 MB | 4.06 MB | 2.28 MB | 2.30 MB | 2.06 MB | **2.05 MB** |
| **Full `mvn test` suite** | 49.936 s | 36.138 s | 29.145 s | 33.408 s | 34.079 s | 37.120 s |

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
