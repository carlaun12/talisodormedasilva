# Technical Governance

## Reversibility principle

Prefer the option that satisfies known requirements while preserving future choice.

When two options satisfy the same requirements, prefer the one with:

- fewer operational dependencies;
- lower migration cost;
- lower coupling;
- clearer failure modes;
- easier local development;
- easier testing;
- less vendor lock-in;
- smaller security surface.

This is not a prohibition on managed services or specialized infrastructure. It is a requirement to justify their cost with concrete benefits.

## Dependency governance

Dependencies must have a defined purpose.

Before introducing a runtime dependency, assess:

- whether the capability is already available in the chosen platform;
- maintenance activity and support horizon;
- license compatibility;
- known security posture;
- transitive dependency cost;
- lock-in and replacement cost;
- runtime/performance impact.

Business logic must not be coupled directly to vendor SDK models where an application-owned abstraction is feasible.

## API governance

Externally visible or cross-module APIs require:

- explicit request/response contracts;
- stable identifiers;
- documented validation behavior;
- documented error semantics;
- authentication and authorization expectations;
- idempotency semantics for retryable writes;
- compatibility policy.

Breaking changes must not be introduced accidentally through implementation details.

## Reliability governance

Reliability requirements should be stated quantitatively once product expectations exist.

Until then:

- no unbounded retries;
- no infinite waits;
- external calls require timeouts;
- background processing requires failure visibility;
- durable writes require explicit failure handling;
- state recovery must be designed before production use;
- single points of failure must be known, even if initially accepted.
