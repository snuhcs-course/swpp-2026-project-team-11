# AI-generated: written with Claude (Anthropic) and reviewed by the team.
"""Play one session: an engine against a simulated (or real) user, step by step.

The engines are built as the app builds them (recommend/sessions.py): the
server's question limit, the decision tree's policy (RECOMMEND_DT_POLICY) and the
menu's feature version. Time is measured around engine calls only, so the user's
thinking (or the simulator's LLM call) is never counted as latency. The LLM
engine's calls, tokens and cost (as OpenRouter reports it) come from its own
diagnostics.

A proposal is accepted when it matches a wanted candidate (accepted_by_rule);
historical dish scenarios can also match their name aliases.
Otherwise the simulated user decides whether they would take it anyway, except for
a close alternative, where only the wanted menu counts. `first_guess_exact` keeps
the strict view: the first proposal was a wanted menu by the rule.

Everything needed to tell later what went wrong is recorded: each question with the
answer the engine got, the simulated user's raw answer and whether it was blurred;
each proposal with its verdict and how it was reached (judged_by: rule, simulator,
rule_only for a close alternative, person); at each step of the decision tree and the
RL policy why it asked or proposed (explain: its ranking, where the wanted menu stands
in it, the value of its questions); and each LLM engine call (latency, attempts,
fallback reason, tokens, cost). The RL engine samples its questions from a seed made
from the scenario and the repeat (session_seed, recorded as `seed`), so a replay with
the same answers takes the same path.

A session ends when a proposal is accepted, after MAX_REJECTIONS rejected
proposals ("gave_up"), when the engine has nothing left ("unavailable"), or on an
error; `error_source` says whether the engine or the user (the simulator's LLM)
failed. At each question count in `anytime`, a copy of the session is restored
from a snapshot and asked to "recommend now": how good would the proposal have
been if the user had stopped answering there? At 0 questions that is the
no-question baseline. The copy's LLM use is counted apart from the session's, and
LLM calls count every attempt, retries included.
"""

from __future__ import annotations

import hashlib
import json
import time

import numpy as np
from django.conf import settings

from menus.services import get_feature_schema
from question_engines.decision_tree import DecisionTreeEngine
from question_engines.llm import LLMEngine
from question_engines.rl import RLEngine

from .scenarios import is_wanted
from .simulator import blur, describe

MAX_REJECTIONS = 5
MAX_STEPS = 100  # a safety bound on one session's steps, not a product limit
ANYTIME = (0, 2, 4)  # question counts for "recommend now"; 0 is the no-question baseline
TOP_CANDIDATES = 5  # candidates kept per step in the trace
TOP_QUESTIONS = 3  # RL questions kept per step, by value
RL_REQUEST_CAP = 20  # the RL policy proposes without asking after 20 answers and verdicts (rl/policy.py)


def accepted_by_rule(scenario, step) -> bool:
    """A proposal is fine when everything it offers is a wanted menu or a kind of one."""
    return is_wanted(scenario, step["food"]["food_id"], (step.get("group") or {}).get("food_ids"))


def proposal_text(step) -> str:
    """Full sales-menu label, including offer context when available."""
    food = step["food"]["display_name"]
    if step.get("group"):  # Replaying a historical dish-level scenario.
        return f"a kind of dish, {step['group']['display_name']} (for example {food})"
    offers = step["food"].get("offers", [])
    context = list(dict.fromkeys(
        f"{o['restaurant']} ({o['meal']}, {o['price'] if o['price'] is not None else 'unknown'} KRW)"
        for o in offers))
    return food + (" — " + "; ".join(context) if context else "")


class EngineFactory:
    """Builds and restores engines for one menu, as the app would."""

    def __init__(self, engine, menu, llm=None, language="en"):
        self.engine, self.menu, self.llm = engine, menu, llm
        self.config = {"max_questions": settings.RECOMMEND_MAX_QUESTIONS, "language": language}
        self.schema = get_feature_schema()
        self.context = {"date": menu["date"], "meal": menu["meal"], "feature_version": menu["feature_version"]}

    def build(self, seed=None):
        if self.engine == "decision_tree":
            return DecisionTreeEngine(self.menu["candidates"], self.schema, context=self.context,
                                      config=self.config | {"policy": settings.RECOMMEND_DT_POLICY})
        if self.engine == "rl":
            return RLEngine(self.menu["candidates"], **self.config, seed=seed)
        return LLMEngine(self.menu["candidates"], llm=self.llm, config=self.config)

    def restore(self, snapshot):
        if self.engine == "decision_tree":
            return DecisionTreeEngine.from_snapshot(self.menu["candidates"], self.schema, snapshot,
                                                    context=self.context)
        if self.engine == "rl":
            return RLEngine.from_snapshot(self.menu["candidates"], snapshot)
        return LLMEngine.from_snapshot(self.menu["candidates"], snapshot, llm=self.llm)


class UserError(Exception):
    """The user (the simulator's LLM, or a person's input) failed, not the engine."""


def _ask(function, *args):
    try:
        return function(*args)
    except Exception as error:
        raise UserError(f"{type(error).__name__}: {error}") from error


class Clock:
    def __init__(self):
        self.steps = []

    def __call__(self, function, *args):
        start = time.perf_counter()
        try:
            return function(*args)
        finally:
            self.steps.append(round((time.perf_counter() - start) * 1000, 2))


def llm_use(engines) -> dict:
    """The LLM calls (every attempt), decisions, tokens and cost of LLM engines, from their diagnostics."""
    calls = [call for engine in engines for call in engine.diagnostics()["llm_calls"]]
    return {"calls": sum(call["attempts"] for call in calls), "decisions": len(calls),
            "input_tokens": sum(call["input_tokens"] for call in calls),
            "output_tokens": sum(call["output_tokens"] for call in calls),
            "cost_usd": round(sum(call["cost_usd"] for call in calls), 6),
            "fallbacks": sum(call["fallback"] is not None for call in calls)}


def rank(order, wanted, rejected) -> int | None:
    """Where the best-placed wanted menu stands in `order` (food IDs, best first), counting only
    the menus not rejected yet: 1 = the engine would propose it now. None when nothing is wanted."""
    place = 0
    for food_id in order:
        if food_id in rejected:
            continue
        place += 1
        if food_id in wanted:
            return place
    return None


def explain(engine, wanted=frozenset(), rejected=frozenset()) -> dict | None:
    """Why the engine took its current step (None for the LLM engine, which gives no reason).
    `rank` is where the wanted menus stand in the order the engine proposes from, and
    `confidence` the score of the menu it would propose now. Decision tree: its posterior's
    top candidates, entropy and planning (why it asked or proposed). RL policy: see rl_decision."""
    if isinstance(engine, DecisionTreeEngine):
        return _dt_state(engine, wanted, rejected)
    if isinstance(engine, RLEngine):
        return _rl_state(engine, wanted, rejected)
    return None


def _dt_state(engine, wanted, rejected):
    state = engine.diagnostics()
    posterior, fit = state["posterior"], state["recommendation_scores"]
    top = sorted(posterior.items(), key=lambda item: -item[1])[:TOP_CANDIDATES]
    order = sorted(posterior, key=lambda food_id: (-fit.get(food_id, 0), -posterior[food_id], food_id))
    best = next((food_id for food_id in order if food_id not in rejected), None)
    planning = state["planning"] or {}
    return {"top": [[int(food_id), round(p, 4)] for food_id, p in top], "entropy_bits": round(state["entropy_bits"], 3),
            "rank": rank(order, wanted, rejected), "confidence": round(fit.get(best, 0.0), 4) if best else None,
            "planning": {key: planning.get(key) for key in ("reason", "best_question_id", "best_question_gain")}
            | {"lookahead_used": bool(planning.get("lookahead_used"))}}


def rl_decision(engine) -> dict:
    """The RL policy's choice at its current state, as RLEngine._choose and PreparedCatalog.decide
    make it, without drawing from the engine's random generator: each candidate's acceptance
    probability (it proposes the highest), whether the step is forced (no question may be asked),
    otherwise the probability of proposing now, each question's value in the policy's reward
    units (its cost already taken off: <= 0 means not worth asking by its own measure) and the
    probability of asking each one."""
    import torch

    from question_engines.rl.planner import question_gains

    world = engine.world
    offers = sum(event[0] == "feedback" for _, event in engine._events)
    limit = engine._max_questions is not None and engine.question_count >= engine._max_questions
    with torch.inference_mode():
        prediction, answers, feedback = world.probabilities(engine._answers, engine._rejected)
        acceptance = prediction["acceptance_probability"][0].numpy().astype(float)
        forced = limit or engine.requests >= RL_REQUEST_CAP or bool((answers != 0).all()) or acceptance.size == 1
        if forced:
            return {"acceptance": acceptance, "forced": True}
        gain = question_gains(answers, feedback, prediction, world._predict)
        out = world.network.policy(prediction, gain, answers == 0, torch.tensor([float(engine.requests)]),
                                   torch.tensor([float(offers)]))
    modes = out["action_probabilities"][0].numpy().astype(float)
    questions = out["question_probabilities"][0].numpy().astype(float)
    return {"acceptance": acceptance, "forced": False, "modes": modes / modes.sum(),
            "question_probabilities": questions / questions.sum(), "gains": gain[0].numpy().astype(float)}


def _rl_state(engine, wanted, rejected):
    from question_engines.rl.policy import FEATURE_KEYS

    decision = rl_decision(engine)
    acceptance = decision["acceptance"]
    ids = [food["food_id"] for food in engine._foods]
    order = [ids[i] for i in np.argsort(-acceptance, kind="stable")]
    state = {"top": [[ids[i], round(float(acceptance[i]), 4)] for i in np.argsort(-acceptance, kind="stable")
                     if ids[i] not in rejected][:TOP_CANDIDATES],
             "rank": rank(order, wanted, rejected), "confidence": round(float(acceptance.max()), 4),
             "forced": decision["forced"], "propose_probability": None, "questions": [], "asked": None}
    if decision["forced"]:
        return state
    gains, chances = decision["gains"], decision["question_probabilities"]
    open_questions = [i for i in np.argsort(-gains, kind="stable") if engine._answers[i] < 0]
    state["propose_probability"] = round(float(decision["modes"][1]), 4)
    state["questions"] = [["q:" + FEATURE_KEYS[i], round(float(gains[i]), 4), round(float(chances[i]), 4)]
                          for i in open_questions[:TOP_QUESTIONS]]
    step = engine.next_step()
    if step["type"] == "question":
        i = FEATURE_KEYS.index(step["question_id"].removeprefix("q:"))
        state["asked"] = {"gain": round(float(gains[i]), 4), "gain_rank": open_questions.index(i) + 1,
                          "probability": round(float(chances[i]), 4)}
    return state


def session_seed(scenario_id, repeat) -> int:
    """The RL engine's seed for one session: a replay of the scenario and repeat samples the same questions."""
    digest = hashlib.sha256(json.dumps([scenario_id, repeat], ensure_ascii=False).encode()).digest()
    return int.from_bytes(digest[:8], "big")


def play(factory, scenario, user, repeat=0, anytime=ANYTIME) -> dict:
    """Run one session. `user` answers questions ({"answer", ...}) and judges proposals
    ({"accepted", "judged_by"}): SimulatedUser, HumanUser."""
    record = {"scenario": scenario["id"], "situation": scenario["situation"], "certainty": scenario["certainty"],
              "menu": scenario["menu"], "engine": factory.engine, "repeat": repeat, "outcome": None,
              "final_food_id": None, "first_guess_accepted": None, "first_guess_exact": None,
              "questions": 0, "guesses": 0, "seed": session_seed(scenario["id"], repeat) if factory.engine == "rl" else None,
              "trace": [], "anytime": {}, "error": None, "error_source": None}
    clock, engine, branches = Clock(), None, []
    wanted = frozenset(food_id for target in scenario["targets"] for food_id in target["matches"])
    rejected = set()
    try:
        engine = clock(factory.build, record["seed"])
        step = clock(engine.start)
        pending = set(anytime)
        for _ in range(MAX_STEPS):
            if step["type"] in ("question", "guess") and step["question_count"] in pending:
                pending.discard(step["question_count"])
                record["anytime"][str(step["question_count"])] = _recommend_now(factory, engine, branches)
            if step["type"] == "question":
                reply = _ask(user.answer, step, repeat)
                record["trace"].append({"question": step["text"], "question_id": step["question_id"], **reply,
                                        "state": explain(engine, wanted, rejected)})
                step = clock(engine.answer, step["question_id"], reply["answer"])
            elif step["type"] == "guess":
                verdict = _ask(user.judge, step)
                accepted = verdict["accepted"]
                record["guesses"] += 1
                if record["first_guess_accepted"] is None:
                    record["first_guess_accepted"] = accepted
                    if scenario["situation"] != "not_in_menu":
                        record["first_guess_exact"] = accepted_by_rule(scenario, step)
                record["trace"].append({"proposal": step["food"]["food_id"],
                                        "group": (step.get("group") or {}).get("food_ids"),
                                        "label": proposal_text(step), **verdict,
                                        "state": explain(engine, wanted, rejected)})
                if not accepted:
                    rejected.add(step["food"]["food_id"])
                if not accepted and record["guesses"] >= MAX_REJECTIONS:  # no next turn is asked for
                    record["outcome"] = "gave_up"
                    break
                step = clock(engine.feedback, step["guess_id"], accepted)
            elif step["type"] == "recommendation":
                record["outcome"], record["final_food_id"] = "accepted", step["food"]["food_id"]
                break
            else:
                record["outcome"] = "unavailable"
                break
        else:
            record["outcome"] = "step_limit"
    except Exception as error:  # a failure must not stop a 500-session run
        record["outcome"], record["error"] = "error", f"{type(error).__name__}: {error}"[:300]
        record["error_source"] = "user" if isinstance(error, UserError) else "engine"
    if engine is not None:
        record["questions"] = engine.question_count
    record["engine_ms"] = round(sum(clock.steps), 2)
    record["step_ms"] = clock.steps
    is_llm = factory.engine == "llm" and engine is not None
    record["llm"] = llm_use([engine]) if is_llm else None
    record["llm_calls"] = engine.diagnostics()["llm_calls"] if is_llm else None
    record["anytime_llm"] = llm_use(branches) if is_llm else None
    return record


def _recommend_now(factory, engine, branches):
    branch = factory.restore(engine.snapshot())
    branches.append(branch)
    step = branch.recommend_now()
    if step["type"] not in ("guess", "recommendation"):
        return None
    return {"food_id": step["food"]["food_id"], "group": (step.get("group") or {}).get("food_ids")}


class SimulatedUser:
    """Answers with the simulator and blurs answers by the scenario's certainty."""

    def __init__(self, scenario, simulator):
        self.scenario, self.simulator = scenario, simulator
        self.persona = describe(scenario)

    def answer(self, step, repeat):
        raw = self.simulator.answer(self.persona, step["text"])
        given = blur(raw, self.scenario["certainty"], self.scenario["id"], step["text"], repeat)
        return {"answer": given, "raw": raw, "blurred": given != raw}

    def judge(self, step):
        if accepted_by_rule(self.scenario, step):
            return {"accepted": True, "judged_by": "rule"}
        if self.scenario["situation"] == "close_alternative":
            return {"accepted": False, "judged_by": "rule_only"}
        taken = self.simulator.takes(self.persona, proposal_text(step),
                                     served=self.scenario["situation"] != "not_in_menu", menu_id=step["food"]["food_id"])
        return {"accepted": taken, "judged_by": "simulator"}
