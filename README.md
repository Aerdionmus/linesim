# LineSim

### Java Production-Line Simulator with Robust Resource Allocation

LineSim is a Java-based discrete-event simulation project for modelling
simplified manufacturing production lines with finite buffers, machine
failures, limited repair resources and competing resource allocations.

The project aims to investigate two engineering questions:

1. Where should additional buffer capacity and repair crews be allocated
   to maximise production throughput?
2. Does the optimal allocation remain effective when the assumed failure
   and repair characteristics are inaccurate?

This is an engineering portfolio project focused on simulation correctness,
software architecture, quantitative validation and reproducible experiments.
It does not claim research novelty.

## Objectives

- Develop a reusable discrete-event simulation engine.
- Validate queueing models against analytical results.
- Model finite-buffer production lines with blocking.
- Model machine failures, repairs and repair-resource contention.
- Measure throughput, utilisation, WIP and time-based statistics.
- Compare alternative resource allocations.
- Evaluate allocation robustness under uncertain assumptions.
- Cross-check a representative model against JaamSim.

## Technology Stack

| Component | Technology |
|---|---|
| Language | Java 21 |
| Build | Maven |
| Testing | JUnit 5 |
| API | Spring Boot (planned) |
| Database | PostgreSQL (planned) |
| Containerisation | Docker (planned) |
| CI/CD | GitHub Actions (planned) |
| Container Registry | GitHub Container Registry (planned) |
| Simulation comparison | JaamSim |

The simulation engine will use plain Java and will not depend on
Spring Boot or an external simulation library.

## Architecture

The project uses a Maven multi-module architecture.

Current module:

- `linesim-core`: Framework-independent simulation library.

Planned modules:

- `linesim-cli`: Command-line simulation runner.
- `linesim-api`: REST interface.
- `linesim-persistence`: Database integration.

The core engine will contain the simulation engine, production-line
models, statistics and optimisation functionality.

Outer application modules will consume the core rather than introducing
framework dependencies into it.

See [Architecture Overview](docs/architecture/architecture-overview.md).

## Model Scope

### Included

- Serial production lines.
- Finite intermediate buffers.
- Random processing times.
- Machine failures during processing.
- Interrupted processing resumed after repair.
- Limited repair crews.
- First-come, first-served repair queue.
- Buffer and repair-resource allocation.
- Sensitivity and robustness analysis.

### Excluded

- Real-world company production data.
- Machine learning.
- 3D simulation.
- Manufacturing execution systems.
- Microservices.
- Kubernetes.
- Frontend dashboards.

## Model Assumptions

The intended production-line model follows these rules:

- A station completing processing while its downstream buffer is full
  becomes blocked.
- Machines fail only while processing.
- Interrupted processing resumes after repair.
- Failed machines wait for an available repair crew.
- Repair requests are handled first-come, first-served.
- The first station has an unlimited supply of parts.
- The final station is never blocked.
- Seeded simulation runs must be repeatable.
- Independent random streams are maintained for separate stochastic sources.
- Allocation comparisons use consistent random streams.

Queueing-theory validation models use their own arrival processes.

## Build Requirements

- JDK 21 or newer.
- Maven Wrapper (included in the repository).

Verify the Java runtime:

```bash
java -version.
