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

/**
 * Cache for the strings of element and attribute names. A document has thousands of names
 * but usually less than 200 different ones; the cache returns the same string again instead
 * of creating a new one every time.
 *
 * <p>The cache has a fixed size: every name has exactly one slot, a different name with the same slot
 * replaces it. Names that are not in the cache only cost what they cost without a cache.</p>
 *
 * <p>This class is thread safe without any synchronization. Strings are immutable and safe to
 * publish by a data race; the worst case is that two threads create the same name twice.</p>
 *
 * @author Ronald Brill
 */
public final class NameCache {

    /** The number of slots, a power of two. */
    private static final int SIZE = 1024;

    /** Longer names are not cached; this limits the memory. */
    static final int MAX_LENGTH = 48;

    private final String[] names_ = new String[SIZE];

    /**
     * Returns the characters as string.
     *
     * @param data the characters
     * @param offset the start of the name
     * @param length the length of the name
     * @return the string, maybe one already returned before
     */
    public String get(final char[] data, final int offset, final int length) {
        if (length > MAX_LENGTH || length == 0) {
            return new String(data, offset, length);
        }

        // The length and three characters are enough: with the names of real pages less than
        // 0.5% of the lookups fail, not more than with a hash of all characters.
        final int hash = length * 961
                + data[offset] * 31 + data[offset + (length >> 1)] * 131 + data[offset + length - 1];
        final int slot = (hash ^ (hash >>> 10)) & (SIZE - 1);

        // read the slot only once, another thread may replace the name
        final String cached = names_[slot];
        if (cached != null && isSame(cached, data, offset, length)) {
            return cached;
        }

        final String name = new String(data, offset, length);
        names_[slot] = name;
        return name;
    }

    private static boolean isSame(final String name, final char[] data, final int offset, final int length) {
        if (name.length() != length) {
            return false;
        }
        for (int i = 0; i < length; i++) {
            if (name.charAt(i) != data[offset + i]) {
                return false;
            }
        }
        return true;
    }
}
