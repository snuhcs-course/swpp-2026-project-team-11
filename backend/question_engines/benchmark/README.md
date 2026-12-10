# Question engine benchmark: personal RL policy vs decision tree

Which question engine should the app ship? The engines play the same scenarios
against a simulated user, and people play some sessions by hand (the user study)
to check the simulation. Benchmarks are experiments that inform this choice; the
pytest tests check that the benchmark code works. Since `v3-2026-12-08` the engines
are the app's: the RL policy (the default) and the decision tree (selectable in
Settings). The LLM engine, switched off in the app, can still be played
(`--engines decision_tree,llm`), as in the 2026-10-20 run.

**Main metrics, per situation and engine:** questions per session, first-pick
acceptance rate, latency per session and cost per session. The goal is a first pick
of at least 50%, and 15% above the baselines. Every figure is per situation: the
situations measure different things, so a mean over them means nothing.

The frozen sets (`2026-10-20`, `2026-11-02`) carry v2 features, which the v3 RL engine
refuses. The v3 set is `v3-2026-12-08`: its plan, cases and thresholds were committed
before the run ([PLAN.md](../../../engine_benchmark_results/v3-2026-12-08/PLAN.md)).

## Running it

One command runs everything and keeps it in `engine_benchmark_results/NAME/`
(committed, so the team shares it). Running the same name again continues a
stopped run without repeating finished sessions:

```bash
cd backend
export METCHU_MAX_QUESTIONS=20                  # the question limit both engines get (the server's setting)
export METCHU_SIMULATOR_MODEL=openai:gpt-6-luna  # the simulated user of the 2026-10-20 runs (OPENAI_API_KEY)
python manage.py run_engine_benchmark --name 2026-10-20 --date 2026-10-20 --dry-run   # LLM calls only
python manage.py run_engine_benchmark --name 2026-10-20 --date 2026-10-20 --limit 2 --repeats 1  # small first
python manage.py run_engine_benchmark --name 2026-10-20 --date 2026-10-20
```

`--area` (repeat it) picks the areas a session would (`campus`, `snu_station`, `nakseongdae`;
default campus) and `--engines` the engines (default `decision_tree,rl`). The commands of the
v3 run are in its PLAN.md.

`config.json` records the engines, the question limit, the RL policy's version and weights,
the models, the prompts and the scenarios actually played. Its `collection` part is written with the first sessions and kept: a rerun with another
question limit, DT policy, model or prompt is refused (use a new name), while more repeats or a
larger `--limit` continue the run. A git commit ending in `-dirty` had uncommitted changes. A
session that ended in an error (a lost connection) is played again by the next run of the same
name; three such sessions in a row stop the run.

```
NAME/
  config.json              collection (fixed): menus, question limit, DT policy, models, the LLM
                           engine's and the simulated user's prompts (text and id), git commit;
                           then counts, repeats and the report's git commit
  scenarios.json           made once; a new set needs a new name (the resume check compares its hash)
  sessions/                sessions.jsonl, simulator_cache.jsonl (readable), run.log
  report.md, summary.json  the sections below
  plots/                   one panel per situation (plots.py)
  sessions.csv, questions.csv, proposals.csv   one row per session, question, proposal
  0_criteria/ 1_main_metrics/ 2_baselines/ 3_situations/ 4_paired_tests/ 5_latency_and_cost/
  6_stability/ 7_recommend_now/ 8_similarity/ 9_user_study/ 10_decisions/
  9_user_study/human/      people's sessions, read when the report is written
```

The steps can also be run one by one: `build_engine_scenarios`, `collect_engine_sessions`
(the only step with LLM calls besides the user study), `benchmark_engines` (no LLM call).

### User study (P21)

People play the decision tree, the RL policy and the LLM engine under the simulated user's
setup, on `engine_benchmark_results/2026-11-02/scenarios.json` (the shared snapshot's lunch and
dinner, built by `build_engine_scenarios --date 2026-11-02 --meal LU --meal DN`). Each tester
plays four rounds, one per situation, in turn from the start `--order` gives (0-3, one per tester:
a Latin square, so each situation comes first, second, third and fourth once). The menu follows the
round, so a situation lands on different menus for different testers. A round:

1. The command names the situation and lists the menu. The tester picks what they really want
   that fits it: one menu (`in_menu`), two or three equally good menus (`multiple`), a dish that
   is not served, typed in (`not_in_menu`; a served kind of it is refused), or one of the menus
   listed with their close alternatives (`close_alternative`).
2. The tester says how sure they are: high, medium or low. That is the round's certainty; their
   answers are not blurred.
3. The same wish is played on all three engines, blind, in an order rotated from round to round,
   so each engine comes first, second and third. Questions are in Korean.
4. Proposals are judged as the simulated user's are: a picked menu is accepted by the rule, next
   to a close alternative nothing else is, and otherwise the person decides with the simulator's
   criterion (essentially the same dish; for a dish not served, the same craving). After each
   session the tester rates the result from 1 to 5. "Recommend now" is asked only before the first
   question (the no-question baseline), so an LLM session makes the tester wait for one such call,
   not three.

Play on a separate local database with the snapshot loaded (`migrate`, `loaddata menus_2026-11-02`):
a dish typed in for `not_in_menu` takes its features from there, and an explicit `DATABASE_URL`
keeps `.env` from pointing the commands at the shared database. The steps for testers and the
collector are in [docs/p21-human-evaluation.md](../../../docs/p21-human-evaluation.md).

```bash
export DATABASE_URL=sqlite:///p21.sqlite3 METCHU_MAX_QUESTIONS=20   # the question limit of the simulated runs
R=../engine_benchmark_results/2026-11-02
python manage.py play_engine_session --scenarios $R/scenarios.json --output $R/9_user_study/human/kim.jsonl \
    --tester kim --order 1
# once per round (four times); a stopped round continues with the same wish (kept in kim.round.json
# from the moment it is chosen), a failed session is played again
python manage.py benchmark_engines --scenarios $R/scenarios.json --human $R/9_user_study/human/*.jsonl \
    --human-only --output-dir $R
python manage.py validate_simulator --human $R/9_user_study/human/*.jsonl --output $R/9_user_study/simulator_check.jsonl --dry-run
```

The LLM engine's sessions call OpenRouter (`OPENROUTER_API_KEY`): about 13 calls per session,
one of them for "recommend now", roughly $0.01-0.02 (16 sessions for four testers).
`benchmark_engines --human-only` (in place of `--sessions`) writes only section 9: per situation
and engine, and per self-reported certainty; without either flag it stops, so a forgotten
`--sessions` cannot overwrite a full report. `validate_simulator` asks the simulated user every
question people answered and the verdicts they gave themselves (paid; `--dry-run` counts them
first); pass its output to `benchmark_engines --simulator-check`. People saw the questions in
Korean and the simulator is asked them in Korean, while the simulated benchmark asks in English:
the agreement describes the simulator on Korean questions.

김신서's 12 sessions (Iteration 3) were played before two changes: "recommend now" was also asked
after 2 and 4 answers, so each of their LLM sessions waited for up to two more LLM calls (the
other engines answer at once), and the start came from the tester's name (in_menu first, the same as
`--order 0`, which is therefore theirs). Read their LLM satisfaction with that in mind. The simulated benchmark still compares the
decision tree and the LLM engine only; its 2026-11-02 run would reuse this scenario file.

## Scenarios (`scenarios.py`)

100 users by default (`--counts`; the v3 run has 50 per situation):

| Situation | Count | What the user wants | A proposal is accepted when |
|---|---|---|---|
| `in_menu` | 40 | one menu served that day | it is the wanted menu or a kind of it, or the simulated user would take it |
| `multiple` | 20 | 2-3 served menus with nothing in common | it is one of them or a kind of one, or the simulated user would take it |
| `not_in_menu` | 20 | a campus menu of the week before that is not served | the simulated user would take it |
| `close_alternative` | 20 | a served menu next to a dish whose features differ by at most 0.05 on average (the feature benchmark's collision) | it is the wanted menu or a kind of it; never the close alternative |

"A kind of it": wanting 볶음밥, 소고기볶음밥 is fine; wanting 닭고기볶음밥, it is not. A
decision-tree group proposal is accepted only when every menu in it is fine.
Kinds are found by name containment, ignoring spacing and size markers. The rule
alone is too strict for people (wanting 햄버거, a person takes 치즈버거), so when it says
no, the simulated user is asked whether they would take the proposal anyway: only
if it is essentially the same dish, not any decent meal. When the wanted menu is not
served, the question is whether the proposal would do instead (same craving: a pork
cutlet for a fish cutlet, not jjajangmyeon). Actual menus are judged with their full names and offers. A set and a standalone
dish receive separate verdicts; same-named menus also have distinct cache identities.
New scenario files use version 3 and match actual-menu targets by candidate ID.
Name-containment rules remain available for archived dish-level scenarios. The report also keeps the strict view, "first pick (exact)": the rule alone
(not defined when the wanted menu is not served).

Each scenario has a **certainty** level, taken in turn: the share of answers that
are blurred after the simulated user gives them, the same way for every engine.
High 0%, medium 15%, low 30%; half become "Doesn't matter", half are turned around.
The engines get the same menus, the same users and the same answers.

Each menu is loaded as a session loads it (`load_candidates`: the picked areas, no allergy,
every price) and copied into `scenarios.json`, so a later menu fetch cannot change a
scenario. A menu without candidates is skipped. The not-served targets are the campus menus
of the seven days before (`OTHER_DAYS`). Features a menu does not know (null in v3) are left
out of similarity and of the close-alternative gap.

## The engines and the simulated user (`harness.py`, `simulator.py`)

The engines are built as the server builds them: `RECOMMEND_MAX_QUESTIONS`, the
decision tree's `RECOMMEND_DT_POLICY`, the RL policy's frozen weights, and the LLM engine
on OpenRouter (`OPENROUTER_API_KEY`, `METCHU_LLM_MODEL`). The engines get everything else
the same way, so the comparison is fair: the same scenarios, the same simulated user with the
same prompts asked one question at a time, the same blurring, the same verdict rule,
and the same number of repeats per scenario (`--repeats`, default 3). The decision tree
is deterministic, but the blurred answers change with the repeat; the RL policy samples its
questions, so its sessions also differ from repeat to repeat. Its random generator is seeded
from the scenario and the repeat (`session_seed`, recorded as `seed`), so a rerun takes the same
paths and finds its answers in the cache. In the first full
run, 3 instead of 5 LLM repeats would have widened the first pick's standard error by
only 5% (most of it comes from sampling 100 scenarios).

The simulated user is an LLM that knows only the wanted menu's name, never its
features, so the decision tree is also tested against wrongly extracted features.
It is `METCHU_SIMULATOR_MODEL` (`<provider>:<model>` as in `menus/llm.py`, default
`google:gemini-3.5-flash`), a different model from the LLM engine's, since the same
model would understand its own questions too well. It answers with the app's five answers (Very much to Not at all;
the app no longer offers "Not sure", so a user who cannot tell says "Doesn't matter").
A user happy with several menus
answers yes when a question is true of at least one of them, no when of none ("any"
only when it does not matter for any). A question naming a kind of dish asks for that
dish: wanting a chicken burger, "fried chicken?" is no and "chicken?" yes. Answers
are cached by model and prompt, so reruns and repeats ask nothing twice, the same
question gets the same answer from either engine, and another model asks again. Its calls and tokens are recorded per session
(benchmark overhead, section 5); OpenAI and Google report no price, so cost them
with the provider's price list.

## What is recorded (`harness.py`, `metrics.py`, `cost.py`)

Per session (`sessions/sessions.jsonl`): outcome (accepted, gave up after 5 rejected
proposals, unavailable, error, with `error_source`: the engine or the simulated user),
the questions answered (kept when a session fails partway), whether the first proposal was accepted and whether it
was a wanted menu by the rule, the final menu, engine time per step (the user's time
is never counted), and a trace with enough to tell later what went wrong:

- each question: its ID and text, the answer the engine got, the simulated user's raw answer
  and whether it was blurred (a wrong answer from the LLM, or on purpose);
- each proposal: the dish or group, the verdict and how it was reached (`judged_by`:
  `rule`, `simulator`, `rule_only` next to a close alternative, `person`);
- at each step of the decision tree and the RL policy (`explain`): where the wanted menus
  stand in the order the engine proposes from (`rank`, 1 = it would propose one now, among
  the menus not rejected yet) and the score of the menu it would propose (`confidence`: the
  decision tree's preference fit, RL's acceptance probability). The decision tree adds its
  posterior's top 5, the entropy and why it asked or proposed (`planning`). The RL policy adds
  its top 5 by acceptance, whether the step was forced (question limit or 20 answers and
  verdicts), the probability of proposing now, its three best-valued questions and, for the
  question it asked, its value, value rank and probability (`rl_decision` recomputes them from
  the engine's state without drawing from its random generator; a test checks that they
  reproduce the policy's own draw);
- for the LLM engine: every call (latency, attempts, fallback reason, tokens, cost).
  The report counts every attempt as a call. Why an attempt was retried (a repeated
  question, an invalid reply) is in `run.log`.

At 0, 2 and 4 questions (also when the engine proposes there) a copy of the session is
asked to "recommend now"; its LLM use
is counted apart. The copy at 0 questions is the no-question baseline. The simulated
user's cache says, for each answer, who was asked what under which prompt.

Similarity is 1 - mean feature difference to the closest wanted menu, recorded in
every situation, with the best any candidate reached (regret) and the final menu's
rank among the candidates.

## The report (`report.py`)

Every table has one row per situation and engine.

| # | Section | What it shows |
|---|---|---|
| 0 | Criteria | the pass criteria P1-P5 per engine and situation, the run's validity, and the default-engine rule (constants in `report.py`, fixed in PLAN.md before the run). Valid means every scenario × engine × repeat of the plan (`benchmark_engines --engines --repeats`) played exactly once, no engine error and at most 1% simulated-user errors; an invalid run gets no verdict and no default-engine recommendation |
| 1 | Main metrics | questions / session, questions to accept, first pick (and exact), latency p50/p95, cost / session; also LLM sessions with and without a fallback |
| 2 | Baselines | first pick (exact) against proposing without a question, a random dish and the other engine, as points and as a ratio, with a 95% interval; served situations only |
| 3 | Situations | success, first pick, interactions, giving up, similarity, regret, rank by situation and certainty |
| 4 | Paired tests | the second engine minus the first per scenario (RL - decision tree; LLM - decision tree in 2026-10-20): bootstrap interval; McNemar for yes/no metrics (Wilcoxon is unreliable on their tied repeat means), Wilcoxon for the others |
| 5 | Latency and cost | session and step latency, LLM calls (every attempt, retries included), tokens, cost (mean, p95), fallback rate, engine and simulated-user error rates, recommend-now overhead, the simulated user's calls and tokens |
| 6 | Stability | each engine over repeats: same final menu, same outcome, questions SD |
| 7 | Recommend now | success and similarity after k questions |
| 8 | Similarity | similarity of accepted and rejected proposals, for the not-served threshold |
| 9 | User study | people's sessions on all three engines by situation and by self-reported certainty, satisfaction (1-5), the simulated user's agreement with people on answers and on the verdicts people gave |
| 10 | Decisions | why the engines decided as they did (`decisions.py`): the wanted menu's rank after k answers, confidence at the first proposal against its acceptance, how questions were chosen, one cause per rejected first proposal (`CAUSES`, checked in order: forced, high mean feature similarity to a wanted menu, stopped early with the menu ranked 2-5, an answer contradicting the extracted features, the engine's own inference), the simulated user's answers against the features, and `examples.md` (the first two failures of each kind by scenario ID) |

## Cost

Every session costs one simulated-user call per new question and per proposal the
name rule does not accept; the decision tree's repeats ask its fixed questions again
from the cache. An LLM engine session also costs one engine call per question or
proposal (and retries), and three for the "recommend now" copies. In the first full
run (2026-10-20, 20-question limit, the earlier simulated-user prompts) an LLM engine
session averaged 9.8 questions, 4.1 proposals, 14.6 engine decisions (2,540 input tokens
each) and $0.018 on OpenRouter. `--dry-run` prints an estimate, and `--limit` and
`--repeats` start small.

## Results

### 2026-12-08 (v3): RL `personal.53.3` and the decision tree

The setup:
- 200 scenarios, 50 per situation, on the 2026-12-08 lunch and dinner menus, every area
  (513 and 499 candidates).
- Each engine played every scenario 3 times: 1,200 sessions.
- Decision tree `preference`, no question limit. Simulated user `openai:gpt-6-luna`, prompt
  `92061c13844e`: 7,714 calls, 3.83M input and 0.57M output tokens.
- The plan, the scenarios and the thresholds were committed in `9542fd2`, before the run
  ([PLAN.md](../../../engine_benchmark_results/v3-2026-12-08/PLAN.md)).
- The run is valid: each of the 1,200 planned scenario × engine × repeat sessions was played
  once, with 0 engine errors and 0 simulated-user errors.
- These RL sessions were played before RL was seeded per session: in 24 of the 200 scenarios its
  first action differed between repeats. The report regenerates exactly from the saved traces;
  a fresh rerun of RL would take new paths and ask the simulated user again.

Full report: `engine_benchmark_results/v3-2026-12-08/report.md`. Its failure examples are
in `10_decisions/examples.md`.

| Situation | Questions / session, DT / RL | Median questions to the first proposal, DT / RL | First pick, DT / RL (RL − DT, 95%) | Success, DT / RL | Step p95, DT / RL |
|---|---|---|---|---|---|
| `in_menu` | 16.6 / 11.4 | 11 / 7 | 36.0% / 17.3% (−18.7 [−30.0, −8.7]) | 28.7% / 20.7% | 35 / 227 ms |
| `multiple` | 15.7 / 10.9 | 9 / 6 | 14.7% / 10.0% (−4.7 [−13.3, +4.0]) | 18.7% / 8.7% | 35 / 227 ms |
| `not_in_menu` | 16.1 / 10.3 | 10 / 7 | 27.3% / 24.0% (−3.3 [−12.7, +6.7]) | - | 35 / 228 ms |
| `close_alternative` | 17.1 / 11.9 | 10 / 7 | 12.0% / 2.7% (−9.3 [−16.7, −2.7]) | 53.3% / 30.0% | 34 / 242 ms |

Findings:

- **RL reaches a proposal with about 30% fewer questions.**
  - In every situation it asks 4.8–5.7 fewer questions per session than the decision tree,
    and has 4.3–5.7 fewer interactions (p < 0.001 everywhere).
  - It is the only engine that meets the 8-question budget before its first proposal (P3).
    RL's median is 6–7 questions; the decision tree's is 9–11.
- **Acceptance is comparable where the wanted dish is ambiguous or not served.**
  - In `multiple` and `not_in_menu`, RL's first pick is not significantly different from
    the decision tree's.
  - When users accept, the accepted menu is as close to what they wanted with either
    engine (difference 0.000 in `in_menu`).
  - In `not_in_menu`, the simulated user accepts any dish that satisfies the same craving.
    This situation comes closest to "propose something the user would like".
- **Where one specific dish is wanted (`in_menu`, `close_alternative`), the decision tree's
  longer questioning buys a higher first pick** (+18.7 and +9.3 points). There, the
  simulated user accepts only "essentially the dish you have in mind", so the first pick
  measures pinpointing one dish.
- **Early "recommend now" picks are closer for RL.** This analysis was added after the
  results and is not judged.
  - After 0, 2 and 4 questions, RL's pick is closer to the wanted menu by +0.011 to +0.050
    similarity.
  - The 95% interval is above 0 in all 12 situation × question-count cells.
  - Exact hits at that point are rare for both engines.
- **Pass criteria (PLAN.md).**
  - Neither engine meets P1 (first pick ≥ 50%), P2 or P4 (success ≥ 70%) in any judged
    situation.
  - RL meets P3 in all three; the decision tree in none. Both meet P5 (step p95 ≤ 1 s).
  - The default-engine rule fixed before the run compares first picks only. Since RL's is
    significantly lower in 2 of 3 judged situations, the rule points to the decision tree.
- **Uncertain answers decide most failures.**
  - With no blurred answers (high certainty), first pick in `in_menu` is 70.6% for the
    decision tree and 39.2% for RL. With 15% blurred (medium), it is 25.5% and 7.8%.
  - The simulated user's raw answers agree with the extracted features 87–99% of the time.
  - Most rejected first proposals have no wanted menu in the engine's top 5, and no answer
    contradicts its features (`wrong_belief_inference`: RL 67%, decision tree 40% in
    `in_menu`).
  - The pool is about five times the 2026-10-20 campus menu (104 dishes). After 8 answers
    the wanted menu's median rank is about 20 for the decision tree and 36 for RL.
- **RL's confidence does not predict acceptance.** Its most confident fifth of first
  proposals was accepted 2.7% of the time in `in_menu`. It asks its highest-valued question
  about 40% of the time, because it samples its questions, and opens with "korean" 93–98%
  of the time.
- **Limitation:** on 12/08 the live server had uncommitted edits in the decision tree
  (`engine.py`, `planning.py`). The run used the committed decision tree. RL is unaffected.

### 2026-10-20

100 scenarios on the 2026-10-20 lunch menu (104 dishes), both engines 3 times each (600
sessions), 20-question limit, decision tree `preference`, LLM engine
`google/gemini-3.5-flash-lite`, simulated user `openai:gpt-6-luna`. Full report:
`engine_benchmark_results/2026-10-20/report.md`; a one-page summary with plots:
`engine_benchmark_results/2026-10-20/benchmark_report.md`.

The sessions were played at `e1eeeae`, a commit from before this branch's history was
reorganized. The code that plays sessions has only been refactored since: the engine and
simulated-user prompt ids match this branch (`dbd8e5d890d8`, `45d1d4125724`), and the
acceptance rule gives the same verdict on every scenario's candidates. The report and the
plots are regenerated from the saved sessions by this branch's code. One difference remains:
those sessions asked the engine for one more turn after the fifth rejection, so the LLM
engine's latency and cost include an unused decision in each session the user gave up on
(158 sessions, about 1.2 s and $0.001 each; 4.3% of its latency and 4.4% of its cost).

| Situation | First pick (exact), DT / LLM | Success, DT / LLM | Questions, DT / LLM | Latency p50, DT / LLM | LLM cost / session |
|---|---|---|---|---|---|
| `in_menu` | 40.0% (32.5%) / 26.7% (20.8%) | 64.2% / 43.3% | 10.2 / 8.2 | 36 ms / 16.2 s | $0.0127 |
| `multiple` | 31.7% (6.7%) / 38.3% (21.7%) | 30.0% / 38.3% | 9.2 / 7.9 | 46 ms / 15.0 s | $0.0121 |
| `not_in_menu` | 5.0% / 8.3% | - | 14.8 / 8.9 | 61 ms / 18.8 s | $0.0149 |
| `close_alternative` | 26.7% / 15.0% | 63.3% / 46.7% | 10.4 / 7.8 | 42 ms / 15.9 s | $0.0124 |

Success: the final menu is a wanted menu by the name rule (not defined when it is not
served). The decision tree costs nothing.

Findings:

- Neither engine reaches the 50% first-pick goal in any situation.
- `in_menu`: the decision tree is better. First pick (exact) clears the no-question
  baseline by 32.5 points (LLM engine: 20.0), and it ends on the wanted menu more often
  (LLM - DT: -20.8 points [-32.5, -10.0]).
- `multiple`: the LLM engine is better (first pick exact 21.7% vs 6.7%), but no
  difference is significant with 20 scenarios. The decision tree's exact first pick is
  below its own no-question baseline.
- `not_in_menu`: both engines rarely find a substitute the simulated user takes (5% and
  8%); 83-88% of these sessions end with the user giving up. The decision tree asks 5.9
  more questions here.
- `close_alternative`: the decision tree's first pick is 11.7 points higher, not
  significant (LLM - DT: [-31.7, +6.7]).
- The LLM engine asks 1.3-5.9 fewer questions in every situation (all significant), but it
  also proposes more and gives up more often (in `in_menu` 45.8% vs 21.7%). Questions plus
  proposals (interactions) differ significantly only in `not_in_menu`, so "fewer questions"
  is not "less effort for the user".
- The LLM engine takes 15-19 s per session against 36-61 ms, and is less stable over
  repeats (same final menu 45-90% against 58-93%). 2 of 300 LLM sessions used a fallback;
  33 of its 3,709 decisions needed a second attempt.
