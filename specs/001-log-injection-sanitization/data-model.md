# Data Model: Log Injection Sanitization

**Feature**: `001-log-injection-sanitization`  
**Date**: 2026-11-29

This feature introduces no persistent database entities or schema changes. It defines a single pure domain utility abstraction:

## Domain Utility: `LogSanitizer`

- **Package**: `com.biopatternsg.domain.util`
- **Type**: `public final class LogSanitizer` (stateless utility; `private` constructor)
- **Dependencies**: Pure Java standard library (`java.lang` only)

### Conceptual Model: Sanitized Log Value

| Attribute / Rule | Specification |
|------------------|---------------|
| **Input** | Any `Object` value (nullable) |
| **Null Handling** | `null` → `"null"` |
| **Control Character Neutralization** | `\r` → `_`, `\n` → `_`, `\t` → `_` |
| **Clean Input Preservation** | Any string without `\r`, `\n`, `\t` is returned unchanged |
| **Empty Input** | `""` → `""` |
| **Output** | Non-null, single-line `String` safe for SLF4J logging |
