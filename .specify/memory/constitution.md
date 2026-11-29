# BioPatternsG Microservice Constitution (`inferences`)

## Core Principles

### I. Hexagonal Architecture & Strict Layer Isolation (NON-NEGOTIABLE)
Every feature must adhere to Hexagonal Architecture (Ports & Adapters) as defined in `.agents/architecture-rules.md`:
- `domain` is pure Java and framework-free; it must never depend on `application` or `infrastructure`.
- `application` depends only on `domain`; it must never depend on `infrastructure`.
- All inbound traffic (REST controllers, consumers) enters exclusively through Inbound Port interfaces (`domain.port.in.*`); concrete `*UseCase` classes are never injected directly.
- All outbound dependencies (MongoDB, internal REST clients, SWI-Prolog CLI) sit behind Outbound Port interfaces (`domain.port.out.*`) implemented by `*Adapter` classes.

### II. Clean Java 21 & Static Pure Mappers
All new and refactored code must follow `.agents/java-rules.md`:
- Maximum 3 parameters per method in Use Cases, Application Services, and Adapters (encapsulate larger inputs in records/commands).
- Zero multi-line business logic or object builders inside stream/optional lambdas; delegate to private helpers or static mappers.
- Prefer Java `record` types for immutable domain models/DTOs, constructor injection (`private final`), and explicit `toString()` (`record` or `@ToString`).
- All new/refactored mappers must be `public final` stateless utility classes with `public static` pure, null-safe functions.

### III. Security & Safe Observability
- Prevent Log Injection (CWE-117): never log raw user-provided or external API values without sanitization (strip `\n`, `\r`).
- Never log secrets, credentials, or sensitive tokens (`@ToString.Exclude`).
- Close all external HTTP `Response` resources safely (`try-with-resources`) and enforce explicit timeouts on REST clients and external subprocesses.

### IV. Isolated & Bounded Concurrency
- Long-running operations (role discovery, role updates, pathway inference) run asynchronously via Quarkus `ManagedExecutor` while capturing request headers (`x-user-id`) on the request thread first.
- External SWI-Prolog (`swipl`) executions must remain isolated per request, bounded by concurrency semaphores, execution timeouts, and pathway limits, with guaranteed cleanup of temporary files.

### V. Automated Verification Gates (NON-NEGOTIABLE)
Before any feature or refactor is considered complete:
- Code must compile cleanly (`mvn clean compile`).
- Hexagonal architecture and naming conventions must pass ArchUnit (`ArchitectureLayerTest`).
- Unit tests covering new/modified behavior must pass (`mvn test`).

## Technology & Runtime Constraints

- **Language & Runtime:** Java 21, Quarkus 3.x, Maven.
- **Persistence:** MongoDB with Quarkus Panache (`PanacheMongoRepository`).
- **Logical Inference Engine:** SWI-Prolog (`swipl`) executed as isolated subprocesses.
- **Inter-Service Communication:** MicroProfile REST Client with explicit connect/read timeouts.

## Development Workflow & Quality Gates

1. **Specification & Planning:** New features follow SpecKit (`/speckit-specify` → `/speckit-plan` → `/speckit-tasks` → `/speckit-implement`) anchored to this constitution.
2. **Naming Conventions (ArchUnit-enforced):** `*UseCase` in `application.usecase`, `*Controller` in `infrastructure.adapters.in.restcontrollers`, `*Adapter` in `infrastructure.adapters.out`.
3. **Documentation Sync:** Keep `.agents/architecture.md` synchronized when adding endpoints, collections, or integrations.

## Governance

This constitution supersedes ad-hoc practices within the service. Amendments require updating this document alongside `.agents/architecture-rules.md` or `.agents/java-rules.md` when ecosystem-wide standards change. All PRs and AI-generated changes must verify compliance against ArchUnit and the unit test suite.

**Version**: 1.0.0 | **Ratified**: 2026-11-29 | **Last Amended**: 2026-11-29
