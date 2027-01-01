# M/M/1/K Analytical Theory

## Model and capacity convention

The M/M/1/K model has Poisson arrivals at rate `lambda`, exponential service at rate `mu`, one server, and one shared FIFO waiting queue. The finite system capacity `K` includes the customer in service, so at most `K - 1` customers can wait. An arrival finding `K` customers in the system is blocked and leaves without retrying.

Unlike the infinite-capacity M/M/1 model, this finite-capacity birth-death process has a stationary distribution for all positive finite arrival and service rates, including overloaded cases.

## Stationary probabilities and metrics

Let `rho = lambda / mu`. For `rho != 1`, the state probabilities for `n = 0, ..., K` are:

`P0 = (1 - rho) / (1 - rho^(K + 1))`

`Pn = P0 * rho^n`

For `rho = 1`, each of the `K + 1` states has probability `1 / (K + 1)`.

Poisson arrivals see the time-average state distribution (PASTA), so the blocking probability is `Pblock = PK`. The effective admitted throughput is:

`X = lambda * (1 - Pblock)`

Server utilization is `U = 1 - P0`. The average population is `L = sum(n * Pn)` over the system states, and average queue length is `Lq = L - U`. Little's Law uses admitted throughput, not the offered rate:

`W = L / X`

`Wq = Lq / X`

For `rho = 1`, `L = K / 2`.

## Numerical method

The implementation does not iterate over system states, so analytical work is constant-time in `K`; `K = Integer.MAX_VALUE` does not cause a capacity-proportional calculation.

- It computes `log(rho)` with `log1p((lambda - mu) / mu)` when the rates are close, and uses a difference of logarithms when the rate ratio could overflow or underflow.
- It handles `rho == 1` separately. For `rho < 1`, geometric denominators use `expm1(log(rho))`. For `rho > 1`, empty-state probability is evaluated in reciprocal/logarithmic form to avoid powers of an overloaded ratio.
- The average-population formula is the derivative of the finite geometric-series partition function. Near one, the implementation uses its Bernoulli-series expansion in `y = (K + 1) * log(rho)`, avoiding subtraction of large, nearly equal terms.
- For strongly underloaded systems, the queue mean uses an algebraically reduced geometric-sum expression in logarithmic form. This avoids losing a small queue mean when subtracting utilization from a nearly equal system mean.
- In the overloaded case, throughput is evaluated using the equivalent stationary identity `mu * U` rather than subtracting a blocking probability rounded close to one from one. In the underloaded case it uses `lambda * (1 - Pblock)`.
- Probability and population boundary clamps are restricted to small floating-point round-off; non-finite or materially out-of-range calculations are rejected.

## Scope

These equations validate the stationary analytical M/M/1/K model and its numerical calculations. They do not implement or validate a finite-horizon M/M/1/K simulator, and they do not establish correctness for other queueing models.
