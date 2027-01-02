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

import java.io.File;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Expands (resolves) system ids, used by the scanner for the system id of an input source.
 * <p>
 * The resolution follows <a href="https://www.rfc-editor.org/rfc/rfc3986#section-5.2">RFC 3986,
 * section 5.2</a>; {@link java.net.URI} is only used to check whether a string is a valid
 * (absolute) URI, because its {@code resolve} implements the older RFC 2396 (for example
 * {@code ?q} replaces the last path segment there).</p>
 *
 * @author Ronald Brill
 */
public final class SystemIdResolver {

    // RFC 3986, appendix B
    private static final Pattern URI_PARTS =
            Pattern.compile("^(?:([^:/?#]+):)?(?://([^/?#]*))?([^?#]*)(?:\\?([^#]*))?(?:#(.*))?$", Pattern.DOTALL);

    private static final class UserDirCache {
        final String rawDir_;
        final String dir_;
        final String fileBase_;
        final boolean valid_;

        UserDirCache(final String rawDir, final String dir, final String fileBase, final boolean valid) {
            rawDir_ = rawDir;
            dir_ = dir;
            fileBase_ = fileBase;
            valid_ = valid;
        }
    }

    private static volatile UserDirCache UserDirCache_;

    private SystemIdResolver() {
    }

    /**
     * Expands a system id. An absolute URI is returned unchanged. A relative one is resolved
     * against the base system id; without a base, or if the base is a relative path, against
     * the current working directory ({@code user.dir}) as file URI. A file name is turned
     * into a URI path first (see {@link #fixURI(String)}).
     *
     * @param systemId the system id to expand
     * @param baseSystemId the base system id, may be null
     * @return the expanded system id; the given system id if it is null, empty, already
     *         absolute or if it or the base is no valid URI
     */
    public static String expandSystemId(final String systemId, final String baseSystemId) {
        if (systemId == null || systemId.isEmpty()) {
            return systemId;
        }
        if ((baseSystemId == null || baseSystemId.isEmpty() || baseSystemId.equals(systemId))
                && isSimpleRelativeSegment(systemId)) {
            final UserDirCache cache = getUserDirCache();
            return cache.valid_ ? cache.fileBase_ + systemId : systemId;
        }
        final URI uri = parse(systemId);
        if (uri != null && uri.isAbsolute()) {
            return systemId;
        }

        final String id = fixURI(systemId);
        final String base;
        if (baseSystemId == null || baseSystemId.isEmpty() || baseSystemId.equals(systemId)) {
            base = getUserDirCache().fileBase_;
        }
        else {
            final String fixedBase = fixURI(baseSystemId);
            final URI baseUri = parse(fixedBase);
            if (baseUri != null && baseUri.isAbsolute()) {
                base = fixedBase;
            }
            else if (fixedBase.startsWith("/") || baseSystemId.indexOf(':') != -1) {
                base = "file://" + fixedBase;
            }
            else {
                base = getUserDirCache().fileBase_ + fixedBase;
            }
        }
        if (parse(base) == null || parse(id) == null) {
            return systemId;
        }
        return resolve(base, id);
    }

    private static boolean isSimpleRelativeSegment(final String s) {
        final int len = s.length();
        if (len == 1 && s.charAt(0) == '.') {
            return false;
        }
        if (len == 2 && s.charAt(0) == '.' && s.charAt(1) == '.') {
            return false;
        }
        for (int i = 0; i < len; i++) {
            final char c = s.charAt(i);
            final boolean unreserved = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '~';
            if (!unreserved) {
                return false;
            }
        }
        return true;
    }

    /**
     * Fixes a platform dependent file name to URI form: the file separator becomes '/',
     * {@code C:blah} becomes {@code /C:blah}, {@code //blah} becomes {@code file://blah}.
     *
     * @param fileName the string to fix
     * @return the fixed string
     */
    public static String fixURI(final String fileName) {
        String str = fileName.replace(File.separatorChar, '/');
        if (str.length() >= 2) {
            final char ch1 = str.charAt(1);
            if (ch1 == ':') {
                final char ch0 = Character.toUpperCase(str.charAt(0));
                if (ch0 >= 'A' && ch0 <= 'Z') {
                    str = "/" + str;
                }
            }
            else if (ch1 == '/' && str.charAt(0) == '/') {
                str = "file:" + str;
            }
        }
        return str;
    }

    private static URI parse(final String uri) {
        try {
            return new URI(uri);
        }
        catch (final URISyntaxException e) {
            return null;
        }
    }

    private static UserDirCache getUserDirCache() {
        String rawDir;
        try {
            rawDir = System.getProperty("user.dir");
            if (rawDir == null) {
                rawDir = "";
            }
        }
        catch (final SecurityException ignored) {
            rawDir = "";
        }
        final UserDirCache cached = UserDirCache_;
        if (cached != null && rawDir.equals(cached.rawDir_)) {
            return cached;
        }
        String dir = rawDir.isEmpty() ? "" : fixURI(rawDir).replace(" ", "%20");
        if (!dir.endsWith("/")) {
            dir = dir + "/";
        }
        if (dir.startsWith("/")) {
            dir = removeDotSegments(dir);
        }
        final String fileBase = "file://" + dir;
        final boolean valid = parse(fileBase) != null;
        final UserDirCache updated = new UserDirCache(rawDir, dir, fileBase, valid);
        UserDirCache_ = updated;
        return updated;
    }

    private static String userDir() {
        return getUserDirCache().dir_;
    }

    /**
     * Resolves a URI reference against a base URI (RFC 3986, 5.2.2); neither is validated.
     *
     * @param base the absolute base URI
     * @param reference the reference
     * @return the target URI
     */
    public static String resolve(final String base, final String reference) {
        final Matcher r = URI_PARTS.matcher(reference);
        final Matcher b = URI_PARTS.matcher(base);
        if (!r.matches() || !b.matches()) {
            return reference;
        }
        final String scheme;
        final String authority;
        String path;
        final String query;
        if (r.group(1) != null) {
            scheme = r.group(1);
            authority = r.group(2);
            path = removeDotSegments(r.group(3));
            query = r.group(4);
        }
        else {
            scheme = b.group(1);
            if (r.group(2) != null) {
                authority = r.group(2);
                path = removeDotSegments(r.group(3));
                query = r.group(4);
            }
            else {
                authority = b.group(2);
                if (r.group(3).isEmpty()) {
                    path = b.group(3);
                    query = r.group(4) != null ? r.group(4) : b.group(4);
                }
                else {
                    if (r.group(3).startsWith("/")) {
                        path = removeDotSegments(r.group(3));
                    }
                    else {
                        path = removeDotSegments(merge(b.group(2), b.group(3), r.group(3)));
                    }
                    query = r.group(4);
                }
            }
        }

        final StringBuilder result = new StringBuilder();
        if (scheme != null) {
            result.append(scheme).append(':');
        }
        if (authority != null) {
            result.append("//").append(authority);
        }
        result.append(path);
        if (query != null) {
            result.append('?').append(query);
        }
        if (r.group(5) != null) {
            result.append('#').append(r.group(5));
        }
        return result.toString();
    }

    // RFC 3986, 5.2.3
    private static String merge(final String baseAuthority, final String basePath, final String path) {
        if (baseAuthority != null && basePath.isEmpty()) {
            return "/" + path;
        }
        return basePath.substring(0, basePath.lastIndexOf('/') + 1) + path;
    }

    // RFC 3986, 5.2.4
    private static String removeDotSegments(final String path) {
        if (path.indexOf('.') == -1) {
            return path;
        }
        String in = path;
        final StringBuilder out = new StringBuilder();
        while (!in.isEmpty()) {
            if (in.startsWith("../")) {
                in = in.substring(3);
            }
            else if (in.startsWith("./")) {
                in = in.substring(2);
            }
            else if (in.startsWith("/./")) {
                in = in.substring(2);
            }
            else if ("/.".equals(in)) {
                in = "/";
            }
            else if (in.startsWith("/../")) {
                in = in.substring(3);
                removeLastSegment(out);
            }
            else if ("/..".equals(in)) {
                in = "/";
                removeLastSegment(out);
            }
            else if (".".equals(in) || "..".equals(in)) {
                in = "";
            }
            else {
                int end = in.indexOf('/', in.charAt(0) == '/' ? 1 : 0);
                if (end == -1) {
                    end = in.length();
                }
                out.append(in, 0, end);
                in = in.substring(end);
            }
        }
        return out.toString();
    }

    private static void removeLastSegment(final StringBuilder out) {
        final int slash = out.lastIndexOf("/");
        out.setLength(slash == -1 ? 0 : slash);
    }

    /**
     * Converts an (expanded) system id into a URL to read from, without the {@code URL}
     * constructors deprecated since Java 20. {@code new URL(String)} accepted characters that
     * {@link URI} does not (spaces, quotes, {@code < > \\ ^ ` { | }}, a {@code %} without two hex
     * digits, a second {@code #}); they are percent-encoded first.
     *
     * @param systemId the system id
     * @return the URL
     * @throws MalformedURLException if the system id is empty, relative or has an unknown protocol
     */
    public static URL toURL(final String systemId) throws MalformedURLException {
        if (systemId == null || systemId.isEmpty()) {
            throw new MalformedURLException("no system id");
        }
        URI uri = parse(systemId);
        if (uri == null) {
            uri = parse(encodeIllegalCharacters(systemId));
        }
        if (uri == null) {
            throw new MalformedURLException("invalid system id: " + systemId);
        }
        try {
            return uri.toURL();
        }
        catch (final IllegalArgumentException e) {
            // not absolute
            final MalformedURLException exception = new MalformedURLException(e.getMessage() + ": " + systemId);
            exception.initCause(e);
            throw exception;
        }
    }

    /**
     * Percent-encodes the ASCII characters {@link URI} does not accept; brackets in the
     * authority (IPv6 hosts) stay.
     */
    private static String encodeIllegalCharacters(final String systemId) {
        int authorityEnd = -1;
        final int schemeEnd = systemId.indexOf("://");
        if (schemeEnd != -1) {
            authorityEnd = schemeEnd + 3;
            while (authorityEnd < systemId.length() && "/?#".indexOf(systemId.charAt(authorityEnd)) == -1) {
                authorityEnd++;
            }
        }

        final StringBuilder result = new StringBuilder(systemId.length() + 16);
        boolean fragment = false;
        for (int i = 0; i < systemId.length(); i++) {
            final char c = systemId.charAt(i);
            final boolean encode;
            if (c <= ' ' || c == 0x7F || "\"<>\\^`{|}".indexOf(c) != -1) {
                encode = true;
            }
            else if (c == '[' || c == ']') {
                encode = i >= authorityEnd;
            }
            else if (c == '%') {
                encode = i + 2 >= systemId.length()
                        || Character.digit(systemId.charAt(i + 1), 16) == -1
                        || Character.digit(systemId.charAt(i + 2), 16) == -1;
            }
            else if (c == '#') {
                encode = fragment;
                fragment = true;
            }
            else {
                encode = false;
            }

            if (encode) {
                result.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16)))
                    .append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
            else {
                result.append(c);
            }
        }
        return result.toString();
    }
}
