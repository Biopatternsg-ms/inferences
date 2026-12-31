# Quickstart Validation Guide: `knowledge-base-service` Rename

**Feature**: `010-knowledge-base-service-rename` | **Date**: 2026-12-30

Use this guide after implementation to verify all acceptance criteria in [spec.md](spec.md) and the contract in [contracts/knowledge-base-service-api.md](contracts/knowledge-base-service-api.md).

## Prerequisites

- **JDK 21**: Ensure `JAVA_HOME` points to Java 21 (e.g., `/usr/lib/jvm/java-21-openjdk-amd64`), required for Lombok 1.18.34 compatibility.
- **Working Directory**: `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`.

## Validation Scenarios

### 1. Zero Legacy Service Reference Check (`SC-002`, `FR-009`)

Verify that no references to the retired service identifiers remain in active source code, tests, or documentation:

```bash
grep -rn -E "pubmed-integration|PUBMED_INTEGRATION|PubmedIntegration|pubmedIntegration|/pubmed/" \
  src/ .agents/ docs/
```

**Expected Outcome**: Command produces **zero matches** (exit code `1`).

### 2. Scientific Publication Identifier Preservation Check (`SC-004`, `FR-010`)

Verify that `pubmedIds` remains intact in domain/DTO/mapper classes:

```bash
grep -rn "pubmedIds" src/main/java/
```

**Expected Outcome**: `KbEvent`, `KbEventDTO`, `PathwayEvent`, `PathwayMapper`, and `GroupedPathwayMapper` still expose and propagate `pubmedIds`.

### 3. Clean Compilation Check (`SC-003`)

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw clean compile
```

**Expected Outcome**: `BUILD SUCCESS` with zero compilation errors.

### 4. Automated Test Suite, ArchUnit & Governance Checks (`SC-001`, `SC-003`)

Run the unit test suite (including `KnowledgeBaseServiceRepositoryAdapterTest`, `ArchitectureLayerTest`, and `DocumentationGovernanceTest`):

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test -Dtest=KnowledgeBaseServiceRepositoryAdapterTest,ArchitectureLayerTest,DocumentationGovernanceTest
```

And full test suite (when local MongoDB / SWI-Prolog or CI environment is available):

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test
```

**Expected Outcome**: All tests pass with 0 failures and 0 errors.

### 5. Configuration Verification (`FR-001`, `FR-002`)

Inspect `src/main/resources/application.properties` and confirm:
- `knowledge-base-service-api/mp-rest/url=${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}`
- `quarkus.rest-client.knowledge-base-service-api.connect-timeout=5000`
- `quarkus.rest-client.knowledge-base-service-api.read-timeout=30000`
