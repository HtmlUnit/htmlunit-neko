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
 * A set of names that only answers "seen before?", made for finding duplicate attribute names
 * in a start tag. Names are compared ignoring the case of ASCII letters only, as the HTML tokenizer
 * lower cases ASCII letters in attribute names.
 * <p>
 * Tuned for the common case of a few distinct names that are added once and then cleared:</p>
 * <ul>
 * <li>A 64 bit mask holds one bit per name fingerprint (length, first and last character).
 *     A name whose bit is not set is new; that costs one bit test, no hashing and no compare.</li>
 * <li>Up to {@value #LINEAR_LIMIT} names are kept in a plain array; a set bit leads to a linear
 *     compare with them.</li>
 * <li>Beyond that the names go into an open addressing table with stored full hashes, so a tag with
 *     very many attributes stays linear (DoS protection).</li>
 * <li>{@link #clear()} is O(1); a table grown by a huge tag is dropped.</li>
 * </ul>
 * Not thread-safe; null is not supported.
 *
 * @author Ronald Brill
 */
public class FastNameSet {
    /** Up to this number of names, a fingerprint hit is resolved by a linear compare. */
    private static final int LINEAR_LIMIT = 16;

    /** A table larger than this is dropped on clear, so one huge tag does not keep its memory. */
    private static final int MAX_RETAINED_CAPACITY = 256;

    /** One bit per fingerprint of the names in the set. */
    private long fingerprints_;

    /** The first {@value #LINEAR_LIMIT} names. */
    private final String[] names_ = new String[LINEAR_LIMIT];

    private int size_;

    /** Open addressing table, used when the set holds more than {@value #LINEAR_LIMIT} names. */
    private String[] tableNames_;
    private int[] tableHashes_;
    private int tableMask_;
    private int tableThreshold_;

    /**
     * Adds the name if no name equal to it (ignoring ASCII case) is in the set.
     *
     * @param name the name, not null
     * @return {@code true} if the name was added, {@code false} if it was already in the set
     */
    public boolean add(final String name) {
        final long bit = 1L << fingerprint(name);
        if ((fingerprints_ & bit) == 0) {
            // no name with this fingerprint, so it is new
            fingerprints_ |= bit;
            append(name);
            return true;
        }

        if (size_ <= LINEAR_LIMIT) {
            for (int i = 0; i < size_; i++) {
                if (equalsIgnoreAsciiCase(names_[i], name)) {
                    return false;
                }
            }
            append(name);
            return true;
        }

        final int hash = hash(name);
        int index = hash & tableMask_;
        String candidate = tableNames_[index];
        while (candidate != null) {
            if (tableHashes_[index] == hash && equalsIgnoreAsciiCase(candidate, name)) {
                return false;
            }
            index = (index + 1) & tableMask_;
            candidate = tableNames_[index];
        }
        tableNames_[index] = name;
        tableHashes_[index] = hash;
        if (++size_ > tableThreshold_) {
            growTable(tableNames_.length << 1);
        }
        return true;
    }

    /**
     * Returns whether the set contains the name, ignoring ASCII case.
     *
     * @param name the name, not null
     * @return {@code true} if a name equal to it (ignoring ASCII case) is in the set
     */
    public boolean contains(final String name) {
        if ((fingerprints_ & (1L << fingerprint(name))) == 0) {
            return false;
        }
        if (size_ <= LINEAR_LIMIT) {
            for (int i = 0; i < size_; i++) {
                if (equalsIgnoreAsciiCase(names_[i], name)) {
                    return true;
                }
            }
            return false;
        }
        final int hash = hash(name);
        int index = hash & tableMask_;
        String candidate = tableNames_[index];
        while (candidate != null) {
            if (tableHashes_[index] == hash && equalsIgnoreAsciiCase(candidate, name)) {
                return true;
            }
            index = (index + 1) & tableMask_;
            candidate = tableNames_[index];
        }
        return false;
    }

    /**
     * Returns the number of names in the set.
     *
     * @return the number of names in the set
     */
    public int size() {
        return size_;
    }

    /**
     * Removes all names; O(1) for sets of up to {@value #LINEAR_LIMIT} names.
     */
    public void clear() {
        if (size_ > LINEAR_LIMIT) {
            if (tableNames_.length > MAX_RETAINED_CAPACITY) {
                tableNames_ = null;
                tableHashes_ = null;
            }
            else {
                Arrays.fill(tableNames_, null);
            }
        }
        fingerprints_ = 0;
        size_ = 0;
    }

    /** Adds a name that is known to be new. */
    private void append(final String name) {
        if (size_ < LINEAR_LIMIT) {
            names_[size_++] = name;
            return;
        }

        if (size_ == LINEAR_LIMIT) {
            // switch to the table, it gets the names of the array
            if (tableNames_ == null) {
                growTable(4 * LINEAR_LIMIT);
            }
            for (final String n : names_) {
                insert(n, hash(n));
            }
        }
        insert(name, hash(name));
        if (++size_ > tableThreshold_) {
            growTable(tableNames_.length << 1);
        }
    }

    /** Inserts a name that is known to be new into the table. */
    private void insert(final String name, final int hash) {
        int index = hash & tableMask_;
        while (tableNames_[index] != null) {
            index = (index + 1) & tableMask_;
        }
        tableNames_[index] = name;
        tableHashes_[index] = hash;
    }

    private void growTable(final int capacity) {
        final String[] oldNames = tableNames_;
        final int[] oldHashes = tableHashes_;

        tableNames_ = new String[capacity];
        tableHashes_ = new int[capacity];
        tableMask_ = capacity - 1;
        tableThreshold_ = capacity >> 1;

        if (oldNames != null) {
            for (int i = 0; i < oldNames.length; i++) {
                if (oldNames[i] != null) {
                    insert(oldNames[i], oldHashes[i]);
                }
            }
        }
    }

    /**
     * A cheap fingerprint (0 to 63) of a name, equal for names that differ in ASCII case only.
     * Uses only the length and the first and the last character.
     */
    private static int fingerprint(final String name) {
        final int length = name.length();
        if (length == 0) {
            return 0;
        }
        char first = name.charAt(0);
        if (first >= 'A' && first <= 'Z') {
            first += 'a' - 'A';
        }
        char last = name.charAt(length - 1);
        if (last >= 'A' && last <= 'Z') {
            last += 'a' - 'A';
        }
        return (length * 7 + first * 31 + last) & 63;
    }

    /**
     * The hash of the name with ASCII letters lower cased, spread so that the low bits used for the
     * index depend on all characters.
     */
    private static int hash(final String name) {
        int h = 0;
        final int length = name.length();
        for (int i = 0; i < length; i++) {
            char c = name.charAt(i);
            if (c >= 'A' && c <= 'Z') {
                c += 'a' - 'A';
            }
            h = 31 * h + c;
        }
        return h ^ (h >>> 16);
    }

    /**
     * Compares two names ignoring the case of ASCII letters only.
     *
     * @param a the first name
     * @param b the second name
     * @return {@code true} if both names are equal ignoring the case of ASCII letters
     */
    public static boolean equalsIgnoreAsciiCase(final String a, final String b) {
        if (a == b) {
            return true;
        }
        final int length = a.length();
        if (length != b.length()) {
            return false;
        }
        for (int i = 0; i < length; i++) {
            char ca = a.charAt(i);
            char cb = b.charAt(i);
            if (ca != cb) {
                if (ca >= 'A' && ca <= 'Z') {
                    ca += 'a' - 'A';
                }
                if (cb >= 'A' && cb <= 'Z') {
                    cb += 'a' - 'A';
                }
                if (ca != cb) {
                    return false;
                }
            }
        }
        return true;
    }
}
