# M/M/1 Statistical Validation

## Operating point and theoretical references

The validation exercises one stable M/M/1 operating point:

- Arrival rate: `lambda = 0.7`
- Service rate: `mu = 1.0`
- Utilization: `rho = lambda / mu = 0.7`

For a stable M/M/1 queue (`lambda < mu`), the analytical references are:

- Throughput: `X = lambda = 0.7`
- Average number in system: `L = lambda / (mu - lambda) = 7/3`
- Average queue length: `Lq = rho * L = 49/30`
- Average time in system: `W = 1 / (mu - lambda) = 10/3`
- Average waiting time: `Wq = rho * W = 7/3`

Little's Law also gives `L = lambda * W` and `Lq = lambda * Wq`.

## Experiment procedure

The JUnit validation runs 30 independent replications. Every replication uses:

- Warm-up duration: `10,000` simulation-time units
- Measurement duration: `100,000` simulation-time units
- Arrival rate: `0.7`
- Service rate: `1.0`
- A distinct seed from a fixed deterministic seed set

Each replication creates a new `MM1Simulator` and runs it with its own configuration and seed. The observations used in the statistical analysis are the 30 replication-level result metrics. Customers or events within one replication are not treated as independent statistical observations.

## Confidence intervals

For each metric, the test calculates the arithmetic mean and sample standard deviation across the 30 replications. The sample standard deviation uses denominator `n - 1`. The standard error is:

`SE = sample standard deviation / sqrt(n)`

The two-sided interval is:

`mean +/- 3.10 * SE`

The critical value `3.10` is a conservative approximation for a 99.5% two-sided Student-t interval with 29 degrees of freedom. The test checks that each of the six theoretical references—throughput, utilization, `L`, `Lq`, `W`, and `Wq`—falls inside its corresponding interval.

## Little's Law checks

For each replication, the test computes paired residuals from that replication's results:

- System residual: `average number in system - (0.7 * average time in system)`
- Queue residual: `average queue length - (0.7 * average waiting time)`

It then calculates a replication-level mean, sample standard deviation, standard error, and the same 99.5% confidence interval for each residual. Both intervals must contain zero.

## Scope and interpretation

This procedure validates statistical agreement at one stable M/M/1 operating point and checks Little's Law using paired replication results. It does not validate every possible M/M/1 configuration, unstable queues, other queueing models, or the entire production-line simulator. Passing intervals provide evidence for this operating point; they are not proof of correctness for all configurations.
