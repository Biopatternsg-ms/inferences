# Quickstart Validation Guide: Method Parameters Encapsulation

**Feature**: `004-method-parameters-encapsulation`  
**Contract**: [parameter-objects-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/contracts/parameter-objects-contract.md)  
**Data Model**: [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/data-model.md)

## Prerequisites

- Java 21
- Maven (`mvn`)
- Python 3 (for automated signature parameter-count scan)

## Validation Steps

### 1. Verify Zero Methods > 3 Parameters

Run the parameter-count scan across `domain/port`, `application`, and `infrastructure/adapters/out`.

**Expected outcome**: 0 methods with `> 3` parameters.

### 2. Run ArchUnit & Unit Tests

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,PathwayQueryAndManagementUseCasesTest,PathwayApplicationServicesTest,SaveClosingObjectsUseCaseTest,PathwayRepositoryAdapterTest,FindRolesUseCaseTest
```

**Expected outcome**: All ArchUnit checks and unit tests pass with zero regressions.
