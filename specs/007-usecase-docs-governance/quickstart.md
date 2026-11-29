# Quickstart & Validation Guide: English Use Case Documentation and Governance Parity

**Feature**: `007-usecase-docs-governance` | **Date**: 2026-11-29

## Prerequisites

- JDK 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)
- Maven offline build (`mvn -o ...`)

## Validation Scenarios

1. **Verify All 13 Use Case Docs & Index Exist**:
   Confirm 13 `<UseCaseName>.md` files + `README.md` under `.agents/use_cases/`, and updated Section 5 in `.agents/architecture.md`.

2. **Run ArchUnit & Documentation Governance Tests**:
   ```bash
   JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o test-compile surefire:test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest
   ```
   **Expected**: `BUILD SUCCESS` with 0 failures (`ArchitectureLayerTest` 7/7 + `DocumentationGovernanceTest` all assertions passing).
