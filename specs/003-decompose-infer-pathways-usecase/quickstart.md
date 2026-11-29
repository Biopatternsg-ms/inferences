# Quickstart Validation Guide: Decompose InferPathwaysUseCase

**Feature**: `003-decompose-infer-pathways-usecase`  
**Contract**: [decomposed-pathway-ports.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/contracts/decomposed-pathway-ports.md)  
**Data Model**: [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/data-model.md)

## Prerequisites

- Java 21
- Maven (`mvn`)

## Validation Steps

### 1. Verify Zero Infrastructure/Jackson Leaks in Application Layer

```bash
grep -rn "com\.fasterxml\.jackson\|java\.nio\.file\|BufferedReader\|ProcessBuilder" src/main/java/com/biopatternsg/application/
```

**Expected outcome**: Zero matches.

### 2. Run ArchUnit & Unit Tests

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,PathwayGroupingServiceImplTest,PathwayGraphConsolidationServiceImplTest,GetPathwaysUseCaseTest,GetGroupedPathwaysUseCaseTest,SetGroupedPathwayFavoriteUseCaseTest,GetPathwayGraphUseCaseTest,DeletePathwaysUseCaseTest,SaveClosingObjectsUseCaseTest
```

**Expected outcome**: All ArchUnit layer/naming checks and unit tests pass.

### 3. Verify Full Compilation

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile
```
