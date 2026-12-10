# Question engine benchmark: decision_tree vs rl

Plots by situation: `plots/` (first pick, outcomes, paired differences, questions / latency / cost, first pick by certainty).

200 scenarios on 2 menus, 1200 sessions (decision_tree 600, rl 600), 0 sessions played by people.

## 0. Criteria

- P1 first-pick acceptance >= 50%; P2 first pick (exact) at least 15 points above the no-question and the random baselines, the 95% interval's lower bound (in brackets) above 0; P3 median questions before the first proposal <= 8; P4 sessions ending on a wanted menu >= 70%: each in in_menu, multiple, close_alternative. P5 engine time per step p95 <= 1000 ms, in every situation.
- A situation passes for an engine when every criterion applied to it passes. Fixed before the run (PLAN.md); not_in_menu is reported in the other sections, not judged.
- Validity: every planned scenario x engine x repeat played once: 1200 of 1200, 0 extra (ok); engine errors: 0 (ok); simulated-user errors (at most 1%): 0.0% (ok). The run is valid.
- Default engine: rl's first pick is significantly below decision_tree's (95% interval of the difference below 0) in 2 of 3 judged situations (in_menu, close_alternative), and significantly above in 0. Rule: switch when it is below in 2 or more. Recommendation: make decision_tree the default.

**Pass criteria per situation and engine** (`0_criteria/criteria.csv`)

| situation | engine | P1 first pick | P2 points over no question / random [CI low] | P3 median questions to first proposal | P4 success | P5 step p95 (ms) | verdict |
|---|---|---|---|---|---|---|---|
| in_menu | decision_tree | 36.0% (FAIL) | +14.7 [+6.0] / +14.5 [+5.8] (FAIL) | 11.0 (FAIL) | 28.7% (FAIL) | 34.7 (pass) | FAIL |
| in_menu | rl | 17.3% (FAIL) | +8.0 [+2.7] / +7.8 [+2.5] (FAIL) | 7.000 (pass) | 20.7% (FAIL) | 227.1 (pass) | FAIL |
| multiple | decision_tree | 14.7% (FAIL) | +0.7 [-5.3] / +2.2 [-0.5] (FAIL) | 9.000 (FAIL) | 18.7% (FAIL) | 34.7 (pass) | FAIL |
| multiple | rl | 10.0% (FAIL) | +2.0 [+0.0] / +1.5 [-0.5] (FAIL) | 6.000 (pass) | 8.7% (FAIL) | 227.1 (pass) | FAIL |
| not_in_menu | decision_tree | - | - | - | - | 34.9 (pass) | pass |
| not_in_menu | rl | - | - | - | - | 228.4 (pass) | pass |
| close_alternative | decision_tree | 12.0% (FAIL) | +12.0 [+5.3] / +11.8 [+5.1] (FAIL) | 10.0 (FAIL) | 53.3% (FAIL) | 33.6 (pass) | FAIL |
| close_alternative | rl | 2.7% (FAIL) | +2.7 [+0.7] / +2.5 [+0.5] (FAIL) | 7.000 (pass) | 30.0% (FAIL) | 241.9 (pass) | FAIL |

## 1. Main metrics

- questions / session: over every session; questions to accept: over accepted sessions.
- first pick: the user accepted the first proposal (a wanted menu or a kind of it, or the simulated user would take it). first pick (exact): the first proposal was a wanted menu or a kind of it by the name rule alone (not defined when the wanted menu is not served). The gap is what the simulated user took in place of the named dish.
- Latency: engine time per session (the user's time is not counted). Cost: what OpenRouter charged the LLM engine per session.
- Goal: first pick >= 50% (and 15% above the baselines, section 2).

**Per situation** (`1_main_metrics/main.csv`)

| situation | engine | sessions | questions / session | questions to accept | first pick | first pick (exact) | latency p50 (ms) | latency p95 (ms) | cost / session | first pick >= 50% |
|---|---|---|---|---|---|---|---|---|---|---|
| in_menu | decision_tree | 150 | 16.6 | 13.0 | 36.0% | 14.7% | 218.1 | 408.1 | $0.00000 | no |
| in_menu | rl | 150 | 11.4 | 9.540 | 17.3% | 8.0% | 3,266.3 | 3,946.1 | $0.00000 | no |
| multiple | decision_tree | 150 | 15.7 | 13.0 | 14.7% | 2.7% | 261.2 | 408.2 | $0.00000 | no |
| multiple | rl | 150 | 10.9 | 8.977 | 10.0% | 2.0% | 3,222.0 | 3,919.6 | $0.00000 | no |
| not_in_menu | decision_tree | 150 | 16.1 | 13.4 | 27.3% | - | 229.6 | 381.9 | $0.00000 | no |
| not_in_menu | rl | 150 | 10.3 | 7.931 | 24.0% | - | 2,856.8 | 3,926.1 | $0.00000 | no |
| close_alternative | decision_tree | 150 | 17.1 | 14.2 | 12.0% | 12.0% | 203.1 | 359.5 | $0.00000 | no |
| close_alternative | rl | 150 | 11.9 | 10.5 | 2.7% | 2.7% | 3,509.4 | 4,359.2 | $0.00000 | no |

## 2. Baselines

- First pick (exact) against three baselines in each situation whose wanted menu is served: a baseline is judged by the name rule only, so the engines are too.
- no question: the same engine's "recommend now" before any question; random dish: the chance that a dish picked at random is accepted; and the other engine.
- Each scenario counts once (each engine's repeats averaged). The goal is +15 points or +15% relative; both are shown.

**First pick vs baselines** (`2_baselines/baselines.csv`)

| situation | engine | baseline | scenarios | first pick (exact) | baseline | diff (points) | 95% CI | relative | +15 points | +15% |
|---|---|---|---|---|---|---|---|---|---|---|
| in_menu | decision_tree | no question | 50 | 14.7% | 0.0% | +14.7 | [+6.0, +24.7] | - | no | no |
| in_menu | decision_tree | random dish | 50 | 14.7% | 0.2% | +14.5 | [+5.8, +24.5] | +7421% | no | yes |
| in_menu | decision_tree | rl | 50 | 14.7% | 8.0% | +6.7 | [-1.3, +15.3] | +83% | no | yes |
| in_menu | rl | no question | 50 | 8.0% | 0.0% | +8.0 | [+2.7, +14.7] | - | no | no |
| in_menu | rl | random dish | 50 | 8.0% | 0.2% | +7.8 | [+2.5, +14.5] | +4003% | no | yes |
| in_menu | rl | decision_tree | 50 | 8.0% | 14.7% | -6.7 | [-15.3, +1.3] | -45% | no | no |
| multiple | decision_tree | no question | 50 | 2.7% | 2.0% | +0.7 | [-5.3, +6.7] | +33% | no | yes |
| multiple | decision_tree | random dish | 50 | 2.7% | 0.5% | +2.2 | [-0.5, +6.8] | +429% | no | yes |
| multiple | decision_tree | rl | 50 | 2.7% | 2.0% | +0.7 | [-3.3, +6.0] | +33% | no | yes |
| multiple | rl | no question | 50 | 2.0% | 0.0% | +2.0 | [+0.0, +4.7] | - | no | no |
| multiple | rl | random dish | 50 | 2.0% | 0.5% | +1.5 | [-0.5, +4.1] | +297% | no | yes |
| multiple | rl | decision_tree | 50 | 2.0% | 2.7% | -0.7 | [-6.0, +3.3] | -25% | no | no |
| close_alternative | decision_tree | no question | 50 | 12.0% | 0.0% | +12.0 | [+5.3, +19.3] | - | no | no |
| close_alternative | decision_tree | random dish | 50 | 12.0% | 0.2% | +11.8 | [+5.1, +19.1] | +6048% | no | yes |
| close_alternative | decision_tree | rl | 50 | 12.0% | 2.7% | +9.3 | [+2.7, +16.7] | +350% | no | yes |
| close_alternative | rl | no question | 50 | 2.7% | 0.0% | +2.7 | [+0.7, +5.3] | - | no | no |
| close_alternative | rl | random dish | 50 | 2.7% | 0.2% | +2.5 | [+0.5, +5.1] | +1266% | no | yes |
| close_alternative | rl | decision_tree | 50 | 2.7% | 12.0% | -9.3 | [-16.7, -2.7] | -78% | no | no |

## 3. Situations

- success: the final menu is a wanted menu or a kind of it (not defined when the wanted menu is not served; see similarity and section 8). close_alternative: only the wanted menu counts, not its close alternative.
- similarity: 1 - mean feature difference to the closest wanted menu; regret: how much closer the best candidate was; rank: share of candidates farther away (1 = closest).
- Certainty blurs 0% (high), 15% (medium) or 30% (low) of the answers, the same way for both engines.

**By situation** (`3_situations/situations.csv`)

| situation | engine | sessions | success | first pick | interactions | gave up | similarity | regret | rank |
|---|---|---|---|---|---|---|---|---|---|
| in_menu | decision_tree | 150 | 28.7% | 36.0% | 19.7 | 40.7% | 0.971 | 0.029 | 0.990 |
| in_menu | rl | 150 | 20.7% | 17.3% | 15.3 | 58.0% | 0.970 | 0.030 | 0.990 |
| multiple | decision_tree | 150 | 18.7% | 14.7% | 19.6 | 58.0% | 0.964 | 0.036 | 0.977 |
| multiple | rl | 150 | 8.7% | 10.0% | 15.2 | 70.7% | 0.944 | 0.056 | 0.941 |
| not_in_menu | decision_tree | 150 | - | 27.3% | 19.5 | 46.7% | 0.905 | 0.036 | 0.948 |
| not_in_menu | rl | 150 | - | 24.0% | 13.8 | 52.0% | 0.892 | 0.043 | 0.921 |
| close_alternative | decision_tree | 150 | 53.3% | 12.0% | 20.8 | 46.7% | 1.000 | 0.000 | 1.000 |
| close_alternative | rl | 150 | 30.0% | 2.7% | 16.4 | 70.0% | 1.000 | 0.000 | 1.000 |

**By situation and user certainty** (`3_situations/situations_by_certainty.csv`)

| situation | certainty | engine | sessions | success | first pick | interactions | gave up | similarity | regret | rank |
|---|---|---|---|---|---|---|---|---|---|---|
| in_menu | high | decision_tree | 51 | 52.9% | 70.6% | 13.6 | 5.9% | 0.973 | 0.027 | 0.990 |
| in_menu | high | rl | 51 | 33.3% | 39.2% | 12.4 | 39.2% | 0.968 | 0.032 | 0.988 |
| in_menu | medium | decision_tree | 51 | 23.5% | 25.5% | 20.6 | 47.1% | 0.982 | 0.018 | 0.996 |
| in_menu | medium | rl | 51 | 23.5% | 7.8% | 16.8 | 54.9% | 0.979 | 0.021 | 0.991 |
| in_menu | low | decision_tree | 48 | 8.3% | 10.4% | 25.2 | 70.8% | 0.947 | 0.053 | 0.982 |
| in_menu | low | rl | 48 | 4.2% | 4.2% | 16.9 | 81.2% | 0.958 | 0.042 | 0.995 |
| multiple | high | decision_tree | 51 | 17.6% | 17.6% | 18.6 | 52.9% | 0.961 | 0.039 | 0.973 |
| multiple | high | rl | 51 | 3.9% | 9.8% | 15.6 | 72.5% | 0.931 | 0.069 | 0.938 |
| multiple | medium | decision_tree | 51 | 29.4% | 15.7% | 19.0 | 51.0% | 0.968 | 0.032 | 0.980 |
| multiple | medium | rl | 51 | 11.8% | 9.8% | 14.8 | 68.6% | 0.952 | 0.048 | 0.959 |
| multiple | low | decision_tree | 48 | 8.3% | 10.4% | 21.3 | 70.8% | 0.961 | 0.039 | 0.979 |
| multiple | low | rl | 48 | 10.4% | 10.4% | 15.4 | 70.8% | 0.947 | 0.053 | 0.923 |
| not_in_menu | high | decision_tree | 51 | - | 47.1% | 14.6 | 29.4% | 0.914 | 0.028 | 0.979 |
| not_in_menu | high | rl | 51 | - | 37.3% | 12.6 | 33.3% | 0.904 | 0.037 | 0.955 |
| not_in_menu | medium | decision_tree | 51 | - | 19.6% | 19.9 | 41.2% | 0.889 | 0.052 | 0.898 |
| not_in_menu | medium | rl | 51 | - | 23.5% | 13.9 | 51.0% | 0.878 | 0.056 | 0.882 |
| not_in_menu | low | decision_tree | 48 | - | 14.6% | 24.1 | 70.8% | 0.916 | 0.022 | 0.975 |
| not_in_menu | low | rl | 48 | - | 10.4% | 15.0 | 72.9% | 0.891 | 0.037 | 0.909 |
| close_alternative | high | decision_tree | 51 | 76.5% | 11.8% | 14.8 | 23.5% | 1.000 | 0.000 | 1.000 |
| close_alternative | high | rl | 51 | 49.0% | 2.0% | 15.0 | 51.0% | 1.000 | 0.000 | 1.000 |
| close_alternative | medium | decision_tree | 51 | 43.1% | 17.6% | 22.5 | 56.9% | 1.000 | 0.000 | 1.000 |
| close_alternative | medium | rl | 51 | 27.5% | 0.0% | 16.9 | 72.5% | 1.000 | 0.000 | 1.000 |
| close_alternative | low | decision_tree | 48 | 39.6% | 6.2% | 25.5 | 60.4% | 1.000 | 0.000 | 1.000 |
| close_alternative | low | rl | 48 | 12.5% | 6.2% | 17.3 | 87.5% | 1.000 | 0.000 | 1.000 |

## 4. Paired tests

- rl - decision_tree per scenario, each engine's mean over its repeats; positive = rl is higher. 95% bootstrap interval; McNemar p for yes/no metrics, Wilcoxon signed-rank p for the others.

**Paired comparison** (`4_paired_tests/paired.csv`)

| situation | metric | pairs | decision_tree | rl | diff | 95% CI | Wilcoxon p | McNemar p |
|---|---|---|---|---|---|---|---|---|
| in_menu | first_guess_accepted | 50 | 0.360 | 0.173 | -0.187 | [-0.300, -0.087] | - | 0.021 |
| in_menu | first_guess_exact | 50 | 0.147 | 0.080 | -0.067 | [-0.153, 0.013] | - | 0.453 |
| in_menu | questions | 50 | 16.6 | 11.4 | -5.287 | [-6.807, -3.813] | 0.000 | - |
| in_menu | engine_ms | 50 | 235.7 | 3,056.5 | 2,820.7 | [2,645.1, 2,997.7] | 0.000 | - |
| in_menu | cost_usd | 50 | 0.000 | 0.000 | 0.000 | [0.000, 0.000] | - | - |
| in_menu | success | 50 | 0.287 | 0.207 | -0.080 | [-0.187, 0.020] | - | 0.508 |
| in_menu | interactions | 50 | 19.7 | 15.3 | -4.380 | [-6.120, -2.627] | 0.000 | - |
| in_menu | similarity | 26 | 0.968 | 0.968 | -0.000 | [-0.010, 0.009] | 0.730 | - |
| multiple | first_guess_accepted | 50 | 0.147 | 0.100 | -0.047 | [-0.133, 0.040] | - | 1.000 |
| multiple | first_guess_exact | 50 | 0.027 | 0.020 | -0.007 | [-0.060, 0.033] | - | 1.000 |
| multiple | questions | 50 | 15.7 | 10.9 | -4.780 | [-5.700, -3.820] | 0.000 | - |
| multiple | engine_ms | 50 | 260.2 | 3,067.7 | 2,807.5 | [2,644.3, 2,959.4] | 0.000 | - |
| multiple | cost_usd | 50 | 0.000 | 0.000 | 0.000 | [0.000, 0.000] | - | - |
| multiple | success | 50 | 0.187 | 0.087 | -0.100 | [-0.187, -0.020] | - | 0.125 |
| multiple | interactions | 50 | 19.6 | 15.2 | -4.340 | [-5.347, -3.300] | 0.000 | - |
| multiple | similarity | 18 | 0.960 | 0.954 | -0.006 | [-0.018, 0.006] | 0.333 | - |
| not_in_menu | first_guess_accepted | 50 | 0.273 | 0.240 | -0.033 | [-0.127, 0.067] | - | 0.774 |
| not_in_menu | questions | 50 | 16.1 | 10.3 | -5.720 | [-7.000, -4.473] | 0.000 | - |
| not_in_menu | engine_ms | 50 | 237.0 | 2,770.1 | 2,533.1 | [2,346.2, 2,728.8] | 0.000 | - |
| not_in_menu | cost_usd | 50 | 0.000 | 0.000 | 0.000 | [0.000, 0.000] | - | - |
| not_in_menu | interactions | 50 | 19.5 | 13.8 | -5.673 | [-7.060, -4.253] | 0.000 | - |
| not_in_menu | similarity | 27 | 0.901 | 0.897 | -0.004 | [-0.018, 0.008] | 1.000 | - |
| close_alternative | first_guess_accepted | 50 | 0.120 | 0.027 | -0.093 | [-0.167, -0.027] | - | 0.062 |
| close_alternative | first_guess_exact | 50 | 0.120 | 0.027 | -0.093 | [-0.167, -0.027] | - | 0.062 |
| close_alternative | questions | 50 | 17.1 | 11.9 | -5.220 | [-6.713, -3.713] | 0.000 | - |
| close_alternative | engine_ms | 50 | 225.1 | 3,372.5 | 3,147.4 | [2,993.1, 3,300.6] | 0.000 | - |
| close_alternative | cost_usd | 50 | 0.000 | 0.000 | 0.000 | [0.000, 0.000] | - | - |
| close_alternative | success | 50 | 0.533 | 0.300 | -0.233 | [-0.347, -0.120] | - | 0.031 |
| close_alternative | interactions | 50 | 20.8 | 16.4 | -4.447 | [-6.120, -2.813] | 0.000 | - |
| close_alternative | similarity | 20 | 1.000 | 1.000 | 0.000 | [0.000, 0.000] | - | - |

## 5. Latency and cost

- Engine time only. LLM calls (every attempt, retries included), tokens and cost are the engine's own, as OpenRouter reported them; "recommend now" copies are benchmark overhead and counted apart (totals).

**Per situation** (`5_latency_and_cost/latency_cost.csv`)

| situation | engine | sessions | session ms p50 | p95 | step ms p50 | p95 | LLM calls | input tokens | output tokens | cost / session | cost p95 | sessions with a fallback | engine errors | simulated-user errors | recommend-now calls | recommend-now cost |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| in_menu | decision_tree | 150 | 218.1 | 408.1 | 3.450 | 34.7 | 0.000 | 0 | 0 | $0.00000 | $0.00000 | 0.0% | 0.0% | 0.0% | 0 | $0.00000 |
| in_menu | rl | 150 | 3,266.3 | 3,946.1 | 198.3 | 227.1 | 0.000 | 0 | 0 | $0.00000 | $0.00000 | 0.0% | 0.0% | 0.0% | 0 | $0.00000 |
| multiple | decision_tree | 150 | 261.2 | 408.2 | 3.760 | 34.7 | 0.000 | 0 | 0 | $0.00000 | $0.00000 | 0.0% | 0.0% | 0.0% | 0 | $0.00000 |
| multiple | rl | 150 | 3,222.0 | 3,919.6 | 199.6 | 227.1 | 0.000 | 0 | 0 | $0.00000 | $0.00000 | 0.0% | 0.0% | 0.0% | 0 | $0.00000 |
| not_in_menu | decision_tree | 150 | 229.6 | 381.9 | 3.440 | 34.9 | 0.000 | 0 | 0 | $0.00000 | $0.00000 | 0.0% | 0.0% | 0.0% | 0 | $0.00000 |
| not_in_menu | rl | 150 | 2,856.8 | 3,926.1 | 200.3 | 228.4 | 0.000 | 0 | 0 | $0.00000 | $0.00000 | 0.0% | 0.0% | 0.0% | 0 | $0.00000 |
| close_alternative | decision_tree | 150 | 203.1 | 359.5 | 3.110 | 33.6 | 0.000 | 0 | 0 | $0.00000 | $0.00000 | 0.0% | 0.0% | 0.0% | 0 | $0.00000 |
| close_alternative | rl | 150 | 3,509.4 | 4,359.2 | 200.4 | 241.9 | 0.000 | 0 | 0 | $0.00000 | $0.00000 | 0.0% | 0.0% | 0.0% | 0 | $0.00000 |

**Simulated user (benchmark overhead, totals)** (`5_latency_and_cost/simulator_usage.csv`)

| situation | engine | calls | input tokens | output tokens |
|---|---|---|---|---|
| in_menu | decision_tree | 1499 | 685,741 | 95,525 |
| in_menu | rl | 582 | 371,048 | 35,152 |
| multiple | decision_tree | 1577 | 745,972 | 137,762 |
| multiple | rl | 689 | 449,869 | 57,178 |
| not_in_menu | decision_tree | 1427 | 678,068 | 109,374 |
| not_in_menu | rl | 550 | 350,605 | 48,647 |
| close_alternative | decision_tree | 1171 | 458,213 | 72,877 |
| close_alternative | rl | 219 | 85,892 | 11,937 |

## 6. Stability

- The same scenario played several times.

**Over repeats** (`6_stability/stability.csv`)

| situation | engine | scenarios | repeats | same final menu | same outcome | questions SD |
|---|---|---|---|---|---|---|
| in_menu | decision_tree | 50 | 3 | 75.3% | 82.0% | 2.511 |
| in_menu | rl | 50 | 3 | 70.0% | 80.0% | 1.971 |
| multiple | decision_tree | 50 | 3 | 69.3% | 74.0% | 2.966 |
| multiple | rl | 50 | 3 | 65.3% | 82.0% | 1.738 |
| not_in_menu | decision_tree | 50 | 3 | 64.7% | 64.0% | 2.798 |
| not_in_menu | rl | 50 | 3 | 60.0% | 62.0% | 1.893 |
| close_alternative | decision_tree | 50 | 3 | 81.3% | 72.0% | 3.036 |
| close_alternative | rl | 50 | 3 | 80.0% | 70.0% | 1.932 |

## 7. Recommend now

- What the engine would have proposed if the user had stopped answering after k questions.

**After k questions** (`7_recommend_now/recommend_now.csv`)

| situation | engine | k | sessions | success | similarity |
|---|---|---|---|---|---|
| in_menu | decision_tree | 0 | 150 | 0.0% | 0.808 |
| in_menu | decision_tree | 2 | 150 | 0.0% | 0.830 |
| in_menu | decision_tree | 4 | 150 | 0.0% | 0.849 |
| in_menu | rl | 0 | 150 | 0.0% | 0.835 |
| in_menu | rl | 2 | 150 | 0.0% | 0.852 |
| in_menu | rl | 4 | 150 | 0.0% | 0.860 |
| multiple | decision_tree | 0 | 150 | 2.0% | 0.823 |
| multiple | decision_tree | 2 | 150 | 0.0% | 0.853 |
| multiple | decision_tree | 4 | 150 | 0.0% | 0.878 |
| multiple | rl | 0 | 150 | 0.0% | 0.873 |
| multiple | rl | 2 | 150 | 1.3% | 0.876 |
| multiple | rl | 4 | 149 | 0.7% | 0.889 |
| not_in_menu | decision_tree | 0 | 150 | - | 0.805 |
| not_in_menu | decision_tree | 2 | 150 | - | 0.821 |
| not_in_menu | decision_tree | 4 | 150 | - | 0.839 |
| not_in_menu | rl | 0 | 150 | - | 0.842 |
| not_in_menu | rl | 2 | 150 | - | 0.844 |
| not_in_menu | rl | 4 | 150 | - | 0.855 |
| close_alternative | decision_tree | 0 | 150 | 0.0% | 0.798 |
| close_alternative | decision_tree | 2 | 150 | 0.0% | 0.830 |
| close_alternative | decision_tree | 4 | 150 | 0.0% | 0.854 |
| close_alternative | rl | 0 | 150 | 0.0% | 0.833 |
| close_alternative | rl | 2 | 150 | 0.0% | 0.849 |
| close_alternative | rl | 4 | 150 | 0.7% | 0.873 |

## 8. Similarity

- For choosing the similarity that counts as a success when the wanted menu is not served.

![8. Similarity](8_similarity/similarity.png)

**Similarity of proposals to the wanted menu, by verdict (percentiles)** (`8_similarity/similarity.csv`)

| situation | verdict | proposals | p10 | p25 | p50 | p75 | p90 |
|---|---|---|---|---|---|---|---|
| in_menu | rejected | 906 | 0.804 | 0.833 | 0.875 | 0.904 | 0.928 |
| in_menu | accepted | 152 | 0.917 | 0.952 | 0.979 | 1.000 | 1.000 |
| multiple | rejected | 1123 | 0.824 | 0.855 | 0.888 | 0.913 | 0.935 |
| multiple | accepted | 107 | 0.889 | 0.924 | 0.963 | 1.000 | 1.000 |
| not_in_menu | rejected | 875 | 0.797 | 0.818 | 0.854 | 0.886 | 0.910 |
| not_in_menu | accepted | 152 | 0.833 | 0.870 | 0.900 | 0.939 | 0.950 |
| close_alternative | rejected | 1105 | 0.822 | 0.851 | 0.890 | 0.927 | 0.953 |
| close_alternative | accepted | 125 | 1.000 | 1.000 | 1.000 | 1.000 | 1.000 |

**Share of not-served sessions whose final menu reaches each threshold** (`8_similarity/thresholds.csv`)

| engine | sessions | >= 0.70 | >= 0.75 | >= 0.80 | >= 0.85 | >= 0.90 | >= 0.95 |
|---|---|---|---|---|---|---|---|
| decision_tree | 150 | 53.3% | 53.3% | 51.3% | 46.0% | 31.3% | 5.3% |
| rl | 150 | 48.0% | 48.0% | 46.0% | 37.3% | 20.0% | 5.3% |

## 9. User study

Skipped: No sessions played by people (play_engine_session).

## 10. Decisions

- Where the wanted menu stood in each engine's proposal order (rank 1 = it would be proposed now), how confident the engine was when it proposed, how it chose its questions, why first proposals failed (one cause each, checked in this order: cap: the engine had to propose: the question limit, or RL's 20 answers and verdicts; high_mean_similarity: the proposal's features are at least 0.95 similar to a wanted menu's on average: close overall, though a single feature can still differ; early_stop: a wanted menu was ranked 2-5 when the engine proposed: it stopped asking too early; wrong_belief_conflict: no wanted menu in the top 5, and a raw answer contradicts the wanted menus' extracted features: the simulated user and the features disagree; wrong_belief_inference: no wanted menu in the top 5, and no answer contradicts the features: the engine's own inference went wrong), and whether the simulated user's answers agree with the extracted features.
- Example traces of the failures, chosen by scenario ID only: `10_decisions/examples.md`.

**Rank of the wanted menu after k answers (served situations)** (`10_decisions/trajectory.csv`)

| situation | engine | k | sessions | median rank | ranked first |
|---|---|---|---|---|---|
| in_menu | decision_tree | 0 | 150 | 253.0 | 0.0% |
| in_menu | decision_tree | 1 | 150 | 152.5 | 0.0% |
| in_menu | decision_tree | 2 | 150 | 89.0 | 0.0% |
| in_menu | decision_tree | 4 | 150 | 38.5 | 0.0% |
| in_menu | decision_tree | 6 | 150 | 27.0 | 10.7% |
| in_menu | decision_tree | 8 | 138 | 20.5 | 8.0% |
| in_menu | decision_tree | 10 | 121 | 24.0 | 5.0% |
| in_menu | rl | 0 | 150 | 251.5 | 0.0% |
| in_menu | rl | 1 | 150 | 137.0 | 0.0% |
| in_menu | rl | 2 | 150 | 96.0 | 0.0% |
| in_menu | rl | 4 | 150 | 57.0 | 0.0% |
| in_menu | rl | 6 | 141 | 52.0 | 4.3% |
| in_menu | rl | 8 | 121 | 36.0 | 4.1% |
| in_menu | rl | 10 | 99 | 33.0 | 5.1% |
| multiple | decision_tree | 0 | 150 | 156.0 | 2.0% |
| multiple | decision_tree | 1 | 150 | 89.0 | 0.0% |
| multiple | decision_tree | 2 | 150 | 92.0 | 0.0% |
| multiple | decision_tree | 4 | 150 | 56.5 | 0.0% |
| multiple | decision_tree | 6 | 149 | 42.0 | 3.4% |
| multiple | decision_tree | 8 | 144 | 29.0 | 3.5% |
| multiple | decision_tree | 10 | 130 | 24.0 | 1.5% |
| multiple | rl | 0 | 150 | 131.5 | 0.0% |
| multiple | rl | 1 | 150 | 85.5 | 0.0% |
| multiple | rl | 2 | 150 | 49.0 | 1.3% |
| multiple | rl | 4 | 149 | 54.0 | 0.7% |
| multiple | rl | 6 | 145 | 55.0 | 2.8% |
| multiple | rl | 8 | 125 | 49.0 | 2.4% |
| multiple | rl | 10 | 105 | 39.0 | 3.8% |
| close_alternative | decision_tree | 0 | 150 | 273.0 | 0.0% |
| close_alternative | decision_tree | 1 | 150 | 163.0 | 0.7% |
| close_alternative | decision_tree | 2 | 150 | 103.0 | 0.0% |
| close_alternative | decision_tree | 4 | 150 | 47.5 | 0.0% |
| close_alternative | decision_tree | 6 | 150 | 30.0 | 2.7% |
| close_alternative | decision_tree | 8 | 150 | 15.0 | 8.0% |
| close_alternative | decision_tree | 10 | 136 | 11.5 | 18.4% |
| close_alternative | rl | 0 | 150 | 200.5 | 0.0% |
| close_alternative | rl | 1 | 150 | 173.0 | 0.0% |
| close_alternative | rl | 2 | 150 | 88.0 | 0.0% |
| close_alternative | rl | 4 | 150 | 41.0 | 0.7% |
| close_alternative | rl | 6 | 144 | 37.0 | 6.2% |
| close_alternative | rl | 8 | 136 | 25.5 | 5.1% |
| close_alternative | rl | 10 | 109 | 31.0 | 5.5% |

**Confidence at the first proposal (quintiles per engine) and acceptance** (`10_decisions/calibration.csv`)

| situation | engine | quintile | confidence | proposals | accepted |
|---|---|---|---|---|---|
| in_menu | decision_tree | 1 | 0.734-0.845 | 31 | 22.6% |
| in_menu | decision_tree | 2 | 0.845-0.870 | 29 | 44.8% |
| in_menu | decision_tree | 3 | 0.870-0.899 | 33 | 51.5% |
| in_menu | decision_tree | 4 | 0.899-0.928 | 35 | 34.3% |
| in_menu | decision_tree | 5 | 0.928-0.992 | 22 | 22.7% |
| in_menu | rl | 1 | 0.004-0.275 | 30 | 20.0% |
| in_menu | rl | 2 | 0.275-0.545 | 25 | 32.0% |
| in_menu | rl | 3 | 0.545-0.719 | 27 | 14.8% |
| in_menu | rl | 4 | 0.719-0.843 | 31 | 22.6% |
| in_menu | rl | 5 | 0.843-0.997 | 37 | 2.7% |
| multiple | decision_tree | 1 | 0.734-0.845 | 33 | 30.3% |
| multiple | decision_tree | 2 | 0.845-0.870 | 39 | 5.1% |
| multiple | decision_tree | 3 | 0.870-0.899 | 21 | 0.0% |
| multiple | decision_tree | 4 | 0.899-0.928 | 23 | 13.0% |
| multiple | decision_tree | 5 | 0.928-0.992 | 34 | 20.6% |
| multiple | rl | 1 | 0.004-0.275 | 34 | 8.8% |
| multiple | rl | 2 | 0.275-0.545 | 36 | 13.9% |
| multiple | rl | 3 | 0.545-0.719 | 32 | 9.4% |
| multiple | rl | 4 | 0.719-0.843 | 21 | 9.5% |
| multiple | rl | 5 | 0.843-0.997 | 27 | 7.4% |
| close_alternative | decision_tree | 1 | 0.734-0.845 | 26 | 15.4% |
| close_alternative | decision_tree | 2 | 0.845-0.870 | 22 | 18.2% |
| close_alternative | decision_tree | 3 | 0.870-0.899 | 36 | 11.1% |
| close_alternative | decision_tree | 4 | 0.899-0.928 | 32 | 15.6% |
| close_alternative | decision_tree | 5 | 0.928-0.992 | 34 | 2.9% |
| close_alternative | rl | 1 | 0.004-0.275 | 26 | 3.8% |
| close_alternative | rl | 2 | 0.275-0.545 | 29 | 3.4% |
| close_alternative | rl | 3 | 0.545-0.719 | 29 | 0.0% |
| close_alternative | rl | 4 | 0.719-0.843 | 24 | 4.2% |
| close_alternative | rl | 5 | 0.843-0.997 | 42 | 2.4% |

**How questions and proposals were decided** (`10_decisions/questions.csv`)

| situation | engine | questions | proposals | first questions | detail |
|---|---|---|---|---|---|
| in_menu | decision_tree | 2497 | 461 | korean 50%, chewy 50% | proposals: question_cost_exceeds_value 100.0%; questions using two-question lookahead 4.9% |
| in_menu | rl | 1704 | 597 | korean 97%, rice 2%, stewed 1% | asked the top-valued question 38.2%; asked a question valued <= its cost 24.6%; mean probability of the asked question 62.8%; mean probability of proposing, at its proposals 76.5%; proposals forced 6.2% |
| multiple | decision_tree | 2356 | 582 | korean 50%, chewy 50% | proposals: question_cost_exceeds_value 100.0%; questions using two-question lookahead 6.5% |
| multiple | rl | 1639 | 648 | korean 93%, stewed 5%, chewy 1% | asked the top-valued question 39.2%; asked a question valued <= its cost 23.6%; mean probability of the asked question 61.3%; mean probability of proposing, at its proposals 75.8%; proposals forced 2.6% |
| not_in_menu | decision_tree | 2409 | 510 | chewy 52%, korean 48% | proposals: question_cost_exceeds_value 100.0%; questions using two-question lookahead 4.9% |
| not_in_menu | rl | 1551 | 517 | korean 98%, stewed 2% | asked the top-valued question 41.6%; asked a question valued <= its cost 22.4%; mean probability of the asked question 64.7%; mean probability of proposing, at its proposals 78.0%; proposals forced 6.4% |
| close_alternative | decision_tree | 2570 | 557 | korean 52%, chewy 48% | proposals: question_cost_exceeds_value 100.0%; questions using two-question lookahead 5.6% |
| close_alternative | rl | 1787 | 673 | korean 95%, stewed 4%, rice 1% | asked the top-valued question 41.4%; asked a question valued <= its cost 25.3%; mean probability of the asked question 63.0%; mean probability of proposing, at its proposals 77.2%; proposals forced 6.7% |

**Causes of rejected first proposals** (`10_decisions/failures.csv`)

| situation | engine | cause | failures | share | with a blurred answer |
|---|---|---|---|---|---|
| in_menu | decision_tree | early_stop | 14 | 14.6% | 28.6% |
| in_menu | decision_tree | high_mean_similarity | 10 | 10.4% | 70.0% |
| in_menu | decision_tree | wrong_belief_conflict | 34 | 35.4% | 97.1% |
| in_menu | decision_tree | wrong_belief_inference | 38 | 39.6% | 86.8% |
| in_menu | rl | early_stop | 16 | 12.9% | 31.2% |
| in_menu | rl | high_mean_similarity | 2 | 1.6% | 100.0% |
| in_menu | rl | wrong_belief_conflict | 23 | 18.5% | 56.5% |
| in_menu | rl | wrong_belief_inference | 83 | 66.9% | 67.5% |
| multiple | decision_tree | early_stop | 13 | 10.2% | 15.4% |
| multiple | decision_tree | high_mean_similarity | 15 | 11.7% | 46.7% |
| multiple | decision_tree | wrong_belief_conflict | 51 | 39.8% | 68.6% |
| multiple | decision_tree | wrong_belief_inference | 49 | 38.3% | 57.1% |
| multiple | rl | early_stop | 8 | 5.9% | 37.5% |
| multiple | rl | high_mean_similarity | 6 | 4.4% | 33.3% |
| multiple | rl | wrong_belief_conflict | 30 | 22.2% | 60.0% |
| multiple | rl | wrong_belief_inference | 91 | 67.4% | 51.6% |
| close_alternative | decision_tree | early_stop | 24 | 18.2% | 29.2% |
| close_alternative | decision_tree | high_mean_similarity | 31 | 23.5% | 48.4% |
| close_alternative | decision_tree | wrong_belief_conflict | 47 | 35.6% | 76.6% |
| close_alternative | decision_tree | wrong_belief_inference | 30 | 22.7% | 73.3% |
| close_alternative | rl | early_stop | 19 | 13.0% | 21.1% |
| close_alternative | rl | high_mean_similarity | 22 | 15.1% | 27.3% |
| close_alternative | rl | wrong_belief_conflict | 38 | 26.0% | 65.8% |
| close_alternative | rl | wrong_belief_inference | 67 | 45.9% | 53.7% |

**Simulated user's raw answers against the extracted features (feature >= 0.7: yes expected; <= 0.3: no expected)** (`10_decisions/agreement.csv`)

| situation | answers | yes expected | answered yes-like | no expected | answered no-like | answered doesn't matter |
|---|---|---|---|---|---|---|
| in_menu | 1213 | 301 | 97.3% | 912 | 91.4% | 1.1% |
| not_in_menu | 1153 | 299 | 96.3% | 854 | 86.7% | 0.1% |
| close_alternative | 1219 | 278 | 99.3% | 941 | 88.9% | 1.6% |
