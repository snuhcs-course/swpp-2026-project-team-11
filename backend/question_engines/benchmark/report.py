# AI-generated: written with Claude (Anthropic) and reviewed by the team.
"""Turn session results into report.md, summary.json and one folder per section. No LLM call.
sessions.csv, questions.csv and proposals.csv hold one row per session, question and
proposal, for finding what went wrong.

Every figure is per situation: the situations measure different things (a served menu,
a substitute), so a mean over them means nothing. plots.py draws them into plots/.
Engines are those that played, in STUDY_ENGINES order; comparisons take the second minus the
first (RL - decision tree, or LLM - decision tree for the 2026-10-20 run).

    0_criteria/        the pass criteria per engine and situation, the run's validity and the
                       decision rule for the app's default engine (fixed before the run: PLAN.md)
    1_main_metrics/    questions, first pick, latency and cost per session
    2_baselines/       first pick against proposing without a question, a random dish
                       and the other engine
    3_situations/      success, giving up and similarity, also by user certainty
    4_paired_tests/    the second engine minus the first on the same scenarios
    5_latency_and_cost/ latency percentiles, LLM calls, tokens, cost, fallbacks, errors,
                       the simulated user's calls and tokens
    6_stability/       each engine over repeats of one scenario
    7_recommend_now/   what "recommend now" would give after k questions
    8_similarity/      similarity of accepted and rejected proposals (not-served threshold)
    9_user_study/      sessions played by people on every engine (also the RL policy), by
                       situation and self-reported certainty, satisfaction, the simulated user vs people
    10_decisions/      why the engines asked and proposed as they did (decisions.py), with example traces

Sessions with an LLM fallback are counted in every section and reported apart in 1.
"""

from __future__ import annotations

import csv
import json
import pathlib
import statistics
from collections import Counter, defaultdict

import numpy as np

from . import CERTAINTY, ENGINES, REPEATS, SITUATIONS, STUDY_ENGINES, STUDY_ROUNDS, cost, decisions, engines_in, metrics, stats
from .simulator import ANSWER_IDS

# Pass criteria, fixed before the 2026-12-08 run (engine_benchmark_results/v3-2026-12-08/PLAN.md).
# P1-P4 per engine in each JUDGED situation, P5 in every situation.
JUDGED = decisions.SERVED  # not_in_menu is reported, not judged: nothing served is what the user named
GOAL_FIRST_PICK = 0.5      # P1: first-pick acceptance the app aims at
GOAL_OVER_BASELINE = 0.15  # P2: first pick (exact) this far above each baseline, its 95% interval above 0
GOAL_QUESTIONS = 8         # P3: median questions before the first proposal, at most
GOAL_SUCCESS = 0.70        # P4: sessions ending on a wanted menu, at least
GOAL_STEP_P95_MS = 1000    # P5: engine time per step, p95, at most
MAX_USER_ERRORS = 0.01     # validity: simulated-user errors, at most; engine errors must be 0
DEFAULT_ENGINE, ALTERNATIVE = "rl", "decision_tree"
SWITCH_SITUATIONS = 2      # switch the default when it is significantly worse in this many JUDGED situations
TOLERANCE = 1e-9  # a result exactly at a goal meets it despite floating-point error
TAUS = (0.70, 0.75, 0.80, 0.85, 0.90, 0.95)
DIRECTION = {"yes": 2, "probably_yes": 2, "any": 1, "unknown": 1, "probably_no": 0, "no": 0}


def _values(rows, key):
    return [row[key] for row in rows if row.get(key) is not None]


def _mean(rows, key):
    values = [float(v) for v in _values(rows, key)]
    return statistics.fmean(values) if values else None


def _fmt(value, kind="num"):
    if value is None or (isinstance(value, float) and np.isnan(value)):
        return "-"
    if kind == "rate":
        return f"{value:.1%}"
    if kind == "usd":
        return f"${value:.5f}"
    if kind == "int":
        return f"{value:,.0f}"
    return f"{value:.3f}" if isinstance(value, float) and abs(value) < 10 else f"{value:,.1f}"


def _group(rows, *keys):
    groups = defaultdict(list)
    for row in rows:
        groups[tuple(row[k] for k in keys)].append(row)
    return groups


def _order(key):
    ranks = {**{s: i for i, s in enumerate(SITUATIONS)}, **{c: i for i, c in enumerate(CERTAINTY)},
             **{e: i for i, e in enumerate(STUDY_ENGINES)}}
    return tuple(ranks.get(part, 99) if not isinstance(part, int) else part for part in key)


def _sorted_groups(rows, *keys):
    return sorted(_group(rows, *keys).items(), key=lambda kv: _order(kv[0]))


def main_metrics(sessions):
    """The four main metrics of a group of sessions in one situation."""
    accepted = [r for r in sessions if r["outcome"] == "accepted"]
    latency = _values(sessions, "engine_ms")
    return {"sessions": len(sessions), "questions": _mean(sessions, "questions"),
            "questions_to_accept": _mean(accepted, "questions"),
            "first_pick": _mean(sessions, "first_guess_accepted"),
            "first_pick_exact": _mean(sessions, "first_guess_exact"),
            "latency_ms_p50": cost.percentile(latency, 50), "latency_ms_p95": cost.percentile(latency, 95),
            "cost_usd": _mean(sessions, "cost_usd")}


MAIN_HEADER = ["sessions", "questions / session", "questions to accept", "first pick", "first pick (exact)",
               "latency p50 (ms)", "latency p95 (ms)", "cost / session"]


def _main_row(m):
    return [m["sessions"], _fmt(m["questions"]), _fmt(m["questions_to_accept"]), _fmt(m["first_pick"], "rate"),
            _fmt(m["first_pick_exact"], "rate"), _fmt(m["latency_ms_p50"]), _fmt(m["latency_ms_p95"]),
            _fmt(m["cost_usd"], "usd")]


def section_main(sessions):
    summary, rows = defaultdict(dict), []
    for (situation, engine), group in _sorted_groups(sessions, "situation", "engine"):
        m = summary[situation][engine] = main_metrics(group)
        rows.append([situation, engine, *_main_row(m),
                     "-" if m["first_pick"] is None else ("yes" if m["first_pick"] >= GOAL_FIRST_PICK else "no")])
    fallback = [[situation, "with a fallback" if flag else "without", *_main_row(main_metrics(group))]
                for (situation, flag), group in _sorted_groups([r for r in sessions if r["engine"] == "llm"],
                                                               "situation", "fallback")]
    lines = ["questions / session: over every session; questions to accept: over accepted sessions.",
             "first pick: the user accepted the first proposal (a wanted menu or a kind of it, or the simulated "
             "user would take it). first pick (exact): the first proposal was a wanted menu or a kind of it by "
             "the name rule alone (not defined when the wanted menu is not served). The gap is what the "
             "simulated user took in place of the named dish.",
             "Latency: engine time per session (the user's time is not counted). Cost: what OpenRouter charged "
             "the LLM engine per session.",
             f"Goal: first pick >= {GOAL_FIRST_PICK:.0%} (and {GOAL_OVER_BASELINE:.0%} above the baselines, "
             "section 2)."]
    tables = [("main.csv", "Per situation", ["situation", "engine", *MAIN_HEADER,
                                             f"first pick >= {GOAL_FIRST_PICK:.0%}"], rows, 20)]
    if fallback:
        tables.append(("main_llm_fallback.csv", "LLM engine sessions with and without a fallback",
                       ["situation", "LLM sessions", *MAIN_HEADER], fallback, 10))
    return {"title": "1. Main metrics", "lines": lines, "tables": tables, "summary": summary}


def _per_scenario(sessions, engine, key):
    """{scenario: mean of `key` over the engine's repeats}."""
    out = {}
    for (scenario,), rows in _group([s for s in sessions if s["engine"] == engine], "scenario").items():
        value = _mean(rows, key)
        if value is not None:
            out[scenario] = value
    return out


def baseline_rows(sessions):
    rows, summary = [], []
    engines = engines_in(sessions)
    for (situation,), judged in _sorted_groups(sessions, "situation"):
        for engine in engines:
            mine = _per_scenario(judged, engine, "first_guess_exact")
            if not mine:  # not served: first pick (exact) and the baselines are not defined
                continue
            others = [(e, _per_scenario(judged, e, "first_guess_exact")) for e in engines if e != engine]
            for name, values in (("no question", _per_scenario(judged, engine, "no_question_pick")),
                                 ("random dish", _per_scenario(judged, engine, "random_pick")), *others):
                shared = sorted(mine.keys() & values.keys())
                if not shared:
                    continue
                ours = statistics.fmean(mine[s] for s in shared)
                theirs = statistics.fmean(values[s] for s in shared)
                ratio = ours / theirs - 1 if theirs else None
                points_met = ours - theirs >= GOAL_OVER_BASELINE - TOLERANCE
                ratio_met = ratio is not None and ratio >= GOAL_OVER_BASELINE - TOLERANCE
                low, high = stats.bootstrap_ci([mine[s] - values[s] for s in shared])
                rows.append([situation, engine, name, len(shared), _fmt(ours, "rate"), _fmt(theirs, "rate"),
                             f"{(ours - theirs) * 100:+.1f}", f"[{low * 100:+.1f}, {high * 100:+.1f}]",
                             "-" if ratio is None else f"{ratio:+.0%}", "yes" if points_met else "no",
                             "yes" if ratio_met else "no"])
                summary.append({"situation": situation, "engine": engine, "baseline": name, "scenarios": len(shared),
                                "first_pick": ours, "baseline_first_pick": theirs, "points": ours - theirs,
                                "ci": [low, high], "ratio": ratio})
    return rows, summary


def section_baselines(sessions):
    rows, summary = baseline_rows(sessions)
    title = "2. Baselines"
    if not rows:
        return {"title": title, "skipped": "No session where the wanted menu is served."}
    return {"title": title, "summary": summary, "lines": [
        "First pick (exact) against three baselines in each situation whose wanted menu is served: a "
        "baseline is judged by the name rule only, so the engines are too.",
        "no question: the same engine's \"recommend now\" before any question; random dish: the chance "
        "that a dish picked at random is accepted; and the other engine.",
        "Each scenario counts once (each engine's repeats averaged). The goal is "
        f"+{GOAL_OVER_BASELINE * 100:.0f} points or +{GOAL_OVER_BASELINE:.0%} relative; both are shown."],
        "tables": [("baselines.csv", "First pick vs baselines",
                    ["situation", "engine", "baseline", "scenarios", "first pick (exact)", "baseline",
                     "diff (points)", "95% CI", "relative", f"+{GOAL_OVER_BASELINE * 100:.0f} points",
                     f"+{GOAL_OVER_BASELINE:.0%}"], rows, 20)]}


def situation_rows(sessions, by):
    out = []
    for key, rows in _sorted_groups(sessions, *by):
        out.append([*key, len(rows), _fmt(_mean(rows, "success"), "rate"),
                    _fmt(_mean(rows, "first_guess_accepted"), "rate"), _fmt(_mean(rows, "interactions")),
                    _fmt(statistics.fmean(r["outcome"] == "gave_up" for r in rows), "rate"),
                    _fmt(_mean(rows, "similarity")), _fmt(_mean(rows, "regret")), _fmt(_mean(rows, "rank"))])
    return out


SITUATION_HEADER = ["sessions", "success", "first pick", "interactions", "gave up", "similarity", "regret", "rank"]


def section_situations(sessions):
    return {"title": "3. Situations", "lines": [
        "success: the final menu is a wanted menu or a kind of it (not defined when the wanted menu is not "
        "served; see similarity and section 8). close_alternative: only the wanted menu counts, not its "
        "close alternative.",
        "similarity: 1 - mean feature difference to the closest wanted menu; regret: how much closer the best "
        "candidate was; rank: share of candidates farther away (1 = closest).",
        "Certainty blurs 0% (high), 15% (medium) or 30% (low) of the answers, the same way for both engines."],
        "tables": [("situations.csv", "By situation", ["situation", "engine", *SITUATION_HEADER],
                    situation_rows(sessions, ("situation", "engine")), 20),
                   ("situations_by_certainty.csv", "By situation and user certainty",
                    ["situation", "certainty", "engine", *SITUATION_HEADER],
                    situation_rows(sessions, ("situation", "certainty", "engine")), 30)]}


def paired(sessions, situation, engines, summary=None):
    """[(situation, metric, n, first, second, second - first, ci, wilcoxon p, mcnemar p)] on the
    situation's scenarios both `engines` played."""
    first, second = engines
    rows = [s for s in sessions if s["situation"] == situation]
    per = defaultdict(lambda: defaultdict(list))
    for row in rows:
        per[row["scenario"]][row["engine"]].append(row)
    out = []
    for metric, binary in (("first_guess_accepted", True), ("first_guess_exact", True), ("questions", False),
                           ("engine_ms", False), ("cost_usd", False), ("success", True), ("interactions", False),
                           ("similarity", False)):
        pairs = []
        for engines in per.values():
            if len(engines) < 2:
                continue
            a, b = _mean(engines[first], metric), _mean(engines[second], metric)
            if a is not None and b is not None:
                pairs.append((a, b))
        if not pairs:
            continue
        diffs = [b - a for a, b in pairs]
        low, high = stats.bootstrap_ci(diffs)
        p_wilcoxon = p_mcnemar = None
        if binary:  # repeat means of a yes/no metric are heavily tied, so no Wilcoxon
            only_first = sum(a >= 0.5 and b < 0.5 for a, b in pairs)
            only_second = sum(b >= 0.5 and a < 0.5 for a, b in pairs)
            p_mcnemar = stats.mcnemar(only_first, only_second)
        else:
            p_wilcoxon = stats.wilcoxon(diffs)
        out.append([situation, metric, len(pairs), _fmt(statistics.fmean(p[0] for p in pairs)),
                    _fmt(statistics.fmean(p[1] for p in pairs)), _fmt(statistics.fmean(diffs)),
                    f"[{_fmt(low)}, {_fmt(high)}]", _fmt(p_wilcoxon), _fmt(p_mcnemar)])
        if summary is not None:
            summary.append({"situation": situation, "metric": metric, "diff": statistics.fmean(diffs),
                            "ci": [low, high]})
    return out


def section_paired(sessions):
    engines = engines_in(sessions)
    title = "4. Paired tests"
    if len(engines) != 2:
        return {"title": title, "skipped": "Paired tests need exactly two engines."}
    summary = []
    rows = [row for situation in SITUATIONS for row in paired(sessions, situation, engines, summary)]
    if not rows:
        return {"title": title, "skipped": "No scenario was played by both engines."}
    first, second = engines
    return {"title": title, "summary": {"engines": list(engines), "rows": summary}, "lines": [
        f"{second} - {first} per scenario, each engine's mean over its repeats; positive = {second} is "
        "higher. 95% bootstrap interval; McNemar p for yes/no metrics, Wilcoxon signed-rank p for the others."],
        "tables": [("paired.csv", "Paired comparison", ["situation", "metric", "pairs", first, second,
                                                        "diff", "95% CI", "Wilcoxon p", "McNemar p"], rows, 40)]}


def section_latency_cost(records):
    figures = {situation: cost.summary([r for r in records if r["situation"] == situation])
               for situation in SITUATIONS}
    rows = [[situation, engine, f["sessions"], _fmt(f["session_ms_p50"]), _fmt(f["session_ms_p95"]),
             _fmt(f["step_ms_p50"]), _fmt(f["step_ms_p95"]), _fmt(f["llm_calls"]), _fmt(f["input_tokens"], "int"),
             _fmt(f["output_tokens"], "int"), _fmt(f["cost_usd"], "usd"), _fmt(f["cost_usd_p95"], "usd"),
             _fmt(f["fallback_rate"], "rate"), _fmt(f["error_rate"], "rate"), _fmt(f["user_error_rate"], "rate"),
             f["recommend_now_calls"],
             _fmt(f["recommend_now_cost_usd"], "usd")]
            for situation, per_engine in figures.items() for engine, f in per_engine.items()]
    overhead = [[situation, engine, f["simulator_calls"], _fmt(f["simulator_input_tokens"], "int"),
                 _fmt(f["simulator_output_tokens"], "int")]
                for situation, per_engine in figures.items() for engine, f in per_engine.items()]
    return {"title": "5. Latency and cost", "summary": figures, "lines": [
        "Engine time only. LLM calls (every attempt, retries included), tokens and cost are the engine's own, "
        "as OpenRouter reported them; \"recommend now\" copies are benchmark overhead and counted apart (totals)."],
        "tables": [("latency_cost.csv", "Per situation",
                    ["situation", "engine", "sessions", "session ms p50", "p95", "step ms p50", "p95", "LLM calls",
                     "input tokens", "output tokens", "cost / session", "cost p95", "sessions with a fallback",
                     "engine errors", "simulated-user errors", "recommend-now calls", "recommend-now cost"], rows, 10),
                   ("simulator_usage.csv", "Simulated user (benchmark overhead, totals)",
                    ["situation", "engine", "calls", "input tokens", "output tokens"], overhead, 10)]}


def section_stability(sessions):
    out = []
    for (situation, engine), played in _sorted_groups(sessions, "situation", "engine"):
        groups = [rows for rows in _group(played, "scenario").values() if len(rows) > 1]
        if not groups:
            continue
        same_food, same_outcome, spread = [], [], []
        for rows in groups:
            finals = [r.get("final") for r in rows]
            pairs = [(a, b) for i, a in enumerate(finals) for b in finals[i + 1:]]
            same_food.append(statistics.fmean(a == b for a, b in pairs))
            outcomes = [r["success"] if r["success"] is not None else r["outcome"] for r in rows]
            same_outcome.append(len(set(outcomes)) == 1)
            spread.append(statistics.pstdev(r["questions"] or 0 for r in rows))
        out.append([situation, engine, len(groups), len(groups[0]), _fmt(statistics.fmean(same_food), "rate"),
                    _fmt(statistics.fmean(same_outcome), "rate"), _fmt(statistics.fmean(spread))])
    title = "6. Stability"
    if not out:
        return {"title": title, "skipped": "No scenario was played more than once."}
    return {"title": title, "lines": ["The same scenario played several times."],
            "tables": [("stability.csv", "Over repeats", ["situation", "engine", "scenarios", "repeats",
                                                         "same final menu", "same outcome", "questions SD"], out, 10)]}


def section_recommend_now(points):
    title = "7. Recommend now"
    if not points:
        return {"title": title, "skipped": "No \"recommend now\" checks."}
    rows = [[situation, engine, k, len(group), _fmt(_mean(group, "success"), "rate"), _fmt(_mean(group, "similarity"))]
            for (situation, engine, k), group in _sorted_groups(points, "situation", "engine", "k")]
    return {"title": title, "lines": [
        "What the engine would have proposed if the user had stopped answering after k questions."],
        "tables": [("recommend_now.csv", "After k questions", ["situation", "engine", "k", "sessions", "success",
                                                               "similarity"], rows, 40)]}


def section_similarity(sessions, proposals):
    title = "8. Similarity"
    if not proposals:
        return {"title": title, "skipped": "No proposal with features to compare."}
    rows = []
    for (situation, accepted), group in sorted(_group(proposals, "situation", "accepted").items(),
                                               key=lambda kv: _order(kv[0][:1]) + (kv[0][1],)):
        values = _values(group, "similarity")
        rows.append([situation, "accepted" if accepted else "rejected", len(values),
                     *[_fmt(cost.percentile(values, q)) for q in (10, 25, 50, 75, 90)]])
    thresholds = []
    for engine in engines_in(sessions):
        group = [s for s in sessions if s["engine"] == engine and s["situation"] == "not_in_menu"]
        if group:
            thresholds.append([engine, len(group), *[_fmt(statistics.fmean((r["similarity"] or 0) >= tau
                                                                           for r in group), "rate") for tau in TAUS]])
    tables = [("similarity.csv", "Similarity of proposals to the wanted menu, by verdict (percentiles)",
               ["situation", "verdict", "proposals", "p10", "p25", "p50", "p75", "p90"], rows, 20)]
    if thresholds:
        tables.append(("thresholds.csv", "Share of not-served sessions whose final menu reaches each threshold",
                       ["engine", "sessions", *[f">= {t:.2f}" for t in TAUS]], thresholds, 5))
    return {"title": title, "lines": ["For choosing the similarity that counts as a success when the wanted menu "
                                      "is not served."], "tables": tables, "plot": ("similarity.png", proposals)}


CRITERIA_HEADER = ["situation", "engine", "P1 first pick", "P2 points over no question / random [CI low]",
                   "P3 median questions to first proposal", "P4 success", "P5 step p95 (ms)", "verdict"]


def _check(value, ok, kind="num"):
    return f"{_fmt(value, kind)} ({'pass' if ok else 'FAIL'})"


def validity(records, expected):
    """Whether the run can be judged: exactly the frozen plan's sessions (`expected`, its scenario x engine
    x repeat keys), no engine error, simulated-user errors at most MAX_USER_ERRORS. [(check, value, ok)]"""
    played = Counter((r["scenario"], r["engine"], r["repeat"]) for r in records)
    missing = len(expected - set(played))
    extra = sum(n for key, n in played.items() if key not in expected) + sum(
        n - 1 for key, n in played.items() if key in expected and n > 1)
    engine_errors = sum(r["outcome"] == "error" and r.get("error_source") != "user" for r in records)
    user_errors = sum(r.get("error_source") == "user" for r in records) / max(len(records), 1)
    return [("every planned scenario x engine x repeat played once",
             f"{len(expected) - missing} of {len(expected)}, {extra} extra", missing == 0 and extra == 0),
            ("engine errors", engine_errors, engine_errors == 0),
            (f"simulated-user errors (at most {MAX_USER_ERRORS:.0%})", f"{user_errors:.1%}",
             user_errors <= MAX_USER_ERRORS)]


def section_criteria(sessions, records, baselines, paired_summary, expected):
    """The pass criteria per situation and engine; verdicts and the default engine only for a valid run."""
    engines = engines_in(sessions)
    valid = validity(records, expected)
    is_valid = all(ok for _, _, ok in valid)
    mark = lambda value, ok, kind="num": _check(value, ok, kind) if is_valid else _fmt(value, kind)
    latency = {situation: cost.summary([r for r in records if r["situation"] == situation]) for situation in SITUATIONS}
    rows, verdicts = [], defaultdict(dict)
    for situation in SITUATIONS:
        for engine in engines:
            group = [r for r in sessions if r["situation"] == situation and r["engine"] == engine]
            if not group:
                continue
            cells, passed = [], []
            if situation in JUDGED:
                first = _mean(group, "first_guess_accepted")
                over = {b["baseline"]: b for b in baselines if b["situation"] == situation and b["engine"] == engine
                        and b["baseline"] in ("no question", "random dish")}
                above = len(over) == 2 and all(b["points"] >= GOAL_OVER_BASELINE - TOLERANCE and b["ci"][0] > 0
                                               for b in over.values())
                to_first = _values(group, "questions_to_first_proposal")
                median = float(np.median(to_first)) if to_first else None
                success = _mean(group, "success")
                checks = [(first, first is not None and first >= GOAL_FIRST_PICK - TOLERANCE, "rate"),
                          (None, above, None),
                          (median, median is not None and median <= GOAL_QUESTIONS, "num"),
                          (success, success is not None and success >= GOAL_SUCCESS - TOLERANCE, "rate")]
                for value, ok, kind in checks:
                    passed.append(ok)
                    cells.append(mark(value, ok, kind) if kind else
                                 " / ".join(f"{(b['points']) * 100:+.1f} [{b['ci'][0] * 100:+.1f}]"
                                            for b in over.values())
                                 + (f" ({'pass' if ok else 'FAIL'})" if is_valid else ""))
            else:
                cells = ["-"] * 4
            p95 = latency[situation].get(engine, {}).get("step_ms_p95")
            ok = p95 is not None and p95 <= GOAL_STEP_P95_MS
            passed.append(ok)
            cells.append(mark(p95, ok))
            verdicts[situation][engine] = all(passed)
            rows.append([situation, engine, *cells, ("pass" if all(passed) else "FAIL") if is_valid else "not judged"])
    lines = [f"P1 first-pick acceptance >= {GOAL_FIRST_PICK:.0%}; P2 first pick (exact) at least "
             f"{GOAL_OVER_BASELINE * 100:.0f} points above the no-question and the random baselines, the 95% "
             f"interval's lower bound (in brackets) above 0; P3 median questions before the first proposal <= "
             f"{GOAL_QUESTIONS}; P4 sessions ending on a wanted menu >= {GOAL_SUCCESS:.0%}: each in "
             f"{', '.join(JUDGED)}. P5 engine time per step p95 <= {GOAL_STEP_P95_MS} ms, in every situation.",
             "A situation passes for an engine when every criterion applied to it passes. Fixed before the run "
             "(PLAN.md); not_in_menu is reported in the other sections, not judged.",
             "Validity: " + "; ".join(f"{name}: {value} ({'ok' if ok else 'NOT MET'})" for name, value, ok in valid)
             + (". The run is valid." if is_valid else ". The run is NOT valid: no verdict is drawn from it.")]
    if not is_valid:
        return {"title": "0. Criteria", "lines": lines, "summary": {"valid": False},
                "tables": [("criteria.csv", "Criteria measured on an invalid run (no verdict)",
                            CRITERIA_HEADER, rows, 20)]}
    summary = {"valid": True, "verdicts": verdicts}
    if set(engines) == {DEFAULT_ENGINE, ALTERNATIVE}:
        rows_by = {r["situation"]: r for r in paired_summary if r["metric"] == "first_guess_accepted"}
        sign = 1 if engines.index(DEFAULT_ENGINE) == 1 else -1  # paired diffs are second - first
        worse = [s for s in JUDGED if s in rows_by and max(sign * x for x in rows_by[s]["ci"]) < 0]
        better = [s for s in JUDGED if s in rows_by and min(sign * x for x in rows_by[s]["ci"]) > 0]
        switch = len(worse) >= SWITCH_SITUATIONS
        summary["default_engine"] = ALTERNATIVE if switch else DEFAULT_ENGINE
        lines.append(f"Default engine: {DEFAULT_ENGINE}'s first pick is significantly below {ALTERNATIVE}'s "
                     f"(95% interval of the difference below 0) in {len(worse)} of {len(JUDGED)} judged situations"
                     f"{' (' + ', '.join(worse) + ')' if worse else ''}, and significantly above in {len(better)}"
                     f"{' (' + ', '.join(better) + ')' if better else ''}. Rule: switch when it is below in "
                     f"{SWITCH_SITUATIONS} or more. Recommendation: "
                     + (f"make {ALTERNATIVE} the default." if switch else f"keep {DEFAULT_ENGINE} as the default."))
    return {"title": "0. Criteria", "lines": lines, "summary": summary,
            "tables": [("criteria.csv", "Pass criteria per situation and engine", CRITERIA_HEADER, rows, 20)]}


def section_decisions(records, scenarios, index):
    title = "10. Decisions"
    explained = [r for r in records if any((s.get("state") or {}).get("rank") is not None
                                           or "confidence" in (s.get("state") or {}) for s in r.get("trace", []))]
    if not explained:
        return {"title": title, "skipped": "No session recorded the engine's decisions (the LLM engine gives none)."}
    order = lambda rows: sorted(rows, key=lambda row: _order(tuple(row[:2])) + tuple(row[2:3]))
    closeness = lambda scenario, food_id: index.closeness(scenario, index.foods[scenario["menu"]][food_id])
    failures, causes = decisions.failures(explained, scenarios, closeness)
    label = lambda scenario, food_id: index.foods[scenario["menu"]][food_id]["display_name"]
    rate = lambda rows, *at: [[_fmt(v, "rate") if i in at else v for i, v in enumerate(row)] for row in rows]
    return {"title": title, "lines": [
        "Where the wanted menu stood in each engine's proposal order (rank 1 = it would be proposed now), how "
        "confident the engine was when it proposed, how it chose its questions, why first proposals failed "
        "(one cause each, checked in this order: " + "; ".join(f"{k}: {v}" for k, v in decisions.CAUSES.items())
        + "), and whether the simulated user's answers agree with the extracted features.",
        "Example traces of the failures, chosen by scenario ID only: `10_decisions/examples.md`."],
        "files": [("examples.md", decisions.examples(causes, scenarios, label))],
        "tables": [("trajectory.csv", "Rank of the wanted menu after k answers (served situations)",
                    ["situation", "engine", "k", "sessions", "median rank", "ranked first"],
                    rate(order(decisions.trajectory(explained, scenarios)), 5), 60),
                   ("calibration.csv", "Confidence at the first proposal (quintiles per engine) and acceptance",
                    ["situation", "engine", "quintile", "confidence", "proposals", "accepted"],
                    rate(order(decisions.calibration(explained, scenarios)), 5), 40),
                   ("questions.csv", "How questions and proposals were decided",
                    ["situation", "engine", "questions", "proposals", "first questions", "detail"],
                    order(decisions.questions(explained)), 10),
                   ("failures.csv", "Causes of rejected first proposals",
                    ["situation", "engine", "cause", "failures", "share", "with a blurred answer"],
                    rate(order(failures), 4, 5), 40),
                   ("agreement.csv", "Simulated user's raw answers against the extracted features "
                    f"(feature >= {decisions.HIGH}: yes expected; <= {decisions.LOW}: no expected)",
                    ["situation", "answers", "yes expected", "answered yes-like", "no expected", "answered no-like",
                     "answered doesn't matter"], rate(decisions.agreement(explained, scenarios), 3, 5, 6), 5)]}


def simulator_agreement(checks):
    """Agreement between people and the simulator: answers to the same questions, verdicts on the same proposals."""
    pairs = [(c["human"], c["simulator"]) for c in checks if "question" in c
             and c["human"] in ANSWER_IDS and c["simulator"] in ANSWER_IDS]
    verdicts = [c["human"] == c["simulator"] for c in checks if "proposal" in c]
    if not pairs and not verdicts:
        return None
    out = {"n": len(pairs), "verdicts": len(verdicts),
           "same_verdict": statistics.fmean(verdicts) if verdicts else None}
    if pairs:
        out |= {"exact": statistics.fmean(h == s for h, s in pairs),
                "direction": statistics.fmean(DIRECTION[h] == DIRECTION[s] for h, s in pairs),
                "kappa": stats.weighted_kappa([DIRECTION[h] for h, _ in pairs], [DIRECTION[s] for _, s in pairs])}
    return out


def section_user_study(human, checks, index):
    title = "9. User study"
    agreement = simulator_agreement(checks)
    failed = sum(r["outcome"] == "error" for r in human)
    human = [r for r in human if r["outcome"] != "error"]  # played again by play_engine_session
    if not human and not agreement:
        return {"title": title, "skipped": "No sessions played by people (play_engine_session)."}
    lines, tables = [], []
    if human:
        rows = []
        for record in human:
            row = metrics.session(record, record["scenario_data"], index)
            row.update(tester=record.get("tester"), satisfaction=record.get("satisfaction"),
                       gave_up=record["outcome"] == "gave_up")
            rows.append(row)
        by_situation = [[situation, engine, len(group), len({r["tester"] for r in group}),
                         _fmt(_mean(group, "questions")), _fmt(_mean(group, "first_guess_accepted"), "rate"),
                         _fmt(_mean(group, "first_guess_exact"), "rate"), _fmt(_mean(group, "no_question_pick"), "rate"),
                         _fmt(_mean(group, "random_pick"), "rate"), _fmt(_mean(group, "success"), "rate"),
                         _fmt(_mean(group, "gave_up"), "rate"), _fmt(cost.percentile(_values(group, "engine_ms"), 50)),
                         _fmt(_mean(group, "cost_usd"), "usd"), _fmt(_mean(group, "satisfaction"))]
                        for (situation, engine), group in _sorted_groups(rows, "situation", "engine")]
        by_certainty = [[situation, certainty, engine, len(group), _fmt(_mean(group, "first_guess_accepted"), "rate"),
                         _fmt(_mean(group, "success"), "rate"), _fmt(_mean(group, "satisfaction"))]
                        for (situation, certainty, engine), group
                        in _sorted_groups(rows, "situation", "certainty", "engine")]
        testers = sorted({r["tester"] for r in rows})
        rounds = defaultdict(set)
        for r in rows:
            rounds[r["tester"], r["scenario"]].add(r["engine"])
        complete = sum(engines >= set(STUDY_ENGINES) for engines in rounds.values())
        lines.append(f"{len(testers)} testers, {complete} complete rounds (a wish played on every engine: "
                     f"{', '.join(STUDY_ENGINES)}); {STUDY_ROUNDS} rounds per tester, one per situation. "
                     "The engine was hidden; satisfaction is the 1-5 survey answer after each session.")
        lines.append("Certainty is what the tester said about their wish; their answers are not blurred. Proposals "
                     "are judged as the simulated user's: the picked menus by the rule, only the picked menu next to "
                     "a close alternative, the person otherwise. The goal is the simulated benchmark's: first pick "
                     f">= {GOAL_FIRST_PICK:.0%} and {GOAL_OVER_BASELINE:.0%} above the no-question and random picks.")
        if failed:
            lines.append(f"{failed} sessions that ended in an error are left out (they are played again).")
        tables.append(("user_study.csv", "Sessions played by people",
                       ["situation", "engine", "sessions", "testers", "questions / session", "first pick",
                        "first pick (exact)", "no-question pick", "random pick", "success", "gave up",
                        "latency p50 (ms)", "cost / session",
                        "satisfaction (1-5)"], by_situation, 15))
        tables.append(("user_study_certainty.csv", "Sessions played by people, by self-reported certainty",
                       ["situation", "certainty", "engine", "sessions", "first pick", "success",
                        "satisfaction (1-5)"], by_certainty, 40))
    if agreement and agreement["n"]:
        lines.append(f"The simulated user answered the {agreement['n']} questions people answered: same answer "
                     f"{agreement['exact']:.1%}, same direction (yes / neutral / no) {agreement['direction']:.1%}, "
                     f"weighted kappa {agreement['kappa']:.2f}.")
    if agreement and agreement["verdicts"]:
        lines.append(f"On the {agreement['verdicts']} proposals people judged themselves, "
                     f"the simulated user gave the same verdict {agreement['same_verdict']:.1%} of the time.")
    return {"title": title, "lines": lines, "tables": tables, "summary": {"simulator_agreement": agreement}}


def _plot(proposals, path):
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt

    figure, axes = plt.subplots(1, len(SITUATIONS), figsize=(16, 3.2), squeeze=False)
    bins = np.linspace(0.4, 1.0, 25)
    for axis, situation in zip(axes[0], SITUATIONS):
        for accepted, color in ((True, "#4c72b0"), (False, "#dd8452")):
            values = [p["similarity"] for p in proposals if p["situation"] == situation and p["accepted"] == accepted
                      and p["similarity"] is not None]
            axis.hist(values, bins=bins, alpha=0.7, color=color, label="accepted" if accepted else "rejected")
        axis.set_title(situation, fontsize=10)
        axis.set_xlabel("similarity to the wanted menu")
    axes[0][0].legend()
    figure.tight_layout()
    figure.savefig(path, dpi=110)
    plt.close(figure)


def section_dir(title) -> str:
    """"1. Main metrics" -> "1_main_metrics"."""
    number, _, name = title.partition(". ")
    return f"{number}_{name.lower().replace(' ', '_')}"


def _table(header, rows):
    return ["| " + " | ".join(header) + " |", "|" + "---|" * len(header),
            *("| " + " | ".join(str(c) for c in row) + " |" for row in rows)]


def write(scenario_data, records, output_dir, human=None, checks=None, plots=True, engines=ENGINES,
          repeats=REPEATS) -> pathlib.Path:
    """The report. `engines` and `repeats` are the frozen plan the sessions are checked against."""
    output = pathlib.Path(output_dir)
    output.mkdir(parents=True, exist_ok=True)
    index = metrics.MenuIndex(scenario_data)
    scenarios = {s["id"]: s for s in scenario_data["scenarios"]}
    records = [r for r in records if r["scenario"] in scenarios]
    sessions, questions, proposals, points = [], [], [], []
    for record in records:
        scenario = scenarios[record["scenario"]]
        row = metrics.session(record, scenario, index)
        row["final"] = record.get("final_food_id")
        sessions.append(row)
        questions += metrics.questions(record)
        proposals += metrics.proposals(record, scenario, index)
        points += metrics.anytime(record, scenario, index)

    study = section_user_study(human or [], checks or [], index)
    if records:
        baselines, paired_tests = section_baselines(sessions), section_paired(sessions)
        expected = {(s, e, r) for s in scenarios for e in engines for r in range(repeats)}
        results = [section_criteria(sessions, records, baselines.get("summary", []),
                                    (paired_tests.get("summary") or {}).get("rows", []), expected),
                   section_main(sessions), baselines, section_situations(sessions),
                   paired_tests, section_latency_cost(records), section_stability(sessions),
                   section_recommend_now(points), section_similarity(sessions, proposals), study,
                   section_decisions(records, scenarios, index)]
    else:  # only people's sessions so far
        results, plots = [study], False
    engines = engines_in(records)
    per_engine = ", ".join(f"{e} {sum(r['engine'] == e for r in records)}" for e in engines)
    text = [f"# Question engine benchmark: {' vs '.join(engines)}", "",
            f"{len(scenarios)} scenarios on {len(scenario_data['menus'])} menus, {len(records)} sessions "
            f"({per_engine}), {len(human or [])} sessions played by people.", ""] if records else \
           ["# Question engine user study", "", f"{len(human or [])} sessions played by people on "
            f"{len(scenario_data['menus'])} menus; no simulated sessions yet.", ""]
    for result in results:
        text += [f"## {result['title']}", ""]
        if "skipped" in result:
            text += [f"Skipped: {result['skipped']}", ""]
            continue
        folder = section_dir(result["title"])
        (output / folder).mkdir(exist_ok=True)
        text += [f"- {line}" for line in result["lines"]] + [""]
        if plots and "plot" in result:
            name, data = result["plot"]
            _plot(data, output / folder / name)
            text += [f"![{result['title']}]({folder}/{name})", ""]
        for file_name, lines in result.get("files", []):
            (output / folder / file_name).write_text("\n".join(lines) + "\n", encoding="utf-8")
        for file_name, title, header, rows, shown in result["tables"]:
            with open(output / folder / file_name, "w", encoding="utf-8-sig", newline="") as f:
                csv.writer(f).writerows([header, *rows])
            more = f", first {shown} of {len(rows)}" if len(rows) > shown else ""
            text += [f"**{title}** (`{folder}/{file_name}`{more})", "", *_table(header, rows[:shown]), ""]
    for name, rows in (("sessions.csv", sessions), ("questions.csv", questions), ("proposals.csv", proposals)):
        if rows:
            with open(output / name, "w", encoding="utf-8-sig", newline="") as f:
                writer = csv.DictWriter(f, fieldnames=list(rows[0]))
                writer.writeheader()
                writer.writerows(rows)
    if plots:
        from .plots import write as draw

        draw(output)
        text[2:2] = ["Plots by situation: `plots/` (first pick, outcomes, paired differences, questions / latency / "
                     "cost, first pick by certainty).", ""]
    summary = {"scenarios": len(scenarios), "sessions": len(records),
               **{section_dir(r["title"]): r["summary"] for r in results if "summary" in r}}
    (output / "summary.json").write_text(json.dumps(summary, ensure_ascii=False, indent=1, default=str) + "\n",
                                         encoding="utf-8")
    path = output / "report.md"
    path.write_text("\n".join(text), encoding="utf-8")
    return path
