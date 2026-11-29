# Feature Specification: Log Injection Sanitization

**Feature Branch**: `001-log-injection-sanitization`

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/01-log-injection-sanitization"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Sanitize User-Supplied Inputs in Service Logs (Priority: P1)

When users or client applications send requests containing identifiers (such as pipeline, user, group, or biological object identifiers), search queries, or request paths, the service logs those values for operational traceability. If any user-supplied value contains line-break or tab characters, the system must neutralize those characters before writing the log entry so that an attacker cannot forge additional log lines or corrupt the audit trail.

**Why this priority**: User-supplied request parameters and paths are the primary untrusted entry point exposed to external callers, making them the highest-risk vector for log forging (CWE-117) and automated security findings.

**Independent Test**: Can be fully tested by submitting requests or invoking service operations with identifiers, search terms, and paths containing newline, carriage-return, and tab characters, then verifying that every resulting log record remains a single line with those characters neutralized.

**Acceptance Scenarios**:

1. **Given** a caller provides a pipeline, user, group, or biological object identifier containing `\n` or `\r\n`, **When** the service logs the operation across request filters, controllers, or use cases, **Then** the logged value replaces `\r`, `\n`, and `\t` with `_` and produces no extra log lines.
2. **Given** a caller sends a request path or search query containing embedded control characters (`\r`, `\n`, `\t`), **When** the request is logged, **Then** the logged output contains the sanitized single-line representation without altering legitimate alphanumeric or punctuation characters.

---

### User Story 2 - Sanitize External System and Data Store Values in Logs (Priority: P2)

During normal operation and error handling, the service logs values obtained from external integrations, persistence stores, and logical inference executions. The system must sanitize all externally sourced values before logging them so that malformed or compromised upstream responses cannot inject forged entries into the service logs.

**Why this priority**: External APIs, databases, and subprocess outputs are secondary untrusted sources that can still propagate malicious or malformed line breaks into operational logs during failures or data ingestion.

**Independent Test**: Can be fully tested by simulating external integration responses, stored records, and inference execution outputs containing `\r`, `\n`, and `\t`, and confirming that all adapter log entries emit single-line sanitized text.

**Acceptance Scenarios**:

1. **Given** an external integration or data store returns an identifier, payload summary, or error detail containing `\r\n` or `\n`, **When** an outbound adapter logs the event or error, **Then** the logged value has all `\r`, `\n`, and `\t` characters replaced with `_`.
2. **Given** an inference execution produces output or error text containing line breaks, **When** the execution adapter logs diagnostic details, **Then** any untrusted external text is sanitized before being written to the log.

---

### User Story 3 - Provide a Single Reusable Sanitization Capability Across Layers (Priority: P3)

Maintainers and auditors need a single, pure, dependency-free sanitization capability accessible across all architectural layers so that log neutralization behaves identically everywhere and adheres to strict layer-isolation rules without duplicating sanitization logic.

**Why this priority**: Centralizing sanitization prevents inconsistent character handling across 14+ service components and ensures future features reuse the same verified behavior without introducing architectural coupling.

**Independent Test**: Can be fully tested by verifying the sanitization utility in isolation against null, clean, and control-character inputs, and confirming it has no dependencies on external frameworks or outer layers.

**Acceptance Scenarios**:

1. **Given** a `null` value is passed to the sanitization capability, **When** it is sanitized for logging, **Then** it returns `"null"` safely without throwing an error.
2. **Given** a clean string without `\r`, `\n`, or `\t`, **When** it is sanitized for logging, **Then** the exact original text is returned unchanged.

---

### Edge Cases

- What happens when a logged value is `null`? The sanitizer returns `"null"` without throwing a null-pointer error.
- What happens when a logged value contains combined CRLF (`\r\n`), standalone LF (`\n`), standalone CR (`\r`), or tab (`\t`) characters? Each character is replaced with `_` (for example, `\r\n` becomes `__`).
- What happens when a logged value is an empty string `""`? It returns `""` unchanged.
- What happens when a non-string value (such as a numeric ID, collection summary, or domain object) is passed for sanitization? It is safely converted to its textual representation first, and then all `\r`, `\n`, and `\t` characters are replaced with `_`.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST provide a centralized, dependency-free log sanitization capability in the core domain layer that accepts any value (including `null`) and returns a safe, single-line string representation.
- **FR-002**: The log sanitization capability MUST replace every carriage return (`\r`), line feed (`\n`), and horizontal tab (`\t`) character with an underscore (`_`), while leaving all other characters unchanged.
- **FR-003**: The log sanitization capability MUST return `"null"` when given a `null` input.
- **FR-004**: System MUST sanitize all user-supplied values (including request paths, query parameters, headers, and domain identifiers) before writing them to any operational log across request filters, inbound controllers, and application use cases.
- **FR-005**: System MUST sanitize all externally sourced values (including external service responses, persistence records, and subprocess outputs or errors) before writing them to any operational log in outbound adapters.
- **FR-006**: System MUST preserve existing architectural layer boundaries and automated verification gates so that adding log sanitization introduces no forbidden dependencies or behavioral regressions.

### Key Entities

- **Sanitized Log Value**: A single-line textual representation of an untrusted or external value in which line-break and tab control characters (`\r`, `\n`, `\t`) have been neutralized to `_`, preventing log forging (CWE-117).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of user-supplied and externally sourced values written to operational logs across all 14 affected service components are wrapped with the centralized sanitization capability.
- **SC-002**: 100% of test cases covering `null`, `\r\n`, `\n`, `\r`, `\t`, empty, and clean inputs produce single-line outputs with zero unescaped line breaks.
- **SC-003**: Automated security static analysis reports 0 log-injection (`CWE-117`) findings across the service.
- **SC-004**: 100% of existing architectural compliance checks and unit tests continue to pass after the sanitization changes are applied.

## Assumptions

- Replacing `\r`, `\n`, and `\t` with `_` and representing `null` as `"null"` is the standard sanitization convention for this service, matching the security specification in `REQ-01`.
- Static, developer-authored log message templates and constant labels that contain no user-supplied or external data do not require wrapping.
- The scope of this feature covers the new domain sanitization utility, its unit tests, and all 14 existing classes across inbound, application, and outbound layers identified in the security audit (`InferenceController`, `InferencesPathFilter`, 7 use cases, and 5 outbound adapters).
