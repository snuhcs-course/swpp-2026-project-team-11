"""Paired synthetic comparison: group mode against separate sessions aggregated by Nash welfare.

Each member wants a target menu and answers through `respond` (a ResponseOracle, or the
LLM simulated user in the command). Their true satisfaction with a restaurant is the best
feature similarity to that target (1 - mean absolute difference, as in benchmark/metrics.py)
among the restaurant's offers they can eat, and the true group score is
sum_i log(EPSILON + that).
Every arm of a case gets the same answer for the same member and question. Results are
reported per situation, never averaged across them.

Why the group decided as it did (reported, not judged): each round's question and why it was
chosen (the engine's `plans`), the true best restaurant's rank under the group score before
the first and after each round, why the questions stopped, and for a case whose regret per
member exceeds REGRET_MARGIN one cause (GROUP_CAUSES, checked in order). With `timeouts`,
two more arms play the same engine with members who do not answer in time ("unknown", as a
room records them): `group_absent`, the last member of a group of 4 or more never answers;
`group_timeouts`, each answer is lost with probability TIMEOUT_SHARE.
"""
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from dataclasses import asdict
import random

import numpy as np

from question_engines.decision_tree.catalog import CandidateCatalog
from question_engines.decision_tree.engine import DecisionTreeEngine
from question_engines.decision_tree.evaluation import ResponseOracle
from .engine import FLOOR, GroupConfig, GroupEngine, PICKS, closest, features, fit, picks, restaurants

SITUATIONS = ("similar", "conflict", "restricted")
SIZES = (2, 4, 6, 8)
ARMS = ("group", "separate", "separate_matched", "most_menus")
ALLERGIES = ("pork", "wheat", "milk", "egg")  # one member of a restricted group has one of these
SEPARATE_LIMIT = 20  # questions per separate session, as in the engine benchmark
EPSILON = .05
# Pass criteria, per situation, fixed before the case sets they judge (README).
QUESTION_SHARE = .5  # group asks at most half the questions of separate sessions
REGRET_MARGIN = .02  # and loses at most .02 Nash welfare per member against them
TOP = 5  # a member whose wanted menu is not among their TOP likeliest was misunderstood
UNHAPPY = .8  # satisfaction below which the allergic member counts as left out
GROUP_CAUSES = {
    "member_belief": f"some member's wanted menu is not among their {TOP} likeliest after the questions",
    "allergy": f"the allergic member is the least satisfied at the pick, below {UNHAPPY}",
    "size_bias": "the pick has at least twice the menus of the truly best restaurant",
    "tradeoff": "every member was understood, but the group score preferred another restaurant",
}
TIMEOUT_ARMS = ("group_absent", "group_timeouts")
TIMEOUT_SHARE = .2
ABSENT_FROM = 4  # group size from which one member is absent in `group_absent`


def _similarity(x, rows):
    """Similarity of the menus at `rows` to every menu: (len(rows), F)."""
    return 1 - np.abs(x[rows][:, None] - x[None]).mean(-1)


def build_cases(catalog, safe, *, groups, seed):
    """`groups` cases per situation and size; `safe` maps each allergy to the (food ID,
    restaurant) offers without it.

    A restricted group's first member has one allergy that leaves at least one menu, and
    wants a menu they can eat somewhere.
    """
    ids = [c.food_id for c in catalog.candidates]
    x = features(catalog)
    edible = {key: sorted({food_id for food_id, _ in offers}) for key, offers in safe.items()}
    usable = sorted(key for key in safe if edible[key])
    rng = random.Random(seed)
    cases = []
    for situation in SITUATIONS:
        for size in SIZES:
            for _ in range(groups):
                chosen, allergy = [rng.randrange(len(ids))], None
                if situation == "similar":
                    order = np.argsort(-_similarity(x, chosen)[0], kind="stable")
                    neighbours = [int(j) for j in order if j != chosen[0]][:10]
                    chosen += rng.sample(neighbours, size - 1)
                elif situation == "conflict":
                    while len(chosen) < size:
                        closeness = _similarity(x, chosen).max(0)
                        far = [int(j) for j in np.argsort(closeness, kind="stable") if j not in chosen][:5]
                        chosen.append(rng.choice(far))
                else:
                    allergy = rng.choice(usable)
                    chosen = [ids.index(rng.choice(edible[allergy]))]
                    chosen += [rng.randrange(len(ids)) for _ in range(size - 1)]
                cases.append({"situation": situation, "size": size,
                              "members": [{"target": ids[j], "allergy": allergy if i == 0 else None}
                                          for i, j in enumerate(chosen)]})
    return cases


def oracle(catalog, seed):
    """`respond` of deterministic ResponseOracle members; no key or network."""
    def respond(case_no, member_no, target, step):
        return ResponseOracle(catalog, target, seed, [case_no, member_no]).answer(step["question_id"])
    return respond


def _separate(catalogs, catalog, members, ask, max_questions):
    """Each member's own preference session until it would propose a menu: (beliefs, questions).
    An allergic member's session has the menus they can eat somewhere, with the same food IDs."""
    beliefs, asked = [], []
    for i, member in enumerate(members):
        engine = DecisionTreeEngine(catalogs[member["allergy"]], config={"max_questions": max(max_questions, 1)})
        step = engine.start()
        while step["type"] == "question" and engine.question_count < max_questions:
            step = engine.answer(step["question_id"], ask(i, step))
        probabilities = engine.probabilities
        beliefs.append([probabilities.get(c.food_id, 0.) for c in catalog.candidates])
        asked.append(engine.question_count)
    return np.array(beliefs), asked


def _outcome(places, truth, chosen, menu, questions, rounds):
    """The first pick decides the criteria; `picks` reports each against the truth."""
    nash = np.log(EPSILON + truth).sum(0)
    regret = (nash.max() - nash) / len(truth)
    r = chosen[0][1]
    return {"restaurant": places[r], "best": bool(nash[r] >= nash.max() - 1e-12), "regret_per_member": float(regret[r]),
            "min_satisfaction": float(truth[:, r].min()), "menu_satisfaction": menu,
            "picks": {kind: {"restaurant": places[p], "regret_per_member": float(regret[p]),
                             "mean_satisfaction": float(truth[:, p].mean()),
                             "min_satisfaction": float(truth[:, p].min())} for kind, p in chosen},
            "best_pick_regret_per_member": float(min(regret[p] for _, p in chosen)),
            "questions": questions, "rounds": rounds}


def _play(group, ask, truth):
    """Play `group` to the end; the true best restaurant's rank under the group score before the
    first round and after each, and the engine's per-round plans and stop reason."""
    nash = np.log(EPSILON + truth).sum(0)
    best = int(nash.argmax())

    def best_rank():
        score = np.log(np.maximum(group.satisfaction(), FLOOR)).sum(0)
        return int((score > score[best]).sum()) + 1

    ranks = [best_rank()]
    while not group.finished:
        for i, step in group.questions().items():
            group.answer(i, step["question_id"], ask(i, step))
        ranks.append(best_rank())
    return {"best_rank": ranks, "plans": group.plans, "stop_reason": group.stop_reason}


def _cause(case, group, outcome, truth, serves, target_columns, chosen):
    """Why a group pick missed (regret per member above REGRET_MARGIN), or None."""
    if outcome["regret_per_member"] <= REGRET_MARGIN:
        return None
    for member, f in zip(group.members, target_columns):
        if (member.belief > member.belief[f]).sum() >= TOP:
            return "member_belief"
    r, best = chosen, int(np.log(EPSILON + truth).sum(0).argmax())
    if case["members"][0]["allergy"] and truth[:, r].argmin() == 0 and truth[0, r] < UNHAPPY:
        return "allergy"
    if serves[r].sum() >= 2 * serves[best].sum():
        return "size_bias"
    return "tradeoff"


def compare(candidates, schema, safe, cases, respond, *, config=None, workers=1, timeouts=False):
    config = config if isinstance(config, GroupConfig) else GroupConfig(**(config or {}))
    catalog = CandidateCatalog(candidates, schema)
    ids = [c.food_id for c in catalog.candidates]
    places, serves = restaurants(catalog)
    x = features(catalog)
    allergies = {m["allergy"] for case in cases for m in case["members"]} - {None}
    row, column = {p: r for r, p in enumerate(places)}, {food_id: f for f, food_id in enumerate(ids)}
    eligible, catalogs = {None: serves}, {None: catalog}
    for key in allergies:
        eligible[key] = np.zeros_like(serves)
        for food_id, at in safe[key]:
            eligible[key][row[at], column[food_id]] = True
        edible = {ids[f] for f in np.flatnonzero(eligible[key].any(0))}
        catalogs[key] = CandidateCatalog([c for c in candidates if c["food_id"] in edible], schema)

    def run(n, case):
        members = case["members"]
        can_eat = np.array([eligible[m["allergy"]] for m in members])  # (members, R, F)
        excluded = [{(ids[f], places[r]) for r, f in np.argwhere(serves & ~mask)} for mask in can_eat]
        similarity = _similarity(x, [ids.index(m["target"]) for m in members])
        truth = np.array([np.where(mask, s, 0).max(1) for mask, s in zip(can_eat, similarity)])

        def ask(i, step):
            return respond(n, i, members[i]["target"], step)

        def told(r, beliefs):
            """Mean similarity to their targets of the menus each member would be told at r."""
            options = [np.flatnonzero(mask[r]) for mask in can_eat]
            return float(np.mean([similarity[i, closest(x, b, o)] if o.size else 0.
                                  for i, (b, o) in enumerate(zip(beliefs, options))]))

        fits = [fit(catalog, mask) for mask in can_eat]
        targets = [ids.index(m["target"]) for m in members]

        def play_group(answer):
            group = GroupEngine(catalog, None, excluded, config=config)
            trace = _play(group, answer, truth)
            chosen = group.recommendation()["picks"]
            menu = float(np.mean([similarity[i, ids.index(m["food_id"])] if m else 0.
                                  for i, m in enumerate(chosen[0]["menus"])]))
            at = [(p["kind"], row[p["restaurant"], p["lat"], p["lng"]]) for p in chosen]
            outcome = _outcome(places, truth, at, menu, sum(len(m.answers) for m in group.members), group.round)
            return group, outcome | {"trace": trace, "cause": _cause(case, group, outcome, truth, serves, targets,
                                                                     at[0][1])}

        group, outcome = play_group(ask)
        result = dict(case, group=outcome)
        if timeouts:
            size = len(members)
            silent = {"group_absent": lambda i, step: size >= ABSENT_FROM and i == size - 1,
                      "group_timeouts": lambda i, step: random.Random(
                          f"{n}:{i}:{step['question_id']}").random() < TIMEOUT_SHARE}
            for arm in TIMEOUT_ARMS:
                if arm == "group_absent" and size < ABSENT_FROM:
                    continue
                result[arm] = play_group(lambda i, step, quiet=silent[arm]: "unknown" if quiet(i, step)
                                         else ask(i, step))[1]
        # Separate sessions as they stop by themselves, and capped at the group's round count.
        for arm, cap in (("separate", SEPARATE_LIMIT), ("separate_matched", group.round)):
            beliefs, asked = _separate(catalogs, catalog, members, ask, cap)
            chosen = picks(np.array([f @ b for f, b in zip(fits, beliefs)]))
            result[arm] = _outcome(places, truth, chosen, told(chosen[0][1], beliefs), sum(asked), max(asked))
        # Every menu equally likely to be the one wanted: the restaurants with the most menus
        # among those where every member can eat.
        chosen = picks(serves.mean(1) * can_eat.any(-1))
        allowed = can_eat.any(1)
        uniform = allowed / allowed.sum(1, keepdims=True)
        result["most_menus"] = _outcome(places, truth, chosen, told(chosen[0][1], uniform), 0, 0)
        return result

    with ThreadPoolExecutor(workers) as pool:
        results = list(pool.map(run, range(len(cases)), cases))
    return {"config": {"epsilon": EPSILON, "group": asdict(config), "separate_limit": SEPARATE_LIMIT,
                       "safe_offers": {key: len(safe[key]) for key in sorted(safe)},
                       "menus": len(ids), "restaurants": len(places), "catalog": catalog.fingerprint},
            "summary": summarize(results), "cases": results}


def _means(rows):
    def mean(values):
        return float(np.mean(list(values)))

    return {arm: {"best_restaurant": mean(c[arm]["best"] for c in rows),
                  **{key: mean(c[arm][key] for c in rows)
                     for key in ("regret_per_member", "best_pick_regret_per_member", "min_satisfaction",
                                 "menu_satisfaction", "questions", "rounds")},
                  "picks": {kind: {"cases": len(given), **{key: mean(p[key] for p in given) for key in
                                                           ("regret_per_member", "mean_satisfaction", "min_satisfaction")}}
                            for kind in PICKS if (given := [c[arm]["picks"][kind] for c in rows if kind in c[arm]["picks"]])}}
            for arm in ARMS}


def summarize(results):
    """Means per situation (with the pass verdict) and per situation and size."""
    summary = {}
    for situation in SITUATIONS:
        rows = [c for c in results if c["situation"] == situation]
        if not rows:
            continue
        means = _means(rows)
        group, separate, matched, most = (means[arm]["regret_per_member"] for arm in ARMS)
        checks = {"questions": means["group"]["questions"] <= QUESTION_SHARE * means["separate"]["questions"],
                  "regret_vs_separate": group - separate <= REGRET_MARGIN,
                  "regret_vs_matched": group < matched,
                  "regret_vs_most_menus": group < most,
                  "menu_vs_most_menus": means["group"]["menu_satisfaction"] > means["most_menus"]["menu_satisfaction"]}
        summary[situation] = {"cases": len(rows), **means, "checks": checks, "passed": all(checks.values()),
                              "decisions": decisions(rows), "timeouts": timeout_effects(rows),
                              "by_size": {size: _means([c for c in rows if c["size"] == size])
                                          for size in sorted({c["size"] for c in rows})}}
    return summary


def decisions(rows):
    """How the group engine decided over these cases (see the module docstring)."""
    traces = [c["group"]["trace"] for c in rows]
    plans = [plan for trace in traces for plan in trace["plans"]]
    rounds = max(len(trace["best_rank"]) for trace in traces)
    missed = [c["group"]["cause"] for c in rows if c["group"]["cause"]]
    return {"questions_chosen_by": {k: n / len(plans) for k, n in Counter(p["chosen_by"] for p in plans).items()},
            "stop_reasons": dict(Counter(trace["stop_reason"] for trace in traces)),
            "best_rank_median": [float(np.median([t["best_rank"][k] for t in traces if len(t["best_rank"]) > k]))
                                 for k in range(rounds)],
            "best_ranked_first": [float(np.mean([t["best_rank"][k] == 1 for t in traces if len(t["best_rank"]) > k]))
                                  for k in range(rounds)],
            "misses": len(missed), "causes": dict(Counter(missed))}


def timeout_effects(rows):
    """For each timeout arm, its mean regret per member against the group's on the same cases."""
    out = {}
    for arm in TIMEOUT_ARMS:
        played = [c for c in rows if arm in c]
        if played:
            out[arm] = {"cases": len(played),
                        "regret_per_member": float(np.mean([c[arm]["regret_per_member"] for c in played])),
                        "group_regret_per_member": float(np.mean([c["group"]["regret_per_member"] for c in played])),
                        "best_restaurant": float(np.mean([c[arm]["best"] for c in played]))}
    return out
