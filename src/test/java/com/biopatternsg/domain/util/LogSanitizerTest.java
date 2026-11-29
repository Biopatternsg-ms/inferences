/*
 * Copyright © 2026 biopatternsg (biopatternsg@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.biopatternsg.domain.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LogSanitizerTest {

    @Test
    void shouldReturnNullStringWhenValueIsNull() {
        assertEquals("null", LogSanitizer.sanitize(null));
    }

    @Test
    void shouldNeutralizeCrLfCharacters() {
        assertEquals("pipe-1__forged", LogSanitizer.sanitize("pipe-1\r\nforged"));
    }

    @Test
    void shouldNeutralizeLfAndCrAndTabCharacters() {
        assertEquals("line1_line2_col1_col2", LogSanitizer.sanitize("line1\nline2\rcol1\tcol2"));
    }

    @Test
    void shouldReturnEmptyStringUnchanged() {
        assertEquals("", LogSanitizer.sanitize(""));
    }

    @Test
    void shouldReturnCleanStringUnchanged() {
        assertEquals("pipeline-123_OK", LogSanitizer.sanitize("pipeline-123_OK"));
    }

    @Test
    void shouldConvertAndSanitizeNonStringObject() {
        Object custom = new Object() {
            @Override
            public String toString() {
                return "obj\nid";
            }
        };
        assertEquals("42", LogSanitizer.sanitize(42));
        assertEquals("obj_id", LogSanitizer.sanitize(custom));
    }
}
