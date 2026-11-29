# Quickstart & Validation Guide: Constructor Injection & Explicit `toString()`

**Feature**: `006-constructor-injection-tostring` | **Date**: 2026-11-29

## Prerequisites

- JDK 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)
- Maven offline build (`mvn -o ...`)

## Validation Scenarios

1. **Audit Outbound Adapters for Field Injection**:
   Verify zero field-level `@Inject` / `@RestClient` / `@ConfigProperty` annotations in `src/main/java/com/biopatternsg/infrastructure/adapters/out/`.

2. **Audit `domain.model` & `infrastructure.dtos` for Explicit `toString()`**:
   ```bash
   grep -rnL "record \|@ToString\|@Data\|toString(" src/main/java/com/biopatternsg/domain/model/ src/main/java/com/biopatternsg/infrastructure/dtos/
   ```
   **Expected**: Empty output (0 files missing explicit `toString()`).

3. **Run ArchUnit & Unit Tests**:
   ```bash
   JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,ExplicitToStringTest,PubmedIntegrationRepositoryAdapterTest,PathwayRepositoryAdapterTest
   ```
   **Expected**: `BUILD SUCCESS` with 0 failures.
