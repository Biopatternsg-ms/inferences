# Data Model: Controller Cleanup, Async Error Fix, and Lambda Simplification

**Feature**: `005-controller-cleanup-lambdas` | **Date**: 2026-11-29

## Domain Model Updates

### `GroupedPathwaysPage` (`com.biopatternsg.domain.model.GroupedPathwaysPage`)

Existing fields (unchanged):
- `pipelineId`: `String`
- `totalRawPathways`: `long`
- `totalGroups`: `long`
- `availableLengths`: `List<Integer>`
- `availableStartObjects`: `List<String>`
- `availableEndObjects`: `List<String>`
- `page`: `int`
- `size`: `int`
- `groups`: `List<GroupedPathway>`

New domain behavior:
- `public boolean isEmpty()`:
  Returns `true` iff:
  - `totalRawPathways == 0`
  - AND `totalGroups == 0`
  - AND `(availableLengths == null || availableLengths.isEmpty())`
  - AND `(groups == null || groups.isEmpty())`

## Mapper Additions

### `BiologicalObjectMapper` (`com.biopatternsg.infrastructure.mapper.BiologicalObjectMapper`)

- `public final class BiologicalObjectMapper` with private constructor.
- `public static BiologicalObjectDTO modelToResponse(BiologicalObject domain)`:
  - Returns `null` if `domain == null`.
  - Maps `name()`, `synonyms()`, `biotypes()`, `meshRoles()`, `roles()` to `BiologicalObjectDTO`.
