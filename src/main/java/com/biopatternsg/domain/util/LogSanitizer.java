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

/**
 * Pure domain utility for neutralizing control characters in untrusted values before logging
 * to prevent log injection (CWE-117).
 */
public final class LogSanitizer {

    private LogSanitizer() {
        // Utility class
    }

    /**
     * Sanitizes a value for safe single-line logging by replacing {@code \r}, {@code \n}, and
     * {@code \t} with {@code _}.
     *
     * @param value any value to log (may be {@code null})
     * @return {@code "null"} if {@code value} is {@code null}, otherwise the sanitized string
     */
    public static String sanitize(Object value) {
        if (value == null) {
            return "null";
        }
        return String.valueOf(value)
                .replace('\r', '_')
                .replace('\n', '_')
                .replace('\t', '_');
    }
}
