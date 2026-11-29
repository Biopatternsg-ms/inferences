# Data Model: Decompose InferPathwaysUseCase

**Feature**: `003-decompose-infer-pathways-usecase`  
**Date**: 2026-11-29

This feature introduces no new database collections or schema changes. It introduces a domain value object for Prolog-extracted event buckets returned by `PrologExecutionPort`:

## `PrologExtractedEvents` (Domain Record)

- **Package**: `com.biopatternsg.domain.model`
- **Fields**:
  - `List<String> startEvents` (`inicios.json`)
  - `List<String> endEvents` (`finales.json`)
  - `List<String> intermediateEvents` (`intermedios.json`)
  - `List<String> specialEvents` (`evento_especial.json`)
  - `List<String> specialEndEvents` (`final_especial.json`)
  - `long prologExecutionTimeMs`
- **Invariants**: Null list fields default to `List.of()` via compact constructor.
