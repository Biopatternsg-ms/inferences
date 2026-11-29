# Quickstart Validation Guide: Static Pure Mappers

**Feature**: `002-static-pure-mappers`  
**Contract**: [static-mappers-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/contracts/static-mappers-contract.md)  
**Data Model**: [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/data-model.md)

## Prerequisites

- Java 21
- Maven (`mvn`)

## Validation Steps

### 1. Run Mapper, Controller, Repository Adapter, and ArchUnit Tests

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=PathwayMapperTest,GroupedPathwayMapperTest,PathwayGraphMapperTest,InferenceMapperTest,PathwayRepositoryAdapterTest,ArchitectureLayerTest
```

**Expected outcomes**:
- All mapper unit tests pass (including `null` single inputs → `null`, `null` list inputs → `List.of()`, and private constructor non-instantiability checks).
- `PathwayRepositoryAdapterTest` passes without injecting any mapper instance.
- `ArchitectureLayerTest` passes all hexagonal layer checks.

### 2. Verify Full Compilation and Test Suite

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test
```

**Expected outcomes**:
- Zero compilation errors across all main and test sources.
- Zero CDI annotations (`@ApplicationScoped`, `@Singleton`, etc.) in `src/main/java/com/biopatternsg/infrastructure/mapper/`.
