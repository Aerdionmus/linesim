# M/M/1/K Statistical Validation

## Purpose and scope

This experiment compares finite-horizon M/M/1/K simulation results with the existing
stationary analytical model at one fixed operating point. It also checks paired Little's Law
residuals. It is statistical evidence for this configuration, not a proof of correctness for
all queue capacities, rates, seeds, or manufacturing models.

## Model configuration

| Parameter | Value |
| --- | ---: |
| Arrival rate, `lambda` | `2.0` per simulation-time unit |
| Service rate, `mu` | `1.0` per simulation-time unit |
| System capacity, `K` | `3` customers, including the customer in service |
| Warm-up duration | `10,000` simulation-time units |
| Measurement duration | `100,000` simulation-time units |
| Independent replications | `30` |

Each replication creates a new `MM1KConfig` and `MM1KSimulator`. Seeds are the fixed base
`0x4D4D_314B_0000L` plus replication index `0` through `29`; all 30 seeds are distinct.
No random generators or simulator instances are reused between replications.

## Analytical reference values

The test obtains the targets from
`MM1KTheory.calculate(2.0, 1.0, 3)` and first checks them against the canonical values below.
The stationary probabilities are `P0 = 1/15`, `P1 = 2/15`, `P2 = 4/15`, and `P3 = 8/15`.

| Metric | Theoretical reference |
| --- | ---: |
| Blocking probability, `Pblock = P3` | `8/15 = 0.5333333333` |
| Effective throughput, `X = lambda * (1 - Pblock)` | `14/15 = 0.9333333333` |
| Server utilization, `U` | `14/15 = 0.9333333333` |
| Average number in system, `L` | `34/15 = 2.2666666667` |
| Average queue length, `Lq` | `4/3 = 1.3333333333` |
| Average time in system, `W` | `17/7 = 2.4285714286` |
| Average waiting time, `Wq` | `10/7 = 1.4285714286` |

The blocking-probability comparison uses `P3` because Poisson arrivals see time-average state
probabilities (PASTA). Throughput is the effective admitted flow rate, not the offered
arrival rate `lambda`: blocked arrivals leave without entering the system.

## Statistical methodology

The 30 independent replications are the statistical units; customers and events within a
replication are not treated as independent observations. Each metric's arithmetic mean and
sample standard deviation use the replication-level observations, with denominator `n - 1`.
The standard error is `sample SD / sqrt(n)`.

Each two-sided interval is `mean +/- 3.10 * SE`. This follows the existing M/M/1 and M/M/c
validation convention: `3.10` is a conservative approximation for a 99.5% two-sided
Student-t interval with 29 degrees of freedom. Across nine checks, the Bonferroni bound on
the family-wise error rate is `9 * 0.005 = 0.045`, giving at least 95% family-wise coverage.
Each theoretical target must fall inside its interval. All metrics are collected per
replication, and missing optional metrics fail with a replication-specific diagnostic.

## Results

The table reports the measured output from `MM1KStatisticalValidationTest`. Targets are
analytical references; means, SDs, SEs, and intervals are empirical simulation summaries.
All intervals use the methodology above.

| Metric | Analytical target | Replication mean | Sample SD | SE | 99.5% confidence interval | Result |
| --- | ---: | ---: | ---: | ---: | ---: | :---: |
| Blocking probability | 0.5333333333 | 0.5330415307 | 0.0016797089 | 0.0003066715 | [0.5320908491, 0.5339922123] | PASS |
| Effective throughput | 0.9333333333 | 0.9332720000 | 0.0023209799 | 0.0004237510 | [0.9319583719, 0.9345856281] | PASS |
| Server utilization | 0.9333333333 | 0.9332324913 | 0.0009840014 | 0.0001796533 | [0.9326755662, 0.9337894164] | PASS |
| Average number in system (`L`) | 2.2666666667 | 2.2654931331 | 0.0048694791 | 0.0008890412 | [2.2627371054, 2.2682491607] | PASS |
| Average queue length (`Lq`) | 1.3333333333 | 1.3322606418 | 0.0040159787 | 0.0007332140 | [1.3299876783, 1.3345336053] | PASS |
| Average waiting time (`Wq`) | 1.4285714286 | 1.4275297410 | 0.0070086476 | 0.0012795981 | [1.4235629868, 1.4314964952] | PASS |
| Average time in system (`W`) | 2.4285714286 | 2.4274955912 | 0.0100565450 | 0.0018360655 | [2.4218037881, 2.4331873943] | PASS |

## Little's Law residuals

For each replication, the residuals use paired measurements from that run and its measured
effective throughput:

- System: `averageNumberInSystem - throughput * averageTimeInSystem`.
- Queue: `averageQueueLength - throughput * averageWaitingTime`.

Little's Law uses effective throughput because only admitted customers flow through the
finite-capacity queue; blocked offers do not enter the system. Each residual's mean, sample
SD, SE, and confidence interval are computed across the 30 replication-level residuals.
Both intervals contain zero.

| Residual | Target | Replication mean | Sample SD | SE | 99.5% confidence interval | Result |
| --- | ---: | ---: | ---: | ---: | ---: | :---: |
| System residual | 0.0000000000 | -0.0000000225 | 0.0000388023 | 0.0000070843 | [-0.0000219838, 0.0000219389] | PASS |
| Queue residual | 0.0000000000 | 0.0000007614 | 0.0000235006 | 0.0000042906 | [-0.0000125395, 0.0000140623] | PASS |

## Interpretation

All seven theoretical targets lie inside their respective confidence intervals, and both
paired Little's Law residual intervals contain zero. Thus, all nine pre-specified checks pass
for the 30-replication experiment.

## Limitations

This validates one finite-capacity M/M/1/K operating point (`lambda = 2.0`, `mu = 1.0`,
`K = 3`) using one fixed seed set and specified warm-up and measurement durations. It does
not establish agreement for every possible combination of arrival rate, service rate,
capacity, or simulation horizon. Statistical interval agreement is evidence for this
experiment, not a universal correctness guarantee.
