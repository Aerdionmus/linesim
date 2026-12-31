# LineSim Architecture Overview

## 1. Purpose

LineSim is a discrete-event simulation library for investigating
resource allocation in simplified manufacturing production lines.

The architecture prioritises simulation correctness, determinism,
testability and separation of concerns.

The simulation engine must remain independent of application
frameworks and infrastructure.

## 2. Architectural Style

LineSim follows a modular architecture with a framework-independent
simulation core.

The Maven project will eventually contain four primary modules:

| Module | Responsibility | Status |
|---|---|---|
| linesim-core | Simulation engine, models, statistics and optimisation | In development |
| linesim-cli | Command-line execution and configuration | Planned |
| linesim-api | REST interface using Spring Boot | Planned |
| linesim-persistence | Persistent scenario and run storage | Planned |

Only linesim-core currently exists.

## 3. Core Module

The core module will contain the simulation and analytical functionality.

Planned package responsibilities:

### engine

Responsible for:
- Simulation clock.
- Event scheduling.
- Event queue.
- Deterministic event ordering.
- Event execution.

### model

Responsible for:
- Production stations.
- Intermediate buffers.
- Processing operations.
- Machine failure behaviour.
- Repair crews.
- Repair queues.
- Production-line configuration.

### stats

Responsible for:
- Throughput.
- Machine utilisation.
- Blocked and starved time.
- Failure and repair statistics.
- Work-in-progress.
- Warm-up removal.
- Replication results.
- Confidence intervals.

### optimise

Responsible for:
- Allocation representation.
- Resource allocation search.
- Greedy allocation.
- Exhaustive search for small cases.
- Robustness evaluation.

These packages describe planned responsibilities. Their implementations
have not yet been completed.

## 4. Dependency Boundaries

The fundamental dependency rule is:

Application infrastructure may depend on the simulation core.
The simulation core must not depend on application infrastructure.

Planned dependency relationships:

- linesim-cli -> linesim-core
- linesim-api -> linesim-core
- linesim-api -> linesim-persistence (when persistence integration is introduced)
- linesim-persistence -> linesim-core, where shared core contracts are required

The core must not depend on:

- Spring Boot.
- PostgreSQL.
- REST frameworks.
- Docker.
- JaamSim.
- Third-party simulation libraries.

This keeps the simulation engine independently reusable and testable.

## 5. Simulation Design

The intended engine uses a discrete-event simulation approach.

A simulation clock tracks simulated time.

A priority queue maintains pending events in execution order.

Events must have deterministic tie-breaking. Events with identical
simulation timestamps must not depend on unspecified PriorityQueue
ordering behaviour.

The exact event representation and scheduling API will be established
during Milestone 1.

## 6. Randomness and Reproducibility

Reproducibility is a core requirement.

The simulation will use seeded random-number streams.

Separate stochastic sources should maintain independent random streams
so that changes in one source do not unnecessarily alter the random
sequence of another.

Comparisons between resource allocations must use consistent random
streams and equivalent experimental conditions.

The same seed and configuration must produce repeatable results.

## 7. Model Behaviour

The production-line model will follow these rules:

- Machines fail only while processing.
- Interrupted processing resumes after repair.
- A completed station becomes blocked when its downstream buffer is full.
- Failed machines wait for available repair crews.
- Repair requests follow first-come, first-served ordering.
- The first station has unlimited incoming parts.
- The final station is never blocked.

Queueing-theory models will use separate arrival processes for
analytical validation.

## 8. Statistical Validation

The simulation will be validated incrementally.

Planned validation:

1. M/M/1 against analytical queueing results.
2. Little's law.
3. M/M/c against theoretical results.
4. M/M/1/K against theoretical results.
5. Production-line conservation and behavioural tests.
6. Cross-checking a representative blocking-and-breakdown case
   against JaamSim.

Experimental outputs will include replication statistics and
95% confidence intervals.

Differences between implementations must be documented rather than
hidden. A comparison may legitimately conclude that there is no
significant difference.

## 9. Application Interfaces

### CLI

The CLI will provide:
- Loading JSON line definitions.
- Scenario execution.
- Configurable simulation parameters.
- Report generation.

### REST API

The planned API will expose:

- POST /scenarios
- POST /scenarios/{id}/runs
- GET /runs/{id}

Spring Boot will remain outside the simulation core.

### Persistence

PostgreSQL will store scenario definitions and simulation run data.

Persistence implementation details will be decided when that module
is introduced.

## 10. Build and Verification

The project uses:

- Java 21.
- Maven 3.10.3 through Maven Wrapper.
- JUnit 5.

Automated tests will be introduced into GitHub Actions during
Milestone 2.

The build should remain independently executable through:

    ./mvnw clean verify

## 11. Engineering Constraints

- No third-party simulation library in the core.
- No Spring dependency in the core.
- No microservice architecture.
- No premature frontend development.
- No unverified performance claims.
- No undocumented changes to model assumptions.

## 12. Current Status

The parent Maven project and linesim-core module are established.

The Java runtime baseline test passes.

The simulation engine, queueing models, production-line model,
statistics, optimisation algorithms and application interfaces
remain unimplemented.
