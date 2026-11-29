# Data Model: Single-Responsibility Inference and Closing-Objects Use Cases

**Feature**: `008-single-responsibility-usecases` | **Date**: 2026-11-29

## Inbound Port Signatures

1. `CreateInference`:
   - `Inference execute(Inference inference, String userId)`
2. `GetInferenceByPipelineId`:
   - `Optional<Inference> execute(String pipelineId)`
3. `GetInferenceById`:
   - `Optional<Inference> execute(String id)`
4. `GetAllInferences`:
   - `List<Inference> execute()`
5. `SaveClosingObjects`:
   - `DynamicExecutionResult execute(SaveClosingObjectsCommand command)`
6. `GetClosingObjects`:
   - `List<String> execute(String pipelineId)`
