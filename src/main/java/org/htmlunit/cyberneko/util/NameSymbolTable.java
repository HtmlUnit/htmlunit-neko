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
package org.htmlunit.cyberneko.util;

import java.util.Arrays;

/**
 * Fast, allocation-free symbol table for HTML element names, attribute names,
 * and short attribute values.
 * <p>
 * Combines a shared immutable open-addressed table of common HTML/SVG/MathML
 * names with small fixed-size per-instance direct-mapped caches for dynamic
 * names and short attribute values.</p>
 * <p>
 * Not thread-safe per instance; the static table is immutable and safe to share.</p>
 */
public final class NameSymbolTable {

    /** Size of the shared static open-addressed table (power of 2). */
    private static final int STATIC_CAPACITY = 1024;
    private static final int STATIC_MASK = STATIC_CAPACITY - 1;

    /** Shared immutable table of common element and attribute names. */
    private static final String[] STATIC_NAMES = new String[STATIC_CAPACITY];
    private static final int[] STATIC_HASHES = new int[STATIC_CAPACITY];

    /** Initial size of per-instance dynamic caches (power of 2) to stay cheap on tiny fragments. */
    private static final int INITIAL_DYNAMIC_CAPACITY = 16;
    private static final int GROW_THRESHOLD = 8;

    /** Grown size of the per-instance dynamic name cache (power of 2). */
    private static final int DYNAMIC_NAME_CAPACITY = 512;
    private static final int MAX_CACHED_NAME_LENGTH = 64;

    /** Grown size of the per-instance short attribute value cache (power of 2). */
    private static final int DYNAMIC_VALUE_CAPACITY = 256;
    private static final int MAX_CACHED_VALUE_LENGTH = 32;

    static {
        final String[] elements = {
            "a", "abbr", "acronym", "address", "applet", "area", "article", "aside", "audio",
            "b", "base", "basefont", "bdi", "bdo", "bgsound", "big", "blockquote", "body", "br", "button",
            "canvas", "caption", "center", "cite", "code", "col", "colgroup",
            "data", "datalist", "dd", "del", "details", "dfn", "dialog", "dir", "div", "dl", "dt",
            "em", "embed",
            "fieldset", "figcaption", "figure", "font", "footer", "form", "frame", "frameset",
            "h1", "h2", "h3", "h4", "h5", "h6", "head", "header", "hgroup", "hr", "html",
            "i", "iframe", "img", "image", "input", "ins",
            "kbd", "keygen",
            "label", "legend", "li", "link", "listing",
            "main", "map", "mark", "marquee", "menu", "menuitem", "meta", "meter",
            "nav", "nobr", "noembed", "noframes", "noscript",
            "object", "ol", "optgroup", "option", "output",
            "p", "param", "picture", "plaintext", "pre", "progress",
            "q",
            "rb", "rbc", "rp", "rt", "rtc", "ruby",
            "s", "samp", "script", "search", "section", "select", "slot", "small", "source", "span",
            "strike", "strong", "style", "sub", "summary", "sup", "svg",
            "table", "tbody", "td", "template", "textarea", "tfoot", "th", "thead", "time", "title",
            "tr", "track", "tt",
            "u", "ul",
            "var", "video",
            "wbr",
            "xmp",
            // common SVG & MathML elements
            "path", "g", "rect", "circle", "line", "polygon", "polyline", "ellipse", "defs",
            "clipPath", "clippath", "use", "symbol", "text", "tspan", "linearGradient", "lineargradient",
            "radialGradient", "radialgradient", "stop", "mask", "filter", "pattern", "foreignObject", "foreignobject",
            "desc", "math", "mi", "mo", "mn", "ms", "mtext", "mrow", "mfrac", "msup", "msub",
        };
        for (final String e : elements) {
            addStatic(e);
            final String upper = toUpperAscii(e);
            if (!upper.equals(e)) {
                addStatic(upper);
            }
        }

        final String[] attrs = {
            "id", "class", "href", "src", "style", "type", "name", "value", "title", "alt",
            "rel", "target", "width", "height", "action", "method", "placeholder", "disabled",
            "checked", "selected", "readonly", "hidden", "tabindex", "role", "for", "charset",
            "content", "http-equiv", "lang", "dir", "xmlns", "viewbox", "d", "cx", "cy", "r",
            "x", "y", "x1", "y1", "x2", "y2", "rx", "ry", "fill", "stroke", "stroke-width",
            "stroke-linecap", "stroke-linejoin", "fill-rule", "clip-rule", "transform", "opacity",
            "points", "colspan", "rowspan", "cellpadding", "cellspacing", "border", "align",
            "valign", "bgcolor", "color", "size", "maxlength", "minlength", "rows", "cols",
            "scope", "headers", "summary", "cite", "datetime", "download", "hreflang", "media",
            "sizes", "srcset", "loading", "decoding", "async", "defer", "crossorigin", "integrity",
            "referrerpolicy", "sandbox", "allow", "allowfullscreen", "frameborder", "scrolling",
            "autocomplete", "autofocus", "required", "pattern", "min", "max", "step", "multiple",
            "accept", "accept-charset", "enctype", "novalidate", "formaction", "formmethod",
            "onclick", "onload", "onchange", "onsubmit", "onfocus", "onblur", "onerror",
            "oninput", "onkeydown", "onkeyup", "onkeypress", "onmouseover", "onmouseout",
            "aria-label", "aria-hidden", "aria-expanded", "aria-controls", "aria-labelledby",
            "aria-describedby", "aria-current", "aria-live", "aria-disabled", "aria-selected",
            "aria-haspopup", "aria-modal", "aria-pressed", "aria-checked", "aria-invalid",
            "data-id", "data-name", "data-value", "data-type", "data-index", "data-state",
            "data-target", "data-toggle", "data-testid", "data-action", "data-href", "data-src",
            "itemprop", "itemscope", "itemtype", "property", "slot", "part", "is", "nonce",
            "draggable", "contenteditable", "spellcheck", "translate", "accesskey", "as",
            "preload", "controls", "autoplay", "loop", "muted", "poster", "playsinline",
            "xmlns:xlink", "xlink:href", "xml:lang", "xml:space", "version", "encoding", "standalone",
            "preserveaspectratio", "offset", "stop-color", "stop-opacity",
        };
        for (final String a : attrs) {
            addStatic(a);
        }
    }

    private String[] dynamicNames_;
    private int[] dynamicHashes_;
    private int dynamicNameMask_;
    private int dynamicNameInserts_;

    private String[] dynamicValues_;
    private int[] dynamicValueHashes_;
    private int dynamicValueMask_;
    private int dynamicValueInserts_;

    private static void addStatic(final String s) {
        final int hash = s.hashCode();
        int idx = hash & STATIC_MASK;
        while (STATIC_NAMES[idx] != null) {
            if (STATIC_HASHES[idx] == hash && STATIC_NAMES[idx].equals(s)) {
                return;
            }
            idx = (idx + 1) & STATIC_MASK;
        }
        STATIC_NAMES[idx] = s;
        STATIC_HASHES[idx] = hash;
    }

    private static String toUpperAscii(final String s) {
        final int len = s.length();
        char[] chars = null;
        for (int i = 0; i < len; i++) {
            final char c = s.charAt(i);
            if (c >= 'a' && c <= 'z') {
                if (chars == null) {
                    chars = s.toCharArray();
                }
                chars[i] = (char) (c & 0x5F);
            }
        }
        return chars == null ? s : new String(chars);
    }

    /**
     * Returns an interned string matching {@code buf[off..off+len)} using a precomputed
     * {@link String#hashCode()} value.
     *
     * @param buf  the character buffer
     * @param off  the start offset
     * @param len  the number of characters
     * @param hash the standard {@code String.hashCode()} of {@code buf[off..off+len)}
     * @return a canonical or cached String instance equal to {@code buf[off..off+len)}
     */
    public String internName(final char[] buf, final int off, final int len, final int hash) {
        if (len == 0) {
            return "";
        }

        // 1. Check shared immutable table of common HTML/SVG/MathML names
        int sIdx = hash & STATIC_MASK;
        String candidate = STATIC_NAMES[sIdx];
        while (candidate != null) {
            if (STATIC_HASHES[sIdx] == hash && equalsChars(candidate, buf, off, len)) {
                return candidate;
            }
            sIdx = (sIdx + 1) & STATIC_MASK;
            candidate = STATIC_NAMES[sIdx];
        }

        // 2. Check per-instance direct-mapped cache
        if (dynamicNames_ != null) {
            final int dIdx = hash & dynamicNameMask_;
            if (dynamicHashes_[dIdx] == hash) {
                final String cached = dynamicNames_[dIdx];
                if (cached != null && equalsChars(cached, buf, off, len)) {
                    return cached;
                }
            }
        }

        // 3. Allocate and cache short/medium names (growing 16 -> 512 on demand)
        final String s = new String(buf, off, len);
        if (len <= MAX_CACHED_NAME_LENGTH) {
            if (dynamicNames_ == null) {
                dynamicNames_ = new String[INITIAL_DYNAMIC_CAPACITY];
                dynamicHashes_ = new int[INITIAL_DYNAMIC_CAPACITY];
                dynamicNameMask_ = INITIAL_DYNAMIC_CAPACITY - 1;
                dynamicNameInserts_ = 1;
            }
            else if (dynamicNameMask_ == INITIAL_DYNAMIC_CAPACITY - 1 && ++dynamicNameInserts_ > GROW_THRESHOLD) {
                growDynamicNames();
            }
            final int dIdx = hash & dynamicNameMask_;
            dynamicNames_[dIdx] = s;
            dynamicHashes_[dIdx] = hash;
        }
        return s;
    }

    private void growDynamicNames() {
        final String[] oldNames = dynamicNames_;
        final int[] oldHashes = dynamicHashes_;
        final String[] newNames = new String[DYNAMIC_NAME_CAPACITY];
        final int[] newHashes = new int[DYNAMIC_NAME_CAPACITY];
        final int newMask = DYNAMIC_NAME_CAPACITY - 1;
        for (int i = 0; i < oldNames.length; i++) {
            final String name = oldNames[i];
            if (name != null) {
                final int h = oldHashes[i];
                final int idx = h & newMask;
                newNames[idx] = name;
                newHashes[idx] = h;
            }
        }
        dynamicNames_ = newNames;
        dynamicHashes_ = newHashes;
        dynamicNameMask_ = newMask;
    }

    /**
     * Returns a cached string for short attribute values ({@code len <= 32}),
     * or a freshly allocated string for longer values.
     *
     * @param buf the character buffer
     * @param off the start offset
     * @param len the number of characters
     * @return a String equal to {@code buf[off..off+len)}
     */
    public String internShortValue(final char[] buf, final int off, final int len) {
        if (len == 0) {
            return "";
        }
        if (len > MAX_CACHED_VALUE_LENGTH) {
            return new String(buf, off, len);
        }

        int hash = 0;
        final int end = off + len;
        for (int i = off; i < end; i++) {
            hash = 31 * hash + buf[i];
        }

        if (dynamicValues_ != null) {
            final int idx = hash & dynamicValueMask_;
            if (dynamicValueHashes_[idx] == hash) {
                final String cached = dynamicValues_[idx];
                if (cached != null && equalsChars(cached, buf, off, len)) {
                    return cached;
                }
            }
        }

        final String s = new String(buf, off, len);
        if (dynamicValues_ == null) {
            dynamicValues_ = new String[INITIAL_DYNAMIC_CAPACITY];
            dynamicValueHashes_ = new int[INITIAL_DYNAMIC_CAPACITY];
            dynamicValueMask_ = INITIAL_DYNAMIC_CAPACITY - 1;
            dynamicValueInserts_ = 1;
        }
        else if (dynamicValueMask_ == INITIAL_DYNAMIC_CAPACITY - 1 && ++dynamicValueInserts_ > GROW_THRESHOLD) {
            growDynamicValues();
        }
        final int idx = hash & dynamicValueMask_;
        dynamicValues_[idx] = s;
        dynamicValueHashes_[idx] = hash;
        return s;
    }

    private void growDynamicValues() {
        final String[] oldValues = dynamicValues_;
        final int[] oldHashes = dynamicValueHashes_;
        final String[] newValues = new String[DYNAMIC_VALUE_CAPACITY];
        final int[] newHashes = new int[DYNAMIC_VALUE_CAPACITY];
        final int newMask = DYNAMIC_VALUE_CAPACITY - 1;
        for (int i = 0; i < oldValues.length; i++) {
            final String value = oldValues[i];
            if (value != null) {
                final int h = oldHashes[i];
                final int idx = h & newMask;
                newValues[idx] = value;
                newHashes[idx] = h;
            }
        }
        dynamicValues_ = newValues;
        dynamicValueHashes_ = newHashes;
        dynamicValueMask_ = newMask;
    }

    /**
     * Clears the per-instance dynamic caches to release retained string references.
     */
    public void clear() {
        if (dynamicNames_ != null) {
            Arrays.fill(dynamicNames_, null);
            dynamicNameInserts_ = 0;
        }
        if (dynamicValues_ != null) {
            Arrays.fill(dynamicValues_, null);
            dynamicValueInserts_ = 0;
        }
    }

    private static boolean equalsChars(final String s, final char[] buf, final int off, final int len) {
        if (s.length() != len) {
            return false;
        }
        for (int i = 0; i < len; i++) {
            if (s.charAt(i) != buf[off + i]) {
                return false;
            }
        }
        return true;
    }
}
