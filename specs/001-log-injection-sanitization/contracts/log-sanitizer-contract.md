# Contract: `LogSanitizer` Domain Utility API

**Feature**: `001-log-injection-sanitization`  
**Package**: `com.biopatternsg.domain.util`

## Public Interface

```java
package com.biopatternsg.domain.util;

public final class LogSanitizer {

    private LogSanitizer() {
        // Utility class
    }

    public static String sanitize(Object value) {
        // ...
    }
}
```

## Behavioral Contract

1. **Null Input**: `LogSanitizer.sanitize(null)` MUST return `"null"`.
2. **CRLF / LF / CR / Tab Neutralization**:
   - `"\n"` → `"_"`
   - `"\r"` → `"_"`
   - `"\r\n"` → `"__"`
   - `"\t"` → `"_"`
3. **Clean Input**: `LogSanitizer.sanitize("pipeline-123")` MUST return `"pipeline-123"`.
4. **Empty Input**: `LogSanitizer.sanitize("")` MUST return `""`.
5. **Non-String Objects**: `LogSanitizer.sanitize(42)` MUST return `"42"`; objects whose `toString()` contains `\r`, `\n`, or `\t` MUST have those characters replaced with `_`.
6. **Layer Purity**: `LogSanitizer` MUST NOT import any class outside `java.lang` (zero Quarkus, SLF4J, Lombok, or outer-layer imports).
