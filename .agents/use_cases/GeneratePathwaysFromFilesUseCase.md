# GeneratePathwaysFromFilesUseCase

## 1. Business Problem and Purpose

`GeneratePathwaysFromFilesUseCase` triggers legacy file-based biological pathway generation using the static Prolog rules and knowledge base files packaged with the service, returning a diagnostic summary map (status, counts, timing, and output file location).

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GeneratePathwaysFromFiles`
  - `generateFromFiles()` → `Map<String, Object>`
- **Outbound Port**:
  - `com.biopatternsg.domain.port.out.PrologExecutionPort` (`generatePathwaysFromFiles()`)
- **Application Services**: None

## 3. Execution Flow

1. Receive invocation via `GeneratePathwaysFromFiles.generateFromFiles()`.
2. Delegate directly to `PrologExecutionPort.generatePathwaysFromFiles()`.
3. Return the resulting execution summary map to the caller.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GeneratePathwaysFromFilesUseCase
    participant Prolog as PrologExecutionPort

    Controller->>UC: generateFromFiles()
    UC->>Prolog: generatePathwaysFromFiles()
    Prolog-->>UC: Map<String, Object> summary
    UC-->>Controller: Map<String, Object> summary
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Prolog Binary Unavailable / Timeout**: Handled inside the `PrologExecutionPort` adapter, which returns an error summary or throws a descriptive runtime exception.
- **Idempotency**: Overwrites or regenerates output in the configured output directory per run.
