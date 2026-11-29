# Quickstart & Validation Guide: Single-Responsibility Inference and Closing-Objects Use Cases

**Feature**: `008-single-responsibility-usecases` | **Date**: 2026-11-29

## Prerequisites

- JDK 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)
- Maven offline build (`mvn -o ...`)

## Validation Scenarios

1. **Verify Legacy Symbols Removed**:
   Confirm 0 references to `InferenceUseCase` or `ManageInferenceUseCase` remain in `src/`.

2. **Run ArchUnit, Governance, and Split Use Case Unit Tests**:
   ```bash
   JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest,CreateInferenceUseCaseTest,InferenceQueryUseCasesTest,SaveClosingObjectsUseCaseTest,GetClosingObjectsUseCaseTest
   ```
   **Expected**: `BUILD SUCCESS` with 0 failures.
