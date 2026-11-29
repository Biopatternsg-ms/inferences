# Quickstart & Validation Guide: Controller Cleanup, Async Error Fix, and Lambda Simplification

**Feature**: `005-controller-cleanup-lambdas` | **Date**: 2026-11-29

## Prerequisites

- JDK 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)
- Maven offline build (`mvn -o ...`)

## Validation Scenarios

1. **Compile & ArchUnit Layer Verification**:
   ```bash
   JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest
   ```
   **Expected**: `7/7` ArchUnit rules pass (`BUILD SUCCESS`), confirming `*Controller`, `*Mapper`, and `domain.model` isolation.

2. **New & Updated Unit Tests**:
   ```bash
   JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o surefire:test -Dtest=BiologicalObjectMapperTest,GroupedPathwaysPageTest
   ```
   **Expected**: All unit tests for `BiologicalObjectMapper.modelToResponse(...)` (null-safety + field mapping) and `GroupedPathwaysPage.isEmpty()` (empty vs populated combinations) pass.

3. **Lambda & Overload Inspection**:
   - Inspect `InferenceController.java` to confirm:
     - `findRoles.execute(...)` executes inside `runAsyncSafely(...)` -> `executeSafely(...)` `try/catch`.
     - Zero multi-line lambdas remain in `InferenceController.java`.
     - Zero inline `BiologicalObjectDTO` constructors or `hasNoDataAtAll` emptiness checks remain.
     - Unannotated 6-parameter `getGroupedPathways` overload is removed.
