# Data Model: Use Case Documentation & Governance Parity

**Feature**: `007-usecase-docs-governance` | **Date**: 2026-11-29

## Standard Use Case Document Structure (`.agents/use_cases/<UseCaseName>.md`)

Every document MUST be written in English and contain:
1. **Title & Overview**: Use case name, inbound port, REST endpoint(s), and business problem/purpose.
2. **Input & Output Contracts**:
   - Inbound Port (`domain.port.in.*`) and command/query/domain return types
   - Outbound Ports (`domain.port.out.*`)
   - Application Services (`application.services.*`, if applicable)
3. **Execution Flow**: Numbered step-by-step description matching the actual implementation.
4. **Sequence Diagram**: Valid Mermaid `sequenceDiagram` block.
5. **Edge Cases, Idempotency & Validation Failures**: Null/blank guards, missing configuration handling, self-healing, or external error behavior.
