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
package org.htmlunit.cyberneko.xerces.util;

/**
 * The translator to be used for mapping an encoding label to
 * the encoding to be used. This is used for the processing of
 * the meta tag.
 * see <a href='https://encoding.spec.whatwg.org/#names-and-labels'>
 * https://encoding.spec.whatwg.org/#names-and-labels</a>
 *
 * @author Ronald Brill
 */
public interface EncodingTranslator {
    /**
     * Returns the Java encoding name for an encoding label.
     *
     * @param encodingLabel the label, e.g. from the charset of a meta tag
     * @return the Java encoding name, or null if the label is unknown
     */
    String encodingNameFromLabel(String encodingLabel);
}
