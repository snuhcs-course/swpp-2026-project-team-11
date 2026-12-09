# AI-generated: written with Claude (Anthropic) and reviewed by the team.
"""Scenarios: what the user wants, on which menu. Built once and shared by both
engines and the human test, so every engine faces the same users.

    {"version": 3, "seed": 0,
     "menus": {"2026-10-20/LU": {"date", "meal", "feature_version", "candidates": [get_catalog() rows]}},
     "scenarios": [{"id": "in_menu-001", "situation": "in_menu", "certainty": "high",
                    "menu": "2026-10-20/LU",
                    "targets": [{"name", "features", "food_group", "matches": [food_id], "match_names",
                                 "close": [display names]}]}]}

The candidate lists are frozen in the file, so a later menu fetch cannot change a
scenario. Actual sales-menu targets match their candidate IDs; sets and
standalone dishes do not implicitly satisfy one another. Historical dish-level
inputs retain their original name-containment matching.

- in_menu:           one target served that day
- multiple:          two or three served targets with no candidate in common
- not_in_menu:       one tagged dish from another day that no candidate satisfies
- close_alternative: one served target with another served dish whose features differ
                     by at most CLOSE_GAP on average (`close`), so no question tells
                     them apart (양념치킨 next to 매운양념치킨); only the target is accepted.
                     A complete set and a standalone dish are separate sales-menu alternatives.

A user (the wanted menus) is repeated within a situation only when new ones run out.
"""

from __future__ import annotations

import json
import pathlib
import random

import numpy as np

from menus.normalize import dish_key

from . import CERTAINTY

CLOSE_GAP = 0.05  # the feature benchmark's collision gap (P12)


def menu_id(date, meal) -> str:
    return f"{date}/{meal}"


def _keys(candidate) -> set[str]:
    return {dish_key(candidate["name"]), dish_key(candidate["display_name"])}


def matches(name: str, candidates) -> list[int]:
    """Food IDs of the candidates that are `name` or a kind of it."""
    wanted = dish_key(name)
    exact = " ".join(name.split()).casefold()
    return sorted(c["food_id"] for c in candidates
                  if (exact == " ".join(c["display_name"].split()).casefold()
                      if c.get("menu_profile") == "rms-v1"
                      else any(wanted and wanted in key for key in _keys(c))))


def is_wanted(scenario, food_id, group=None) -> bool:
    """Whether a proposal (a dish, or a group of dishes) is a wanted menu or a kind of one."""
    ids = {i for target in scenario["targets"] for i in target["matches"]}
    return set(group) <= ids if group else food_id in ids


def target(name, features, food_group, candidates, *, candidate_id=None) -> dict:
    ids = [candidate_id] if candidate_id is not None else matches(name, candidates)
    by_id = {c["food_id"]: c for c in candidates}
    return {"name": name, "features": features, "food_group": food_group, "matches": ids,
            "match_names": sorted({by_id[i]["display_name"] for i in ids})}


def choices(candidates) -> list[dict]:
    """Keep actual menus distinct; retain name aliases only for historical dish inputs."""
    seen = {}
    for candidate in sorted(candidates, key=lambda c: c["food_id"]):
        seen.setdefault(("menu", candidate["food_id"]) if candidate.get("menu_profile") == "rms-v1"
                        else candidate["display_name"], candidate)
    return list(seen.values())


def menu_target(pick, candidates) -> dict:
    """The target for a candidate picked as the wanted menu."""
    return target(pick["display_name"], pick["features"], pick["food_group"], candidates,
                  candidate_id=pick["food_id"] if pick.get("menu_profile") == "rms-v1" else None)


def close_to(made, pick, choices) -> list[str]:
    """The other menus no question tells apart from `pick` (a close alternative)."""
    return sorted(other["display_name"] for other in choices if other["food_id"] not in made["matches"]
                  and other["name"] != pick["name"] and gap(pick["features"], other["features"]) <= CLOSE_GAP)


def gap(a: dict, b: dict) -> float:
    """Mean absolute difference of two feature dicts over the keys known (not null) in both."""
    keys = sorted(k for k in a.keys() & b.keys() if a[k] is not None and b[k] is not None)
    return float(np.abs(np.array([a[k] for k in keys]) - np.array([b[k] for k in keys])).mean()) if keys else 1.0


def build(menus: dict, others: list[dict], counts: dict, seed: int = 0) -> dict:
    """`menus` is {menu id: {"date", "meal", "feature_version", "candidates"}}; `others` are
    tagged dishes of other days ({"name", "features", "food_group"}), the not-served targets;
    `counts` is {situation: number of scenarios}."""
    rng = random.Random(seed)
    ids = sorted(menus)
    scenarios = []
    for situation, count in counts.items():
        made, seen = 0, set()
        for attempt in range(count * 20):
            if made == count:
                break
            key = ids[attempt % len(ids)]
            targets = _targets(situation, menus[key]["candidates"], others, rng)
            if targets is None:
                continue
            user = (key, tuple(sorted(t["name"] for t in targets)))
            if user in seen and attempt < count * 10:
                continue
            seen.add(user)
            made += 1
            scenarios.append({"id": f"{situation}-{made:03d}", "situation": situation,
                              "certainty": CERTAINTY[(made - 1) % len(CERTAINTY)], "menu": key,
                              "targets": targets})
        if made < count:
            raise ValueError(f"Only {made} {situation} scenarios could be made; add menus or lower the count.")
    return {"version": 3, "seed": seed, "menus": menus, "scenarios": scenarios}


def _targets(situation, candidates, others, rng):
    picks = choices(candidates)
    if not picks:
        return None
    if situation == "in_menu":
        return [menu_target(rng.choice(picks), candidates)]
    if situation == "not_in_menu":
        pool = [dish for dish in others if not matches(dish["name"], candidates)]
        if not pool:
            return None
        pick = rng.choice(pool)
        return [target(pick["name"], pick["features"], pick.get("food_group", ""), candidates)]
    if situation == "close_alternative":
        pairs = []
        for pick in picks:
            made = menu_target(pick, candidates)
            close = close_to(made, pick, picks)
            if close:
                pairs.append(made | {"close": close})
        return [rng.choice(pairs)] if pairs else None
    count = rng.choice((2, 3))
    made_targets, used = [], set()
    for pick in rng.sample(picks, len(picks)):
        made = menu_target(pick, candidates)
        if used.isdisjoint(made["matches"]) and (not pick["food_group"] or
                pick["food_group"] not in {t["food_group"] for t in made_targets}):
            made_targets.append(made)
            used.update(made["matches"])
        if len(made_targets) == count:
            return made_targets
    return None


def save(path, data) -> None:
    pathlib.Path(path).write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")


def load(path) -> dict:
    return json.loads(pathlib.Path(path).read_text(encoding="utf-8"))
