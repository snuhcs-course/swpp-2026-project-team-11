"""Why the engines decided as they did, from the per-step states the harness records
(harness.explain). No LLM call. Served situations only where a wanted menu is needed.

- trajectory:  where the wanted menu stands in the engine's proposal order after k answers
               (rank 1 = it would be proposed now)
- calibration: the engine's confidence when it first proposed (decision tree: the preference
               fit of the menu it proposes; RL: its acceptance probability), in quintiles of
               each engine's own confidences, against how often that proposal was accepted
- questions:   how questions were chosen. RL: how often it asked the question it valued most,
               and one it valued at or below the question's cost (exploration), its probability
               of proposing at its proposals; decision tree: why it stopped asking
- causes:      one cause for each rejected first proposal (CAUSES, checked in order)
- agreement:   the simulated user's raw answers against the wanted menu's extracted features
- examples:    the first EXAMPLES failures of each engine, situation and cause, by scenario ID
"""

from __future__ import annotations

import statistics
from collections import Counter, defaultdict

import numpy as np

SERVED = ("in_menu", "multiple", "close_alternative")
SIMILAR = 0.95  # mean feature similarity; a single feature can still tell the menus apart
TOP = 5
HIGH, LOW = 0.7, 0.3  # an extracted feature this high (low) makes yes (no) the expected answer
YES, NO = {"yes", "probably_yes"}, {"no", "probably_no"}
CAUSES = {
    "cap": "the engine had to propose: the question limit, or RL's 20 answers and verdicts",
    "high_mean_similarity": f"the proposal's features are at least {SIMILAR} similar to a wanted menu's on "
                            "average: close overall, though a single feature can still differ",
    "early_stop": f"a wanted menu was ranked 2-{TOP} when the engine proposed: it stopped asking too early",
    "wrong_belief_conflict": f"no wanted menu in the top {TOP}, and a raw answer contradicts the wanted menus' "
                             "extracted features: the simulated user and the features disagree",
    "wrong_belief_inference": f"no wanted menu in the top {TOP}, and no answer contradicts the features: "
                              "the engine's own inference went wrong",
}
TRAJECTORY_K = (0, 1, 2, 4, 6, 8, 10)
EXAMPLES = 2


def _steps(record):
    """(answers given before the step, step) for every step of the trace."""
    answered = 0
    for step in record.get("trace", []):
        yield answered, step
        if "question" in step:
            answered += 1


def _first_proposal(record):
    return next(((k, step) for k, step in _steps(record) if "proposal" in step), (None, None))


def contradicts(answer, key, targets) -> bool:
    """A yes-like answer where every wanted menu is clearly without the feature, or a no-like one
    where some wanted menu clearly has it (a user happy with several says yes when one fits)."""
    values = [target["features"].get(key) for target in targets if target.get("features")]
    if not values or any(value is None for value in values):
        return False
    if answer in YES:
        return all(value <= LOW for value in values)
    return answer in NO and any(value >= HIGH for value in values)


def cause(record, scenario, closeness) -> dict | None:
    """The cause of a rejected first proposal in a served situation, or None."""
    if scenario["situation"] not in SERVED or record.get("first_guess_accepted") is not False:
        return None
    k, step = _first_proposal(record)
    state = step.get("state") or {}
    before = [s for _, s in _steps(record) if "question" in s][:k]
    blurred = any(s.get("blurred") for s in before)
    planning = state.get("planning") or {}
    if state.get("forced") or planning.get("reason") == "explicit_question_limit":
        name = "cap"
    elif (closeness(step["proposal"]) or 0) >= SIMILAR:
        name = "high_mean_similarity"
    elif state.get("rank") is not None and state["rank"] <= TOP:
        name = "early_stop"
    elif any(contradicts(s.get("raw") or s["answer"], s.get("question_id", "").removeprefix("q:"),
                         scenario["targets"]) for s in before):
        name = "wrong_belief_conflict"
    else:
        name = "wrong_belief_inference"
    return {"cause": name, "blurred": blurred, "rank": state.get("rank"), "questions": k}


def trajectory(records, scenarios):
    """[(situation, engine, k, sessions, median rank, share ranked first)] of served sessions."""
    ranks = defaultdict(list)
    for record in records:
        if scenarios[record["scenario"]]["situation"] not in SERVED:
            continue
        seen = {}
        for k, step in _steps(record):
            rank = (step.get("state") or {}).get("rank")
            if rank is not None:
                seen.setdefault(k, rank)
        for k in TRAJECTORY_K:
            if k in seen:
                ranks[record["situation"], record["engine"], k].append(seen[k])
    return [[situation, engine, k, len(values), float(np.median(values)), statistics.fmean(v == 1 for v in values)]
            for (situation, engine, k), values in ranks.items()]


def calibration(records, scenarios):
    """[(situation, engine, quintile, confidence range, proposals, accepted)] of first proposals."""
    rows = []
    by_engine = defaultdict(list)
    for record in records:
        _, step = _first_proposal(record)
        confidence = ((step or {}).get("state") or {}).get("confidence")
        if confidence is not None and scenarios[record["scenario"]]["situation"] in SERVED:
            by_engine[record["engine"]].append((record["situation"], confidence, bool(step["accepted"])))
    for engine, points in by_engine.items():
        edges = np.quantile([c for _, c, _ in points], np.linspace(0, 1, 6))
        for situation in SERVED:
            mine = [(c, a) for s, c, a in points if s == situation]
            for q in range(5):
                low, high = edges[q], edges[q + 1]
                inside = [a for c, a in mine if low <= c <= high and (q == 4 or c < high)]
                if inside:
                    rows.append([situation, engine, q + 1, f"{low:.3f}-{high:.3f}", len(inside), statistics.fmean(inside)])
    return rows


def questions(records):
    """Per engine and situation: how questions and proposals were decided (see the module docstring)."""
    rows = []
    groups = defaultdict(list)
    for record in records:
        groups[record["situation"], record["engine"]].append(record)
    for (situation, engine), group in groups.items():
        asked = [s["state"] for r in group for s in r.get("trace", []) if "question" in s and s.get("state")]
        proposed = [s["state"] for r in group for s in r.get("trace", []) if "proposal" in s and s.get("state")]
        first = Counter(next((s.get("question_id") for s in r.get("trace", []) if "question" in s), None)
                        for r in group)
        first.pop(None, None)
        top_first = ", ".join(f"{q.removeprefix('q:')} {n / max(sum(first.values()), 1):.0%}"
                              for q, n in first.most_common(3))
        if engine == "rl":
            chosen = [s["asked"] for s in asked if s.get("asked")]
            detail = {"asked the top-valued question": _share(c["gain_rank"] == 1 for c in chosen),
                      "asked a question valued <= its cost": _share(c["gain"] <= 0 for c in chosen),
                      "mean probability of the asked question": _mean(c["probability"] for c in chosen),
                      "mean probability of proposing, at its proposals": _mean(
                          s["propose_probability"] for s in proposed if s.get("propose_probability") is not None),
                      "proposals forced": _share(s.get("forced") for s in proposed)}
        elif engine == "decision_tree":
            reasons = Counter((s.get("planning") or {}).get("reason") for s in proposed)
            detail = {f"proposals: {reason}": n / len(proposed) for reason, n in reasons.items() if reason}
            detail["questions using two-question lookahead"] = _share(
                (s.get("planning") or {}).get("lookahead_used") for s in asked)
        else:
            detail = {}
        rows.append([situation, engine, len(asked), len(proposed), top_first,
                     "; ".join(f"{name} {_fmt(value)}" for name, value in detail.items())])
    return rows


def agreement(records, scenarios):
    """[(situation, answers, expected yes: share yes-like, expected no: share no-like, share any)] over
    distinct (scenario, question) pairs whose wanted menu (one target) has a clear feature."""
    seen = {}
    for record in records:
        scenario = scenarios[record["scenario"]]
        if len(scenario["targets"]) != 1 or not scenario["targets"][0].get("features"):
            continue
        features = scenario["targets"][0]["features"]
        for step in record.get("trace", []):
            value = features.get(step.get("question_id", "").removeprefix("q:"))
            if "question" in step and value is not None and (value >= HIGH or value <= LOW):
                seen[record["scenario"], step["question_id"]] = (scenario["situation"], value >= HIGH,
                                                                 step.get("raw") or step["answer"])
    rows = []
    for situation in ("in_menu", "not_in_menu", "close_alternative"):
        points = [(high, raw) for s, high, raw in seen.values() if s == situation]
        if points:
            yes = [raw for high, raw in points if high]
            no = [raw for high, raw in points if not high]
            rows.append([situation, len(points), len(yes), _share(r in YES for r in yes), len(no),
                         _share(r in NO for r in no), _share(r == "any" for _, r in points)])
    return rows


def failures(records, scenarios, closeness):
    """[(situation, engine, cause, failures, share of the engine's failures there, with a blurred answer)]
    and the per-session causes."""
    causes = []
    for record in records:
        scenario = scenarios[record["scenario"]]
        found = cause(record, scenario, lambda food_id: closeness(scenario, food_id))
        if found:
            causes.append({"record": record, **found})
    rows = []
    groups = defaultdict(list)
    for item in causes:
        groups[item["record"]["situation"], item["record"]["engine"]].append(item)
    for (situation, engine), group in groups.items():
        counts = Counter(item["cause"] for item in group)
        for name in CAUSES:
            if counts[name]:
                mine = [item for item in group if item["cause"] == name]
                rows.append([situation, engine, name, counts[name], counts[name] / len(group),
                             _share(item["blurred"] for item in mine)])
    return rows, causes


def examples(causes, scenarios, labels) -> list[str]:
    """Markdown traces of the first EXAMPLES failures of each engine, situation and cause."""
    picked = defaultdict(list)
    for item in sorted(causes, key=lambda i: (i["record"]["scenario"], i["record"]["repeat"])):
        key = (item["record"]["situation"], item["record"]["engine"], item["cause"])
        if len(picked[key]) < EXAMPLES:
            picked[key].append(item)
    lines = ["# Example decisions", "",
             f"The first {EXAMPLES} rejected first proposals of each situation, engine and cause, by scenario ID "
             "(no other selection). Each step: the question and the answer the engine got (the simulated "
             "user's raw answer when it was blurred), then where the wanted menu stood in the engine's order "
             "(rank), its confidence and, for RL, the asked question's value, its rank by value and its "
             "probability.", ""]
    for (situation, engine, name), items in sorted(picked.items()):
        lines += [f"## {situation} / {engine} / {name}", "", CAUSES[name], ""]
        for item in items:
            record = item["record"]
            scenario = scenarios[record["scenario"]]
            wanted = ", ".join(t["name"] for t in scenario["targets"])
            lines += [f"**{record['scenario']}** #{record['repeat']} ({record['certainty']} certainty), wants {wanted}", ""]
            for k, step in _steps(record):
                state = step.get("state") or {}
                where = f"rank {state.get('rank')}, confidence {state.get('confidence')}"
                if "question" in step:
                    raw = f" (raw {step['raw']})" if step.get("blurred") else ""
                    asked = state.get("asked") or (state.get("planning") or {})
                    why = (f"; value {asked['gain']}, value rank {asked['gain_rank']}, p {asked['probability']}"
                           if "gain_rank" in asked else f"; {asked.get('reason')}" if asked.get("reason") else "")
                    lines.append(f"{k + 1}. {step['question']} -> {step['answer']}{raw} [{where}{why}]")
                else:
                    verdict = "accepted" if step["accepted"] else "rejected"
                    reason = (state.get("planning") or {}).get("reason") or (
                        "forced" if state.get("forced") else f"p(propose) {state.get('propose_probability')}")
                    lines.append(f"- proposes {labels(scenario, step['proposal'])}: {verdict} [{where}; {reason}]")
                    if step is _first_proposal(record)[1]:
                        break
            lines.append("")
    return lines


def _share(values):
    values = list(values)
    return statistics.fmean(bool(v) for v in values) if values else None


def _mean(values):
    values = [v for v in values if v is not None]
    return statistics.fmean(values) if values else None


def _fmt(value):
    return "-" if value is None else f"{value:.1%}" if 0 <= value <= 1 else f"{value:.3f}"
