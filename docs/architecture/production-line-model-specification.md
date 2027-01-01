# Production-Line Model Specification

**Milestone:** M4-A — Production-Line Model Specification
**Status:** Design only. This document defines model behavior; it does not add simulator code.

## 1. Scope and inspected architecture

The first production-line model is a serial line with three stations, two finite intermediate
buffers, one machine per station, an unlimited raw-material source, and an unlimited
finished-goods sink. The architecture must represent an ordered list of stations and buffers,
not encode station 1, 2, and 3 as separate production implementations.

The model adds blocking after service (BAS), machine failures while processing, resumable
work, a finite pool of repair crews, and one global first-come, first-served repair queue.
Workpieces are homogeneous for routing and processing, but each has a unique identity for
accounting and cycle-time measurement.

The existing [architecture overview](./architecture-overview.md) describes the engine and
queueing models as planned or unimplemented. That status predates the current source: the
repository now contains the DES engine, random sampling, and M/M/1, M/M/c, and M/M/1/K models.
This production-line document records the current design decisions; the older overview is
not modified by this milestone.

The inspected checkout contains the `engine`, `random`, and `queueing` packages, but no
`production` package. The main branch now contains
`io.github.aerdionmus.linesim.simulation.SimulationRunner<R>`. `ProductionLineSimulator`
should implement `SimulationRunner<ProductionLineResult>` while retaining its concrete
`ProductionLineResult run()` return type. This specification does not add or recreate the
interface.

### Existing DES capabilities

The [DiscreteEventSimulation](../../linesim-core/src/main/java/io/github/aerdionmus/linesim/engine/DiscreteEventSimulation.java)
uses a priority queue ordered by event timestamp and then insertion sequence. Its
`runUntil` horizon is inclusive, it advances the clock to the horizon even if no event occurs
there, and `run()` drains all scheduled events. [SimTime](../../linesim-core/src/main/java/io/github/aerdionmus/linesim/engine/SimTime.java)
and [SimDuration](../../linesim-core/src/main/java/io/github/aerdionmus/linesim/engine/SimDuration.java)
are immutable finite nonnegative values in caller-defined time units.

The engine is sufficient for multiple station state machines, simultaneous events,
deterministic tie-breaking, repair completion events, measurement horizons, and post-window
draining. Model code must own station state, the repair queue, and buffer transfers. The DES
does not provide event cancellation, event priorities, pause/resume operations, or a
repair-resource scheduler.

These missing engine features do not prevent the specified model:

- Schedule only the next processing-related transition for a station: either failure or
  processing completion, never both.
- Store remaining processing duration in station state and schedule a new event on resumption.
- Represent crew allocation with a model-level FCFS queue.
- Perform transfers and source releases synchronously in the event callback instead of
  scheduling zero-delay transfer events.

The existing [RandomStreams](../../linesim-core/src/main/java/io/github/aerdionmus/linesim/random/RandomStreams.java)
provides separate arrival and service generators; [ExponentialSampler](../../linesim-core/src/main/java/io/github/aerdionmus/linesim/random/ExponentialSampler.java)
uses a caller-provided generator and returns a finite positive duration. Production needs
station- and process-specific streams, so it requires a production-scoped stream factory or
equivalent deterministic stream partitioning. No shared stream should be used for all
stations or stochastic processes.

The project is a Java 21 Maven multi-module parent with `linesim-core`; the core uses JUnit 5.
No production-line package or production-line verification document exists yet.

## 2. Baseline topology and capacity

```text
Unlimited raw source
        |
   Station 1
        |
    Buffer 1
        |
   Station 2
        |
    Buffer 2
        |
   Station 3
        |
Unlimited finished-goods sink
```

For `N` stations, there are `N - 1` buffers. Station and buffer configurations are ordered;
buffer `i` connects station `i` to station `i + 1`. The M4 baseline exercises three stations,
but the production logic accepts a configured ordered list rather than switching on a fixed
station number.

Each station has one machine and one processing rate `mu_i`. Each intermediate buffer has an
independent finite capacity `B_i`. A buffer slot counts only a waiting workpiece in that
buffer. A workpiece held by a machine—including a completed workpiece blocked from transfer—
does not consume a buffer slot.

Every workpiece in the line occupies exactly one machine or buffer location. The maximum
possible in-line WIP is therefore:

```text
maximum WIP = N + sum(B_i), for i = 1 .. N - 1
```

This bound includes at most one workpiece in each station machine plus all buffer slots.
Raw-source inventory and finished goods are unlimited and excluded from in-line WIP. The
initial implementation requires each buffer capacity to be at least one. Zero-capacity
buffers need a separately specified direct-handoff rule and are an open design risk.

The raw source is saturated, not a Poisson arrival process. It creates a workpiece only when
station 1 is able to begin processing it. The source has no waiting inventory and does not
release a workpiece into a separate input buffer. The finished-goods sink accepts every
completed workpiece immediately.

### Initial simulation state

At time zero, initialize all stations to `IDLE`, all buffers empty, all repair crews
available, and the raw source open. Invoke the settling procedure once. It immediately
releases the first workpiece to station 1, which begins processing it at `t = 0`. This
time-zero release is excluded from the measurement cohort, which consists only of releases
in `(t0, t1]`.

## 3. Buffer semantics and blocking after service

Buffers are FIFO queues. When station `i` finishes processing:

1. If it is the final station, move the workpiece to finished goods and count a sink
   completion.
2. Otherwise, if buffer `i` has space, transfer the completed workpiece into that buffer.
3. If buffer `i` is full, retain the completed workpiece at station `i` and set that machine
   to `BLOCKED`.

A blocked machine has finished processing, retains its workpiece, and cannot start another
one. A blocked workpiece is not rejected or lost and does not occupy an additional buffer
slot. It cannot fail while blocked because it is no longer processing.

Station `i + 1` consumes the oldest workpiece from buffer `i` when it is idle and able to
start processing. That consumption releases a buffer slot. Buffer-space release propagates
upstream immediately: after each event and each buffer removal, the line is settled
downstream-to-upstream until no station can transfer or start work.

The settling pass is deterministic:

1. Visit stations from the final station back to station 1.
2. For a `BLOCKED` station whose output now has space, transfer its retained workpiece and
   make the station idle.
3. For an idle station, take the oldest workpiece from its input buffer, if it has one. For
   station 1, release a new raw workpiece instead when the source is open.
4. Start processing immediately after assigning the workpiece.
5. Repeat the pass while any transfer, input consumption, or source release occurred.

The final station's output is an unlimited sink, so it never blocks. A transfer into a
buffer may be consumed by the downstream station on the next settling pass, all at the same
simulation timestamp. The upstream blocker can then transfer in a subsequent pass. Do not
wait for an additional scheduled event to perform this propagation: that could leave an
eligible station idle or an upstream machine blocked after space is available.

No M/M/1/K rejection semantics apply. A full intermediate buffer blocks the upstream
machine; the workpiece remains in the line.

## 4. Machine state model

Each station machine is in exactly one state:

| State | Workpiece held? | Meaning |
|---|---:|---|
| `IDLE` | No | Available for a workpiece from its input buffer, or from the raw source for station 1. |
| `PROCESSING` | Yes | Actively processing a workpiece with positive remaining processing duration. |
| `BLOCKED` | Yes | Processing is complete, but the downstream buffer is full; the completed workpiece is retained. |
| `WAITING_FOR_REPAIR` | Yes | A failure interrupted processing; the workpiece and remaining processing duration are retained while awaiting a crew. |
| `UNDER_REPAIR` | Yes | A repair crew is repairing the failed machine; processing remains paused. |

Legal transitions:

| Current state | Event or condition | Next state and action |
|---|---|---|
| `IDLE` | Input workpiece is available, or station 1 may release raw material | Assign exactly one workpiece, sample its processing duration, and enter `PROCESSING`. |
| `PROCESSING` | Processing completes and output is the sink or buffer has space | Transfer workpiece, clear the machine, enter `IDLE`, then settle the line. |
| `PROCESSING` | Processing completes while downstream buffer is full | Retain the completed workpiece and enter `BLOCKED`. |
| `PROCESSING` | Failure occurs before processing completes | Subtract elapsed processing exposure, retain the remaining duration and workpiece, and request repair. Enter `UNDER_REPAIR` if a crew is immediately available; otherwise enter `WAITING_FOR_REPAIR`. |
| `BLOCKED` | Downstream buffer space becomes available | Transfer the retained workpiece, clear the machine, enter `IDLE`, then settle the line. |
| `WAITING_FOR_REPAIR` | A crew is assigned | Enter `UNDER_REPAIR` and schedule repair completion. |
| `UNDER_REPAIR` | Repair completes | Release the crew, start the oldest queued repair if any, and resume this machine in `PROCESSING` with its retained workpiece and remaining processing duration. |

An idle station cannot hold a workpiece. The two repair states are mutually exclusive with
`PROCESSING` and `BLOCKED`. A station never starts a second workpiece while holding one.
Transient `IDLE` states during a transfer are resolved by the immediate settling procedure.

## 5. Failure and repair model

For station `i`, configure failure rate `lambda_f_i` and repair rate `mu_r_i`. A failure
duration is exponential in **operating-time exposure**: its clock advances only while the
machine is in `PROCESSING`. The clock does not advance while the machine is idle, blocked,
waiting for repair, or under repair. Failures while idle or blocked are impossible.

On the first processing start for a workpiece, sample its processing duration `P_i` once and
store it as the remaining processing duration `R_i`. On each processing start or resumption,
sample a fresh exponential failure exposure `F_i` from that station's failure stream:

- If `F_i < R_i`, schedule a failure after `F_i`. At failure, set
  `R_i := R_i - F_i`, retain the workpiece, and request repair.
- Otherwise, schedule processing completion after `R_i`. If `F_i == R_i`, processing
  completion wins: the machine ceases processing at that instant, so no failure is recorded.
  The unused failure exposure is discarded; exponential memorylessness makes a fresh draw
  for the next processing episode valid.

Thus processing work is sampled once per workpiece and is never restarted or resampled after
a failure. A repair does not consume processing work. After repair, the same workpiece resumes
with its stored remaining duration; a new failure exposure is sampled for the resumed
processing episode.

When a machine fails, append its request to one shared global FCFS repair queue. A request is
ordered by failure timestamp; failures at the same timestamp enter the queue in the DES event
insertion order in which their callbacks execute. If a crew is free, assign it immediately.
Each crew repairs one machine at a time. Sample the station's repair duration only when a crew
starts that repair; time waiting in the repair queue is not repair time.

On repair completion, release the crew and assign the oldest waiting request immediately,
before returning control to the next scheduled event. Repairs are non-preemptive. A machine
retains its workpiece throughout both `WAITING_FOR_REPAIR` and `UNDER_REPAIR`.

M4-B has no failures or repair resources. In M4-C, failure/repair behavior is enabled by
per-station failure/repair configuration. When enabled, both rates must be positive and
finite, and the global crew count must be at least one. Represent “failures disabled” by
absence of failure configuration, not a zero exponential rate. The repair crew count is
finite and shared by all stations.

## 6. Event model and deterministic ordering

Only these events need to be placed on `DiscreteEventSimulation`:

1. **Processing completion** — one scheduled completion for a processing episode when
   processing finishes before the sampled failure exposure.
2. **Machine failure** — one scheduled failure for a processing episode when failure occurs
   before processing completion.
3. **Repair completion** — one scheduled completion for each repair in progress.

There is at most one pending processing-or-failure timer for a station. The simulator
compares remaining processing duration and failure exposure, then schedules only the earlier
transition. This avoids event cancellation, which the current DES does not provide, and
prevents stale completion callbacks from completing a workpiece after it has failed.

Workpiece transfer, raw-source release, input-buffer consumption, and blocked-machine
unblocking are immediate state changes inside the current event callback's settling
procedure. A final-station completion increments sink-completion counters immediately; it
does not schedule a separate sink event. These transitions are not separate zero-delay DES
events. This keeps a single event's state changes atomic with respect to the next scheduled
callback and prevents redundant scheduler entries.

The deterministic ordering rules are:

- Scheduled callbacks run by timestamp, then DES insertion sequence.
- For a machine's exact failure/completion tie, completion wins as specified above; only that
  completion is scheduled.
- For different stations' simultaneous completions, failures, or repair completions, the
  first inserted event runs first. Its state update and full immediate line/repair-pool
  settling finish before the next event at that timestamp.
- A failure and a repair completion at the same timestamp are ordered only by DES insertion
  sequence. If repair completion executes first, the crew is released and the oldest queued
  repair is assigned before the failure callback. If failure executes first, its request
  joins the queue before the repair completion selects the next request.
- No additional event-priority mechanism is introduced.

The downstream-to-upstream settling order is an explicit within-callback policy; it does not
replace the DES ordering of distinct scheduled events. Equal-time stochastic events have
probability zero in the continuous model, but the policy makes floating-point and
deterministic test cases reproducible.

## 7. Randomness and reproducibility

All random generators are newly initialized for each complete simulation run from the
configuration's master seed. Use separate deterministic streams for every pair:

| Stream key | Samples |
|---|---|
| `(stationId, PROCESSING)` | Processing durations for workpieces started at that station |
| `(stationId, FAILURE)` | Operating-time failure exposures for that station |
| `(stationId, REPAIR)` | Repair durations for repairs at that station |

Use a production-scoped stream factory with a fixed, documented derivation/order from
`(masterSeed, stationId, processKind)`. The station identifier and process-kind key must be
stable; never share one mutable generator among stations or process kinds. Pass each
generator to the existing `ExponentialSampler`. Repair crews themselves are not stochastic
and need no random stream.

Use a per-station repair stream and draw a repair duration when repair begins. Queue delay or
another station's repair must not consume this station's repair samples. Similarly, a
station's processing or failure samples must not advance another station's stream. This
partitioning supports repeatability and more controlled comparisons across buffer/crew
allocations using the same master seed.

The current `RandomStreams` has only arrival and service channels; it does not directly
provide the required station-by-process matrix. Do not overload its two generators as a
single shared production stream. Add a production-scoped partitioning facility during
implementation if needed; no third-party dependency or DES change is required.

The same complete topology, rates, capacities, failure/repair configuration, durations, and
seed must produce identical event results and metrics. A changed configuration may naturally
consume a different number of samples within one stream, but must not perturb unrelated
station/process streams.

## 8. Measurement semantics

Let `t0` be the warm-up end, `t1` the measurement end, and `T = t1 - t0`.
Both durations use the caller-defined simulation-time unit. The combined horizon must be
representable by `SimTime`.

- Execute all events at or before `t0`; settle the line; then initialize time-weighted
  measurements from the resulting state.
- A workpiece belongs to the measurement cohort if it is released from the raw source in
  `(t0, t1]`.
- An output completion belongs to measurement throughput if it reaches the finished-goods
  sink in `(t0, t1]`, regardless of when that workpiece was released.
- Events at `t1` are included. A source release caused immediately by a `t1` event is also
  included in the cohort.
- After `runUntil(t1)` returns, close the source gate. No workpieces are released after `t1`.
- Continue all processing, transfers, failures, and repairs required by already-released
  workpieces until the line drains. This drain does not alter measurement-window metrics.
- Cohort cycle-time averages include all measurement-cohort workpieces, including those that
  reach finished goods after `t1`. They are empty only if the measurement cohort is empty.

Workpieces already in the line at `t0` contribute to WIP, buffer occupancy, station state
fractions, and any sink completions during measurement. They are not members of the
measurement cohort and do not contribute to cohort cycle-time averages. A release exactly at
`t0` is warm-up work; a release exactly at `t1` is cohort work.

The implementation should use the existing inclusive `runUntil` semantics: `runUntil(t0)`,
initialize trackers, `runUntil(t1)`, finalize interval metrics, close the source gate, then
drain with `run()`. Immediate settling for an event at a boundary completes before the
tracker is initialized/finalized.

## 9. Metrics and equations

All interval integrals are over `[t0, t1]`; event counts use `(t0, t1]`. Post-measurement
draining contributes only to cohort workpiece cycle times and final accounting.

### Flow and work in process

Let `Q_sink(t0,t1]` be the number of workpieces transferred to finished goods during the
measurement interval:

```text
throughput = Q_sink(t0,t1] / T
N_WIP(t) = workpieces held by station machines + workpieces in all buffers
average WIP = (1 / T) * integral[t0,t1] N_WIP(t) dt
```

Throughput is a sink-completion rate. It is not the raw-source release rate.

At steady state, Little's Law relates average WIP to sink throughput and mean time from raw
release to finished-goods completion:

```text
average WIP = throughput * mean cycle time
```

Use the completed-workpiece throughput, which is the effective flow through this finite
line, not a hypothetical offered input rate. A finite-window estimate is not expected to
satisfy this identity exactly when its time-weighted WIP/throughput window and cohort
cycle-time sample have different boundary populations; statistical validation should
account for that distinction.

### Station metrics

For station `i`, let `I_i,s(t)` equal one when the station is in state `s`, otherwise zero:

```text
stateFraction(i,s) = (1 / T) * integral[t0,t1] I_i,s(t) dt
```

The fractions for `IDLE`, `PROCESSING`, `BLOCKED`, `WAITING_FOR_REPAIR`, and
`UNDER_REPAIR` sum to one (up to floating-point rounding).

Report these distinct measures:

```text
productive utilization(i) = processing time(i) / T
blocked fraction(i)       = blocked time(i) / T
repair-queue downtime(i)  = waiting-for-repair time(i) / T
repair downtime(i)       = under-repair time(i) / T
availability(i)          = 1 - repair-queue downtime(i) - repair downtime(i)
```

Availability includes idle and blocked time: the machine is not failed, even though blocked
time is not productive. Do not combine productive utilization, availability, and blocked time
into one ambiguous “utilization” value.

### Buffer and repair metrics

For buffer `i` with capacity `B_i`:

```text
average occupancy(i) = (1 / T) * integral[t0,t1] bufferOccupancy_i(t) dt
full fraction(i)     = (1 / T) * integral[t0,t1] 1[occupancy_i(t) = B_i] dt
```

For `R` repair crews:

```text
repair crew utilization = (1 / (R * T))
                          * integral[t0,t1] crewsUnderRepair(t) dt
average repair queue    = (1 / T) * integral[t0,t1] waitingRepairRequests(t) dt
```

Count failures, repair starts, and repair completions by their event times in `(t0, t1]`.
These measurement-window counts are distinct from the repair-request cohort averages.
Define the measurement repair-request cohort as requests created by failures in `(t0, t1]`.
For each request, repair waiting time is the interval from failure to repair start, and
repair duration is the interval from repair start to repair completion. Calculate both
cohort means after draining so requests that start or complete after `t1` are included;
report the means as absent if the cohort is empty.

Repair crew utilization includes only crew-time overlapping `[t0, t1]`, including the
in-window portion of a repair that started before `t0` or completes after `t1`. It excludes
crew-time after `t1`, even while draining.

### Cohort cycle time

For measurement-cohort workpieces `j`, with raw-release time `a_j` and sink-completion time
`d_j`:

```text
cohort mean cycle time = mean(d_j - a_j)
```

Compute this after draining so every measurement-cohort workpiece is included. Report it as
absent when the cohort has no workpieces. Do not use drain time in interval WIP, utilization,
buffer occupancy, or throughput calculations.

## 10. Accounting invariants

Check these invariants during settling and at result construction:

1. `totalWIP = sum(workpieces held by all station machines) + sum(buffer occupancies)`.
2. `0 <= bufferOccupancy_i <= B_i` for every buffer.
3. Every released but unfinished workpiece has exactly one location: one station machine or
   one buffer. A transfer removes it from the old location as it adds it to the new location.
4. A workpiece identifier is unique and no workpiece is duplicated or lost.
5. Each station holds at most one workpiece; only `PROCESSING` consumes processing time.
6. A `BLOCKED` station retains one completed workpiece and cannot process another.
7. Each repair crew handles at most one repair; simultaneous repairs never exceed `R`.
8. Repair requests start in FCFS order, with DES insertion sequence breaking equal-time ties.
9. Raw releases equal sink completions plus current WIP:
   `releasedTotal = finishedGoodsTotal + totalWIP`.
10. After drain: source is closed, every station is `IDLE`, all buffers are empty, no repair
    request is queued, all crews are free, `totalWIP = 0`, and
    `releasedTotal = finishedGoodsTotal`.
11. Every admitted workpiece eventually reaches the sink after drain. No workpiece is
    rejected at a full buffer.
12. Throughput and time-weighted metrics are finalized before drain and cannot be changed by
    post-measurement events.

Use checked counters for workpiece IDs and event/count totals. Fail explicitly if an invariant
or representability check fails; do not return a success-shaped partial result.

## 11. Proposed Java package design

This is a responsibility map, not a class-generation request:

```text
io.github.aerdionmus.linesim.production
  ProductionLineSimulator
  config/
    ProductionLineConfig
    StationConfig
    FailureRepairConfig
  topology/
    ProductionLineTopology
    StationId
  station/
    MachineState
    StationRuntime
  buffer/
    FiniteBuffer
  workpiece/
    Workpiece
  repair/
    RepairPool
    RepairRequest
  random/
    ProductionRandomStreams
  result/
    ProductionLineResult
    StationMetrics
    BufferMetrics
    RepairMetrics
```

- `ProductionLineConfig` owns the ordered station configurations, `N - 1` buffer capacities,
  warm-up/measurement durations, seed, and (when reliability is enabled) crew count.
- `StationConfig` owns processing rate and optional failure/repair rates. Keep disabled
  reliability distinct from a zero exponential rate.
- `ProductionLineTopology` validates list lengths, station IDs, and serial adjacency. The
  runtime remains index-driven and works for the configured station count.
- `StationRuntime` owns mutable state, the optional current workpiece, remaining processing
  duration, and current processing-episode start.
- `FiniteBuffer` owns one bounded FIFO of workpieces; it does not own machine behavior.
- `Workpiece` owns its unique ID, raw-release time, and measurement-cohort membership.
- `RepairPool` owns the finite crew count, in-service assignments, and one shared FCFS queue.
- `ProductionRandomStreams` owns stable station/process generators and supplies them to
  `ExponentialSampler`.
- `ProductionLineResult` and its metric records report line-specific measures. Do not force
  them into M/M/1, M/M/c, or M/M/1/K result types.
- `ProductionLineSimulator` owns one `DiscreteEventSimulation`, all run state, measurement,
  settling, and drain. Its public API should retain a concrete `ProductionLineResult` return
  type and implement `SimulationRunner<ProductionLineResult>`.

Keep event callbacks private to the simulator/runtime initially. Add a separate `event`
package only if event payloads or handlers become independently meaningful; do not create one
class per event merely to mirror the event names in this document.

## 12. Milestone implementation plan

### M4-A — Specification and architecture

**Acceptance criteria**

- This document is reviewed and approved before production-line implementation.
- Capacity, BAS, machine states, failure exposure, crew queue, equal-time policy, measurement,
  random streams, and drain semantics are settled.
- No production-line classes or DES changes are included.

### M4-B — Baseline serial line, finite buffers, no failures

**Acceptance criteria**

- Configurable ordered station list and `N - 1` bounded FIFO buffers; tests use three
  stations.
- Per-station exponential processing streams, unique workpiece IDs, unlimited source/sink,
  and BAS blocking/unblocking work as specified.
- A saturated fast-upstream/slow-downstream scenario proves full-buffer blocking and
  upstream propagation; a downstream buffer removal immediately unblocks the correct
  upstream station.
- Deterministic tests verify FIFO transfer, capacity bounds, conservation, no duplication,
  no concurrent station processing, inclusive event ordering, repeatability, and complete
  drain.
- No failure or repair behavior is implemented in this stage.

### M4-C — Machine failures and constrained repair crews

**Acceptance criteria**

- Failures occur only during processing-time exposure; blocked, idle, and repair-wait periods
  do not advance failure clocks.
- Failure retains a workpiece and remaining work; repair resumes that same workpiece.
- Failure requests use one global FCFS queue; simultaneous requests use DES insertion order;
  no more than the configured number of repairs run concurrently.
- Deterministic tests cover immediate crew assignment, queued repairs, crew release and
  reassignment, failure before completion, completion-before-failure ties, and drain with
  failures enabled.
- Independent fixed streams are used for each station/process pair.

### M4-D — Integrated metrics and deterministic verification

**Acceptance criteria**

- Warm-up, measurement, cohort, endpoint, and drain rules in this document are implemented.
- Tests verify window-only sink throughput and time-weighted metrics, per-state fractions,
  buffer occupancy/full fractions, repair crew utilization, and cohort cycle time through
  post-window completion.
- Empty cohort optionals and final accounting invariants are tested.
- The full Maven verification passes; no statistical claim is made in this milestone.

### M5 — Statistical validation

Validate one or more stable operating points with independent fixed-seed replications and
appropriate model-level references. Specify sampling units and confidence methodology before
interpreting results. This is separate from M4 deterministic verification.

## 13. Open design risks

1. **Zero-capacity buffers:** the initial configuration requires positive capacities. A
   zero-capacity buffer needs explicit direct-handoff semantics to avoid a permanently idle
   downstream station and permanently blocked upstream station.
2. **Operating-time failure clock:** this document uses a fresh exponential exposure after a
   processing start/resumption and discards an exposure longer than the remaining operation.
   This relies on exponential memorylessness and should be confirmed as the intended
   reliability model.
3. **Exact failure/completion tie:** processing completion wins. This has probability zero
   for ideal continuous samples but is still an observable deterministic policy.
4. **Equal-time event effects:** insertion-order execution plus immediate settling is
   deterministic but can change which simultaneous station claims a newly freed buffer slot.
   Tests must lock down this policy.
5. **Random-stream versioning:** changing stream derivation or process-kind ordering changes
   seeded trajectories. Document the stream-key scheme before relying on allocation
   comparisons.
6. **Saturated source assumption:** the source releases whenever station 1 can start work.
   There is no exogenous arrival rate or raw-material shortage. A future demand-limited model
   needs a separate source process and stream.
7. **Drain completion:** drain has no arbitrary event limit. Valid positive processing and
   repair rates should eventually clear a finite line with at least one repair crew, but
   numerical representability errors must still fail explicitly.
8. **Measurement result shape:** station-level metrics grow with station count. Result
   records should use stable station IDs and immutable ordered collections rather than
   adding fixed `station1`, `station2`, `station3` fields.
9. **Documentation drift:** the existing architecture overview should be refreshed in a
   separate documentation task; this milestone intentionally creates only the requested
   production-line specification.
