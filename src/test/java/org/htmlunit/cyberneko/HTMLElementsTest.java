/*
 * Copyright (c) 2002-2009 Andy Clark, Marc Guillemot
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
package org.htmlunit.cyberneko;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link HTMLElements}.
 *
 * @author Ronald Brill
 */
public class HTMLElementsTest {

    /**
     * The default elements are shared, but a changed element is only visible in the changed instance.
     */
    @Test
    public void setElementDoesNotChangeOtherInstances() {
        final HTMLElements before = new HTMLElements();
        final HTMLElements changed = new HTMLElements();
        final HTMLElements.Element section = before.getElement("section");
        assertSame(section, changed.getElement("section"));

        final HTMLElements.Element custom = new HTMLElements.Element(HTMLElements.SECTION, "SECTION",
                HTMLElements.Element.EMPTY, HTMLElements.BODY, null);
        final HTMLElements.Element added = new HTMLElements.Element((short) (HTMLElements.UNKNOWN + 7), "MY-TAG",
                HTMLElements.Element.BLOCK, HTMLElements.BODY, null);
        changed.setElement(custom);
        changed.setElement(added);

        assertSame(custom, changed.getElement("section"));
        assertSame(custom, changed.getElement("SECTION"));
        assertSame(added, changed.getElement("my-tag"));
        assertSame(before.getElement("div"), changed.getElement("div"));

        for (final HTMLElements other : new HTMLElements[] {before, new HTMLElements()}) {
            assertSame(section, other.getElement("section"));
            assertSame(section, other.getElement("SECTION"));
            assertNull(other.getElement("my-tag", null));
        }
    }
}
