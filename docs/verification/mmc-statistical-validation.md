# M/M/c Statistical Validation

## Model assumptions and operating point

The test validates one stable M/M/3 operating point with:

- Poisson arrivals at rate `lambda = 2.0` per simulation-time unit.
- Three identical servers, each with independent exponential service times at rate `mu = 1.0` per simulation-time unit.
- One shared unlimited FIFO waiting queue.
- Offered traffic `a = lambda / mu = 2.0`.
- Per-server utilization `rho = lambda / (c * mu) = 2/3`.

The stationary stability condition holds because `lambda < c * mu` (`2.0 < 3.0`).

## Erlang C theoretical references

The test obtains reference metrics from the production `MMcTheory.calculate(2.0, 1.0, 3)` API. The expected values are:

| Metric | Reference |
| --- | ---: |
| Utilization | `2/3` |
| Probability of waiting | `4/9` |
| Throughput | `2` |
| Average number in system (`L`) | `26/9` |
| Average queue length (`Lq`) | `8/9` |
| Average time in system (`W`) | `13/9` |
| Average waiting time (`Wq`) | `4/9` |

These values follow the Erlang C model for a stable M/M/3 queue and Little's Law: `L = lambda * W` and `Lq = lambda * Wq`.

## Replication procedure

The JUnit validation runs 30 independent replications. Each uses:

- Warm-up duration: `10,000` simulation-time units.
- Measurement duration: `100,000` simulation-time units.
- Arrival rate `2.0`, service rate `1.0`, and server count `3`.
- A fresh configuration and simulator instance.
- A distinct deterministic seed formed as a fixed base seed plus the replication index.

The statistical observations are the 30 replication-level metrics. Customers and events within a replication are not treated as independent observations, and customer results are not pooled across replications.

## Confidence intervals

For each metric, the test calculates the arithmetic mean and sample standard deviation over the replications, using denominator `n - 1`. It computes:

`SE = sample standard deviation / sqrt(n)`

and the two-sided interval:

`mean +/- 3.10 * SE`

The critical value `3.10` is a conservative approximation for a 99.5% two-sided Student-t interval with 29 degrees of freedom. The seven theory checks compare the theoretical references for throughput, utilization, `L`, `Lq`, `W`, `Wq`, and probability of waiting to their respective replication-level intervals. The test prints each mean, sample standard deviation, standard error, interval, and target to Maven test output.

Customer-average times and probability of waiting must be present in every replication; missing values fail with a replication-specific diagnostic. The finite-sample probability-of-waiting estimate is the proportion of measurement-cohort arrivals recorded as having waited.

## Little's Law checks

For each replication, paired metrics from that same run are used to calculate:

- System residual: `average number in system - (2.0 * average time in system)`.
- Queue residual: `average queue length - (2.0 * average waiting time)`.

For each residual, the test calculates the mean, sample standard deviation, standard error, and the same 99.5% confidence interval across the 30 replications. Both intervals must contain zero.

## Scope and limitations

This procedure validates statistical agreement and paired Little's Law residuals at one stable M/M/3 operating point. It does not prove correctness for every server count, arrival rate, service rate, or queueing configuration, nor does it validate the entire production-line simulator. Confidence-interval agreement is evidence for this experiment, not a proof of universal correctness.

The document describes the test procedure and theoretical references only; it does not assert measured results.
