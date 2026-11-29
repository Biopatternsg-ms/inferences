# Java Language and Clean Code Rules

> **Scope:** Generic standard for BioPatternsG Java/Quarkus Microservices  
> **Language:** Java 21+  
> **Framework:** Quarkus 3.x | Lombok

This document establishes the mandatory **Java coding standards, method design, lambda practices, security logging, and static mapper conventions** that developers and AI agents must follow when writing or refactoring Java code in any BioPatternsG microservice.

*(For Hexagonal Architecture boundaries, layer responsibilities, and verification gates, see [`architecture-rules.md`](architecture-rules.md)).*

---

## 1. Method Signatures and Parameter Encapsulation

### 1.1. Maximum 3 Parameters Rule
- No method in a Use Case, Application Service, or Adapter should accept more than **3 individual parameters**.
- When an operation requires more than 3 inputs, encapsulate them into a Java `record`, Domain Model, or Command/Query object (e.g., `CreateResourceCommand`, `SearchCriteria`, `ExecutionInput`).

### 1.2. Single-Responsibility Private Methods
- Break down complex multi-step methods into small, single-responsibility private methods with names that express clear intent (e.g., `validateInput(...)`, `resolveEntities(...)`, `persistResults(...)`, `buildSummary(...)`).
- Public methods should read top-to-bottom as a clean sequence of high-level steps without deep nesting (keeping Cognitive Complexity low).

---

## 2. Clean Code in Streams and Lambda Expressions

### 2.1. Zero Business Logic & Zero Multi-line Builders Inside Lambdas
- Never embed multi-line business calculations, conditional `if/else` branching, `try/catch` blocks, or multi-line object builders inside stream/optional lambda expressions (`.map(...)`, `.filter(...)`, `.forEach(...)`, `.orElseGet(...)`).
- Lambdas must be single-expression calls or method references (`this::helperMethod`, `ItemMapper::collectionToModel`) that delegate to descriptive private methods or static mappers.

```java
// ❌ INCORRECT: Multi-line object construction or logic inside lambda
List<DomainItem> items = documents.stream()
        .map(doc -> {
            List<String> tags = doc.getTags() != null ? doc.getTags() : List.of();
            return new DomainItem(doc.getId(), doc.getName(), tags);
        })
        .toList();

// ✅ CORRECT: Lambda delegates via method reference to a helper or static mapper
List<DomainItem> items = documents.stream()
        .map(ItemMapper::collectionToModel)
        .toList();
```

### 2.2. Modern Java 21 Idioms
- Prefer immutable stream terminal collection `.toList()` over `Collectors.toList()` when mutability is not required.
- Prefer Java `record` types for immutable Domain Models (`domain.model.*`) and DTOs (`dtos.*`, `adapters.dtos.*`, `clients.dtos.*`).
- Use pattern matching and enhanced `switch` expressions (`switch (status) { case COMPLETED -> ... }`) for exhaustive enum handling without fall-through bugs.

---

## 3. Dependency Injection and Class Design

### 3.1. Constructor Injection over Field Injection
- Prefer `private final` fields with constructor injection (`@RequiredArgsConstructor` from Lombok or an explicit constructor with `@Inject` / `@RestClient` / `@ConfigProperty`) over mutable `@Inject` field injection.
- Never leave unused injected fields in any class.

### 3.2. Immutability and Null Safety
- Use `Objects.equals(a, b)` for null-safe equality checks.
- Guard collection and map parameters and return empty collections (`Collections.emptyList()`, `Collections.emptyMap()`, or `List.of()`) rather than `null` for collection return types.
- Avoid dead/no-op statements (such as standalone `Response.ok().build();` calls whose return value is ignored) and ensure JAX-RS `Response` objects returned by REST clients are properly closed (e.g., with `try-with-resources`).

### 3.3. Explicit `toString()` on Domain Models and DTOs (`record` / `@ToString`)
- Every class in `domain.model.*` and any DTO package (`dtos.*`, `adapters.dtos.*`, `clients.dtos.*`) **must** define an explicit `toString()` implementation—either automatically as a Java `record` or via Lombok's `@ToString` / `@Data` annotation for non-record classes—instead of relying on `Object.toString()`.
- This prevents `Use of default toString()` static analysis findings (e.g., CodeQL / Sonar) and ensures meaningful log/debug representations.
- Exclude sensitive fields (e.g., API keys, passwords, tokens, secrets) with `@ToString.Exclude` whenever applicable.

### 3.4. Log Injection Prevention (CWE-117 / CodeQL)
- **Never** log raw user-provided, message-queue, or external API values directly via SLF4J (`log.info`, `log.warn`, `log.error`, `log.debug`). Unsanitized line breaks (`\n`, `\r`) allow log forging and trigger static analysis `java/log-injection` alerts.
- Always sanitize untrusted/external values before logging (e.g., via a pure domain helper such as `LogSanitizer.sanitize(value)` that handles `null` and replaces `\n` and `\r` with `_`).

```java
// ❌ INCORRECT: Raw user-provided value logged directly (CodeQL java/log-injection)
log.info("Executing operation for pipelineId=[{}], term=[{}]", pipelineId, term);

// ✅ CORRECT: Untrusted values sanitized before logging
log.info("Executing operation for pipelineId=[{}], term=[{}]",
        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(term));
```

---

## 4. Static Mappers (`infrastructure.mapper`)

### 4.1. Stateless Utility Classes and Pure Functions
For all new or refactored mapper classes under `infrastructure.mapper.*`:
- **Class Definition:** Declare every mapper class as `public final class` with a `private` constructor to prevent instantiation.
- **Pure Functions:**
  - All mapping methods must be `public static`, deterministic, and free of side effects.
  - Zero mutable state or instance fields.
  - No CDI annotations (`@ApplicationScoped`, `@Singleton`, `@RequestScoped`).
  - No runtime reflection or bytecode-generation libraries.
- **Graceful Null Safety:** Every mapping method must safely handle `null` inputs by returning `null` or an empty collection (`List.of()`) without throwing `NullPointerException`.

### 4.2. Standardized Method Naming Conventions
All static mappers should follow clear, consistent naming conventions:

1. **Request DTO → Domain Model:**
   - `requestToModel(XRequest request)`
2. **Database Collection / Entity → Domain Model:**
   - `collectionToModel(XCollection collection)`
   - `collectionToModelList(List<XCollection> list)`
3. **Domain Model → Database Collection / Entity:**
   - `modelToCollection(XModel model)`
   - `modelToCollectionList(List<XModel> list)`
4. **Domain Model → Delivery / Response DTO:**
   - `fromDomain(XModel model)` / `modelToResponse(XModel model)`
   - `modelToResponseList(List<XModel> list)`
5. **External Client / Provider DTO → Domain Model:**
   - `<provider>ToModel(ProviderResponse response)`
   - `<provider>ToModelList(List<ProviderResponse> list)`
