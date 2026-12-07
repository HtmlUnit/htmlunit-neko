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
import java.net.URI;
import java.net.URISyntaxException;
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
        final URI uri = parse(systemId);
        if (uri != null && uri.isAbsolute()) {
            return systemId;
        }

        final String id = fixURI(systemId);
        final String base;
        if (baseSystemId == null || baseSystemId.isEmpty() || baseSystemId.equals(systemId)) {
            base = "file://" + userDir();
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
                base = "file://" + userDir() + fixedBase;
            }
        }
        if (parse(base) == null || parse(id) == null) {
            return systemId;
        }
        return resolve(base, id);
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

    private static String userDir() {
        String dir;
        try {
            dir = fixURI(System.getProperty("user.dir")).replace(" ", "%20");
        }
        catch (final SecurityException ignored) {
            dir = "";
        }
        if (!dir.endsWith("/")) {
            dir = dir + "/";
        }
        return dir;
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
}
