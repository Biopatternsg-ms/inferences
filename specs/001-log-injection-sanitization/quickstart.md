# Quickstart Validation Guide: Log Injection Sanitization

**Feature**: `001-log-injection-sanitization`  
**Contract**: [log-sanitizer-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/contracts/log-sanitizer-contract.md)  
**Data Model**: [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/data-model.md)

## Prerequisites

- Java 21
- Maven (`mvn`)

## Validation Steps

### 1. Compile and Verify Unit & ArchUnit Tests

Run the full Maven verification suite from the service root:

```bash
mvn clean test
```

**Expected outcomes**:
- `LogSanitizerTest` passes all cases (`null`, `\r\n`, `\n`, `\r`, `\t`, empty string, clean string, non-string object).
- `ArchitectureLayerTest` passes all hexagonal layer isolation and naming convention checks.
- All existing unit tests pass with zero regressions.

### 2. Verify Full Build Verification

```bash
mvn clean verify
```

**Expected outcomes**:
- Build succeeds with exit code `0`.

### 3. Audit Unsanitized Log Sinks

Verify that all dynamic/untrusted arguments in `log.info`, `log.warn`, `log.error`, and `log.debug` across the 14 affected files use `LogSanitizer.sanitize(...)`, and confirm `0` CodeQL `java/log-injection` (CWE-117) alerts in CI (`pr-checks.yml`).
