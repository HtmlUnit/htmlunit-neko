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

/**
 * The HTML parser: scanner, tag balancer and configuration.
 * <p>
 * An {@link org.htmlunit.cyberneko.HTMLConfiguration} connects the components to a pipeline
 * of XNI document events:</p>
 * <ol>
 * <li>{@link org.htmlunit.cyberneko.HTMLScanner} reads the input and generates the events,
 *     without balancing anything,</li>
 * <li>{@link org.htmlunit.cyberneko.filters.NamespaceBinder} binds namespaces (only if the
 *     namespaces feature is on),</li>
 * <li>{@link org.htmlunit.cyberneko.HTMLTagBalancer} balances the tags and fixes the structure
 *     like a browser does,</li>
 * <li>the filters set with the filters property, in their order,</li>
 * <li>the document handler, e.g. one of the parsers in {@code org.htmlunit.cyberneko.parsers}.</li>
 * </ol>
 * <p>
 * Thread safety: parser and configuration instances are not thread-safe; use one per thread.
 * {@link org.htmlunit.cyberneko.HTMLNamedEntitiesParser} is an immutable singleton that is
 * shared. An {@link org.htmlunit.cyberneko.HTMLElements} instance can be shared once it is set
 * up and no longer modified; {@link org.htmlunit.cyberneko.HTMLElements.HTMLElementsWithCache}
 * caches lookups and is not thread-safe.</p>
 */
package org.htmlunit.cyberneko;
