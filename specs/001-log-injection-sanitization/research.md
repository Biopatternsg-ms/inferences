# Research: Log Injection Sanitization

**Feature**: `001-log-injection-sanitization`  
**Date**: 2026-11-29  
**Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/spec.md)

## Research Decisions

### 1. Placement and Purity of `LogSanitizer`

- **Decision**: Place `LogSanitizer` in `com.biopatternsg.domain.util` (`src/main/java/com/biopatternsg/domain/util/LogSanitizer.java`) as a `public final class` with a `private` constructor and zero external or framework imports.
- **Rationale**:
  - `ArchitectureLayerTest.domainLayerIsolationTest` enforces that `com.biopatternsg.domain..` never depends on `application..` or `infrastructure..`.
  - Constitution Principle I requires `domain` to be pure Java and framework-free.
  - Both `application` (`usecase`) and `infrastructure` (`filters`, `restcontrollers`, `adapters.out`) are allowed to depend on `domain`, making `com.biopatternsg.domain.util` the only layer accessible to all 14 affected classes without violating ArchUnit rules.
- **Alternatives considered**:
  - Placing `LogSanitizer` in `infrastructure` (rejected: `application` cannot depend on `infrastructure` per `applicationLayerIsolationTest`).
  - Placing `LogSanitizer` in `application` (rejected: `ArchitectureLayerTest.layerApplicationTest` forbids `infrastructure` from accessing `application`).

### 2. Sanitization Method Signature and Behavior

- **Decision**: Implement `public static String sanitize(Object value)` returning `"null"` when `value == null`, otherwise converting via `String.valueOf(value)` and replacing `\r`, `\n`, and `\t` with `_`.
- **Rationale**:
  - Accepting `Object` allows callers to pass `String`, numeric types, `ObjectId`/IDs, enums, or DTOs uniformly without pre-converting to `String` at every log site.
  - Returning `"null"` matches standard Java `String.valueOf((Object) null)` semantics while preventing `NullPointerException`.
  - Replacing `\r`, `\n`, and `\t` (e.g., `String.valueOf(value).replace('\r', '_').replace('\n', '_').replace('\t', '_')`) eliminates CRLF/LF/CR/tab log forging (CWE-117) and satisfies CodeQL's `java/log-injection` sanitizer recognition.
- **Alternatives considered**:
  - Returning `""` for `null` (rejected: `"null"` preserves diagnostic visibility in logs when an expected identifier is missing).
  - Using regex `replaceAll("[\\r\\n\\t]", "_")` (rejected: repeated single-character `.replace(char, char)` avoids regex compilation overhead on hot logging paths).

### 3. Scope of Log Call Remediation

- **Decision**: Wrap every untrusted/user-supplied or externally sourced argument passed to `log.info`, `log.warn`, `log.error`, and `log.debug` across the 14 identified classes (150 total log statements audited in `src/main/java`). Static string literals and constant messages with no dynamic/untrusted arguments do not require wrapping; exception objects passed as the final `Throwable` argument to SLF4J remain as the trailing parameter while any interpolated message/string values are sanitized.
- **Rationale**:
  - CodeQL `java/log-injection` tracks taint from HTTP inputs (`@PathParam`, `@QueryParam`, `@HeaderParam`, request URI/paths), database entities, REST client responses, and subprocess outputs into SLF4J log sinks.
  - Wrapping all dynamic/untrusted arguments in the 14 classes ensures 0 CWE-117 findings across `inferences`.
- **Alternatives considered**:
  - Custom Logback/JBoss LogManager pattern encoder (rejected: global log encoders do not always satisfy CodeQL static taint-flow analysis at the SLF4J call site and are harder to unit-test in pure domain).
