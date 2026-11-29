# Architectural Rules and Design Standards

> **Scope:** Generic standard for BioPatternsG Java/Quarkus Microservices  
> **Package Base:** `com.biopatternsg.*` (or service root package)  
> **Stack:** Java 21+ | Quarkus 3.x | Hexagonal Architecture (Ports & Adapters) / Clean Architecture

This document establishes the mandatory **architectural rules, layer boundaries, and component responsibilities** that developers and AI agents must follow when creating or modifying features in any BioPatternsG Quarkus microservice.

*(For Java language, clean code, lambdas, security logging, and static mapper coding rules, see [`java-rules.md`](java-rules.md)).*
*(For this specific microservice's endpoints, use cases, collections, and integrations, see [`architecture.md`](architecture.md)).*

---

## 1. Hexagonal Layer Boundaries & Isolation

1. **Domain Layer (`domain.*`):**
   - Pure business core: `domain.model.*`, inbound ports (`domain.port.in.*` or `domain.ports.in.*`), outbound ports (`domain.port.out.*` or `domain.ports.out.*`), and pure domain utilities (`domain.util.*`).
   - **MUST NOT** depend on `application..`, `infrastructure..`, or any delivery, persistence, or messaging frameworks (e.g., `jakarta.ws.rs.*`, MongoDB Panache, JPA/Hibernate, RabbitMQ, Kafka, Vert.x).
   - Cross-cutting pure domain utilities (such as log sanitizers or value validators) must remain framework-free.

2. **Application Layer (`application.*`):**
   - Contains Use Cases (`application.usecase.*`), Application Services (`application.services.*`, `application.services.impl.*`), and application-level utilities (`application.util.*`).
   - **MUST** depend only on `domain..` and **MUST NOT** depend on `infrastructure..`.
   - Can only be accessed from outer layers (`infrastructure`) through Inbound Ports (`domain.port.in.*` / `domain.ports.in.*`).
   - *Persistence Boundary Rule:* Persistence entities/documents (e.g., `infrastructure.mongo.*` or JPA entities) belong strictly to `infrastructure`. All **new or refactored** Use Cases and Outbound Ports must strictly accept and return pure Domain Models (`domain.model.*`), never persistence entities.

3. **Infrastructure Layer (`infrastructure.*`):**
   - Contains all framework-dependent adapters and technical plumbing:
     - **Inbound adapters:** REST controllers (`adapters.in.restcontrollers.*`), message consumers (`adapters.in.consumers.*`), schedulers, or CLI triggers.
     - **Outbound adapters:** Persistence repositories (`adapters.out.*`), external/internal HTTP service adapters (`adapters.out.external_repositories.*`), message producers (`adapters.out.producers.*`), or native/CLI engine executors (e.g., Prolog/Python subprocesses).
     - **Technical support:** Delivery/client DTOs (`dtos.*`, `adapters.dtos.*`, `clients.dtos.*`), MicroProfile REST clients (`clients.*`), static mappers (`mapper.*`), persistence entities (`mongo.*`), request filters/interceptors (`filters.*`, `config.interceptors.*`), lifecycle hooks (`boot_functions.*`), and infrastructure utilities (`util.*`).

---

## 2. Use Cases (`application.usecase`)

### 2.1. Single Entry-Point Responsibility
- Each Use Case represents a single business interaction and implements its dedicated Inbound Port interface defined under `domain.port.in.*` (or `domain.ports.in.*`).
- Use Cases must implement only the contract methods defined by their inbound port interface (typically `execute(...)` or cohesive domain operations).
- Concrete Use Case classes (`*UseCase.java`) must **never** be directly injected or instantiated across layers; callers (REST controllers, message consumers, etc.) must always depend on the Inbound Port interface.

### 2.2. Use Cases as Lightweight Orchestrators
Implementations (`*UseCase.java`) must remain lean and act purely as orchestrators:
- Validate input preconditions and business constraints (e.g., null/blank ID guards, domain invariants, idempotency/caching checks).
- Coordinate execution by invoking Outbound Ports (`domain.port.out.*` / `domain.ports.out.*`) or Application Services (`application.services.*`).
- Report pipeline step progress, completion metrics, and failure states through the corresponding orchestration outbound port when the use case participates in an asynchronous pipeline.
- Delegate reusable multi-step algorithms, complex transformations, or cross-service query strategies to **Application Services**.

### 2.3. Mandatory Use Case Documentation (`.agents/use_cases/`)
- **Mandatory English Language:** All Use Case documentation files under `.agents/use_cases/` (including `README.md` and every `<UseCaseName>.md` file) **must be written strictly in English**.
- **New Use Cases:** Whenever a new Use Case is created, a corresponding markdown document must be created in English under `.agents/use_cases/<UseCaseName>.md` describing:
  1. Business problem and purpose.
  2. Input and output contracts (Inbound port, Outbound ports, Application Services).
  3. Step-by-step execution flow.
  4. Sequence diagram using Mermaid format (`sequenceDiagram`).
  5. Edge cases, caching/idempotency behavior, and validation failure scenarios.
- **Modifications:** Whenever an existing Use Case signature, flow, or rule is modified, its documentation in `.agents/use_cases/<UseCaseName>.md` must be updated synchronously in English (creating the file if it does not yet exist).
- **Mandatory Index References (`README.md` & `architecture.md`):** Whenever a new Use Case documentation file is added (or an existing one is renamed/repurposed), its reference and link **must** be added/updated in both:
  1. `.agents/use_cases/README.md` (the Use Cases catalog index).
  2. The Use Cases section of `.agents/architecture.md`.

---

## 3. Application Services (`application.services`)

### 3.1. Encapsulating Complex Business Logic and Strategies
- Reusable multi-step domain workflows, scoring/alignment/grouping algorithms, and cross-service query coordination belong in **Application Services** rather than being duplicated across Use Cases.

### 3.2. Strict Encapsulation and Interface-Implementation Separation
For any new or refactored Application Service:
1. **Interface Contract:** Define the public contract as an interface under `application.services.*`.
2. **Hidden Implementation:** Place the implementation class in `application.services.impl.*` annotated with `@ApplicationScoped`.
3. **Encapsulation:** Concrete implementation classes must not expose internal helper methods publicly; only the interface contract methods should be visible outside the package.
4. **CDI Injection:** Always inject the **interface** into Use Cases or other Application Services, never the concrete implementation class.

### 3.3. Service Injection and Dependencies
- Application Services may coordinate multiple Outbound Ports (`domain.port.out.*` / `domain.ports.out.*`).
- **Prohibition:** Application Services must **never** be injected directly into REST Controllers or Message Consumers; all external traffic must enter via Inbound Ports implemented by Use Cases.

---

## 4. Inbound Adapters (REST Controllers, Messaging Consumers & Lifecycle)

### 4.1. Zero Business Logic in REST Controllers (`infrastructure.adapters.in.restcontrollers.*`)
- Controllers are strictly HTTP delivery adapters:
  1. Receive and validate HTTP requests (`@Valid`) using DTOs.
  2. Extract request-scoped context/headers (such as `x-user-id` via `@HeaderParam` or request-scoped session context) **on the request thread** before dispatching any asynchronous background tasks.
  3. Map request DTOs to Domain Models (via static mappers) and invoke the Use Case through its Inbound Port interface — either synchronously (`200 OK`, `201 Created`, `404 Not Found`, `400 Bad Request`) or asynchronously (`202 Accepted`) via a Quarkus `ManagedExecutor` + `CompletableFuture.runAsync(...)`.
  4. Map the domain result to a response DTO and return the appropriate HTTP `Response`.
- **No** business branching, domain calculations, or direct repository/persistence queries are allowed inside controller methods.

### 4.2. Messaging Consumers (`infrastructure.adapters.in.consumers.*`, when applicable)
- Message consumers (e.g., RabbitMQ `@Incoming`, Kafka) are inbound delivery adapters:
  1. Deserialize incoming queue payloads into Domain Models.
  2. Delegate business processing to a dedicated Inbound Port rather than orchestrating multiple outbound repositories directly inside the consumer.
  3. Handle transport, parsing, and downstream errors safely with structured logging and guaranteed progress/acknowledgement handling (`finally`) so pipelines never deadlock.

### 4.3. Startup Lifecycle & Request Context (when applicable)
- Startup hooks (observing `StartupEvent`) and JAX-RS filters/interceptors belong in `infrastructure` (`boot_functions.*`, `filters.*`, `config.interceptors.*`).
- Always capture request-scoped headers/context synchronously before handing work off to background threads.

### 4.4. Validation and Error Handling
- Structural request validation uses Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@NotNull`, `@NotEmpty`) on request DTOs.
- Business existence checks, deduplication, caching decisions, and domain state transitions belong in Use Cases or Application Services — never in controllers or consumers.
- Use the service's standardized exception handling mechanism (e.g., JAX-RS `ExceptionMapper` or shared exception handler library) to translate domain/technical errors into consistent HTTP responses.

---

## 5. Outbound Adapters (`infrastructure.adapters.out.*`)

### 5.1. Persistence Repository Adapters
- Implement repository ports defined in `domain.port.out.repositories.*` (or `domain.ports.out.repositories.*`) using the chosen persistence technology (e.g., `PanacheMongoRepository<*>`).
- Convert persistence entities/collections to Domain Models via mappers before returning to the Application layer.

### 5.2. External & Internal Service Adapters
- External APIs and internal microservices are consumed via MicroProfile REST Clients (`@RegisterRestClient`) and exposed to the Domain/Application layers exclusively through `*Adapter` classes implementing an Outbound Port.
- Apply timeouts, retries, or rate limiting strictly inside the infrastructure adapter/client layer.

### 5.3. Messaging Producer & Native Engine Adapters (when applicable)
- Message publishers (e.g., `@Channel`) and external process/engine executors (e.g., CLI subprocesses, isolated RAM-disk workers) must sit behind an Outbound Port interface and encapsulate concurrency limits, timeouts, and temporary resource cleanup inside the adapter.

---

## 6. Architectural Naming & Verification Gates

### 6.1. Mandatory Naming Conventions (Enforced by ArchUnit)
- Classes in `..application.usecase..` must end with `UseCase`.
- Classes in `..infrastructure.adapters.in.restcontrollers..` must end with `Controller`.
- Classes in `..infrastructure.adapters.out..` must end with `Adapter`.

### 6.2. Mandatory Verification Commands
Before completing any task, verify compilation, architectural compliance, and unit tests (using `./mvnw` or `mvn` depending on the environment):

```bash
# 1. Compile classes (required before ArchUnit imports target/classes)
mvn clean compile

# 2. Run Hexagonal Architecture tests (and DocumentationGovernanceTest if present)
mvn test -Dtest=ArchitectureLayerTest

# 3. Run the full unit test suite
mvn test
```
