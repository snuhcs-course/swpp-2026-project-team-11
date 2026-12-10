# v3 engine benchmark plan (2026-12-08 menus)

Frozen on 2026-12-10, before any session of this benchmark was played. The scenarios, the
group cases and the thresholds below are committed with this file. Changes after a run go
to a new name; a submitted case or threshold is not rewritten.

## Purpose

The Iteration 3 and 4 benchmarks judged the v2 decision tree and the LLM engine on the
11/02 cafeteria menus. The app now ships the 53-feature v3 schema, the RL policy
`personal.53.3` as its default personal engine (the client sends `rl` unless the decision
tree is picked in Settings), restaurants near the campus next to the cafeterias, and group
rooms. This benchmark measures the current personal and group modes on one real day. It
also records why each engine decided what it did, so that every failure has a stated cause.

| # | Mode | Experiment | Kind |
|---|---|---|---|
| E1 | personal | RL against the decision tree, simulated users | judged (P1–P5) |
| E2 | personal | decision traces, failure causes | reported |
| E3 | personal | default-engine rule | decision rule |
| E4 | group | Iteration 4 design on v3 data | judged (criteria 1–5, unchanged) |
| E5 | group | per-round traces, stop reasons, failure causes | reported |
| E6 | group | members who time out (oracle members only) | reported |

Results are reported per situation and never averaged across situations.

## Data

- **Snapshot:** the mini PC's food database, captured 2026-12-09T22:20:27+09:00, for
  2026-12-08 lunch (LU) and dinner (DN). Every area, every price level, no allergy filter.
  Candidates: LU 513 (campus 246, snu_station 261, nakseongdae 218), DN 499.
- **Checksums (SHA-256):**
  - `food.sqlite3`: `3981260f5940de4ddcbbe55892825df53c21bd85a094d7bc4d662af3486bf21b`
  - `candidates_LU.json`: `b4bbc27797d0299278c61af2e39d612b261a64dd3c07c0c0a89940c62bed6679`
  - `candidates_DN.json`: `640da12b28562d0c0e0e53f45fe23535752d58253380dd8cfeeb00ee0356388a`
- **Code:** the live server ran `d202a1d32c63`, an ancestor of `main`. The engine code is
  the same as this branch's base, except one line of `recommend/sessions.py` that words a
  reason. `load_candidates` on the local copy returns exactly the live loader's candidates
  for LU and DN. The RL weights match the manifest (SHA-256 `53a3102c…`).
- **Versions:** `FEATURE_VERSION` v3, `PREPROCESS_VERSION` v1, `ALLERGEN_VERSION` a1,
  `LABEL_VERSION` l1.
- **Restaurant menus:** the latest station crawl matching the live menus is from
  2026-11-02T16:19:34+09:00. The canonical mapping was last written
  2026-11-18T16:58:49+09:00. Backups from 12/08 and 12/09 match the live menus and mapping.
- **Limitation:** the live server had uncommitted edits in `decision_tree/engine.py`,
  `decision_tree/planning.py`, the decision-tree README and
  `menus/tests/test_feature_benchmark.py`. Only the file names were exported. This
  benchmark runs the committed decision tree, which may differ from what the server ran on
  12/08. RL is unaffected.
- The snapshot stays local (`.local/ops_db_20261208/`). It is not committed.

## Engines and settings

- RL `personal.53.3` (checkpoint 37733), five answers, proposes without asking after 20
  answers and verdicts.
- Decision tree, `preference` policy, `METCHU_MAX_QUESTIONS` unset, as on the live server.
- The group engine (Nash welfare over restaurants, one shared question per round, at most
  4 rounds).
- Engine steps run on one CPU thread, one session at a time, so step times are not inflated
  by other sessions.

## Simulated user

- `openai:gpt-6-luna`, as in Iterations 3 and 4. It knows only the name of the dish it
  wants, and answers in English.
- It answers with the app's five answers (`yes`, `probably_yes`, `any`, `probably_no`,
  `no`). Certainty rotates through high, medium and low. At those levels, 0%, 15% and 30%
  of answers are blurred: half of them turn into the opposite answer and half into `any`.
- Prompt ID `92061c13844e`. Answers are cached by model, persona, question and prompt ID,
  so a rerun is reproducible.

## Personal mode

**Scenarios** (`scenarios.json`, SHA-256
`84b037e4f43857d507706936f9898c94ab1e237522b5345b42882ec86b928f2b`, seed 20261210):
- 50 per situation (`in_menu`, `multiple`, `not_in_menu`, `close_alternative`), split
  between lunch and dinner.
- `not_in_menu` dishes come from the campus menus of the 7 days before 12/08 that are not
  served on that day.
- Each scenario is played 3 times per engine, giving 1,200 sessions.
- With 50 per situation, the 95% interval of a rate near 50% is about ±14 points, against
  ±22 with the old 20.

### E1 criteria (judged)

Each criterion is judged per engine and per situation. The verdict that answers the
question is RL's.

| # | Criterion | Threshold | Judged in |
|---|---|---|---|
| P1 | first pick accepted | ≥ 50% | `in_menu`, `multiple`, `close_alternative` |
| P2 | exact first pick above the no-question and random baselines | ≥ 15 points above each, and the paired 95% interval's lower bound > 0 | same |
| P3 | questions before the first proposal | median ≤ 8 | same |
| P4 | session ends on a wanted menu (at most 5 rejections) | ≥ 70% | same |
| P5 | engine time per step | p95 ≤ 1,000 ms | every situation |

- A situation passes for an engine when every criterion applied to it passes.
- P1 is Iteration 3's goal. P3 matches the beta's O1 threshold. P4 and P5 are new in this
  benchmark.
- `not_in_menu` is reported, not judged: nothing served is the dish the user named, so a
  threshold would mean nothing. Substitute acceptance and similarity are reported for it.

**Validity gate.** No verdict is drawn unless all three hold:
- every scenario was played;
- there are 0 engine errors;
- simulated-user errors are at most 1% after retries.

### E3 default-engine rule

RL stays the default unless, in **2 or more** of the 3 judged situations, RL's first-pick
acceptance minus the decision tree's has a paired 95% interval entirely below 0. If it
does, the report recommends the decision tree. The other direction is reported as well.

### E2 decision traces (reported)

Every step records:
- the engine's top 5 candidates;
- the rank of the best wanted menu not yet rejected;
- the top-1 confidence.

The decision tree adds its posterior entropy and planning reason. RL adds:
- the probability of proposing rather than asking;
- whether the 20-request cap forced the step;
- the chosen question's gain, rank by gain and probability;
- the 3 best questions by gain.

RL's trace is recomputed from the policy's own inputs, without drawing from its random
generator, so the recorded sessions are the ones RL plays.

The report adds:
1. the median rank of the wanted menu after k answers;
2. acceptance by confidence quintile at the proposal;
3. how often RL asked its highest-gain question, and the first-question distribution;
4. one cause for every rejected first proposal, checked in this order:

   | Cause | Rule |
   |---|---|
   | `cap` | the proposal was forced by the request cap |
   | `twin` | feature similarity of the proposal to the wanted menu ≥ .95 |
   | `early_stop` | the wanted menu ranked 2–5 when the engine proposed |
   | `wrong_belief_conflict` | not in the top 5, and an answer contradicts the wanted menu's features (yes against a value ≤ .3, no against ≥ .7) |
   | `wrong_belief_inference` | not in the top 5, with no such contradiction |

5. agreement between the simulated user's answers and the extracted features;
6. example traces: for each engine, situation and cause, the 2 failures with the smallest
   scenario IDs (`examples.md`).

## Group mode

**Cases** (`../group-v3-2026-12-08/cases.json`, SHA-256
`cc09ae7a8182663d28ac1c8816e52d3a00db94a3881506e662bc36351a40bccf`, seed 20261210):
- lunch only, every area as one pool;
- situations `similar`, `conflict` and `restricted`;
- groups of 2, 4, 6 and 8, with 12 groups each, giving 144 cases.

**E4 (judged).** Arms `group`, `separate`, `separate_matched` and `most_menus`. The pass
criteria are Iteration 4's criteria 1–5, unchanged (`question_engines/group/README.md`,
`evaluation.py`). A situation passes when all five hold.
- The run with oracle members is free and runs first.
- The run with LLM members gives the verdict, as in Iteration 4.
- The `separate` arm stays the decision tree. RL ranks canonical dish types, not
  restaurants, so it gives no per-restaurant beliefs to combine.

**E5 (reported).** Each round records:
- the question;
- whether it was chosen for its decision value or for information;
- its value;
- the true best restaurant's rank under the group score.

Each case records why the questions stopped: `one_restaurant`, `max_rounds`,
`every_question_asked`, `no_member_would_ask` or `stopped`. A case with regret per member
above .02 gets one cause, checked in this order:
- `member_belief`: a member's wanted menu is not among their 5 likeliest;
- `allergy`: the allergic member is least satisfied, below .8;
- `size_bias`: the pick has at least twice the true best's menus;
- `tradeoff`: none of the above.

**E6 (reported, oracle members only).** Two variants, each compared with the same cases
without timeouts:
- `group_absent`: in groups of 4 or more, one member never answers;
- `group_timeouts`: 20% of answers are missed, seeded.

## Commands

Run from `backend/` with `DATABASE_URL=sqlite:///<repo>/.local/ops_db_20261208/bench.sqlite3`
(a working copy of `food.sqlite3`; never the shared database) and
`METCHU_SIMULATOR_MODEL=openai:gpt-6-luna`.

```bash
python manage.py run_engine_benchmark --name v3-2026-12-08 --date 2026-12-08 --meal LU --meal DN \
  --area campus --area snu_station --area nakseongdae \
  --counts in_menu:50,multiple:50,not_in_menu:50,close_alternative:50 --seed 20261210 --repeats 3
python manage.py benchmark_group --date 2026-12-08 --meal LU --area campus --area snu_station \
  --area nakseongdae --dir ../engine_benchmark_results/group-v3-2026-12-08 --simulator oracle --timeouts
python manage.py benchmark_group --date 2026-12-08 --meal LU --area campus --area snu_station \
  --area nakseongdae --dir ../engine_benchmark_results/group-v3-2026-12-08 --simulator llm
```

**Cost.** The engines make no paid calls. Simulated-user calls:
- personal: at most about 11,600 by the dry run's estimate, which assumes 10 questions and
  4 proposals per session before the cache;
- group: about 5,000–8,000. Iteration 4's 144-case general run made 5,153 new calls.

## Runs before freezing (disclosure)

- **Personal:** trial scenarios were built with seed 0 to test the builder. They were never
  played.
- **Group:** one oracle run on trial cases with seed 20261208 tested the new code. Its
  results were seen. The frozen cases use a different seed (20261210), and the group
  criteria were frozen in Iteration 4. No threshold here was set or changed after any
  result.

## Notes after the PR review (2026-12-10)

Added after the results, in answer to review comments on PR #88. The sections above are
unchanged; no threshold, scenario or case was changed.
- **Validity.** The check now compares the recorded scenario × engine × repeat keys with the
  frozen plan (200 scenarios × 2 engines × 3 repeats). Before, it took the scenarios from
  the sessions present, so a partial run could pass. An invalid run now gets no verdict and no
  default-engine recommendation. This run has all 1,200 sessions, once each, so its verdicts
  stand.
- **`twin` is now `high_mean_similarity`.** The rule is unchanged: mean feature similarity
  ≥ .95 over the 53 features. A mean can hide one distinguishing feature: in 32 of the 86
  such failures, one feature differs by .5 or more from the closest wanted menu. The cause
  therefore does not mean that no question could tell the two menus apart.
- **RL replays.** "A rerun is reproducible" (Simulated user) holds for the simulated
  user's answers and the decision tree, not for RL's paths. The `--seed` above builds the
  scenarios. RL sampled its questions from an unseeded generator: in 24 of the 200
  scenarios, its first action differed between repeats. The report regenerates exactly
  from the saved traces (`sessions/sessions.jsonl`). A fresh run of RL would take new paths
  and ask the simulated user again. Later runs seed RL per scenario and repeat, and record the
  seed.
