# Contracts: Constructor Injection & Explicit `toString()`

**Feature**: `006-constructor-injection-tostring` | **Date**: 2026-11-29

## Adapter Construction Contract

- Every class in `com.biopatternsg.infrastructure.adapters.out` MUST have zero field-level `@Inject`, `@RestClient`, or `@ConfigProperty` annotations.
- Every injected dependency in outbound adapters MUST be `private final` and assigned in an `@Inject` constructor.

## Model & DTO `toString()` Contract

- Every class in `com.biopatternsg.domain.model` and `com.biopatternsg.infrastructure.dtos` MUST declare an explicit `toString()` (via Java `record`, `@ToString`, or `@Data`), returning `<SimpleClassName>(...)` or `<SimpleClassName>[...]` rather than `Object.toString()` (`@<hex>`).
