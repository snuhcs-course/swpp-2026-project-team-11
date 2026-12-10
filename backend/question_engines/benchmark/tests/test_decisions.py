import numpy as np
from django.test import SimpleTestCase

from question_engines.benchmark import decisions, harness, metrics, report, scenarios, simulator
from question_engines.rl import RLEngine

from .helpers import CANDIDATES, MENU, ScriptedUser

ZZAMBBONG = {"name": "짬뽕", "features": CANDIDATES[3]["features"], "matches": [4]}


def record(trace, accepted=False, engine="rl", situation="in_menu", scenario="in_menu-001"):
    return {"scenario": scenario, "situation": situation, "engine": engine, "repeat": 0, "certainty": "high",
            "first_guess_accepted": accepted, "trace": trace}


def question(key, answer, rank, raw=None):
    return {"question": f"{key}?", "question_id": f"q:{key}", "answer": answer, "raw": raw or answer,
            "blurred": raw is not None and raw != answer, "state": {"rank": rank, "confidence": .1}}


def proposal(food_id, rank, **state):
    return {"proposal": food_id, "accepted": False, "state": {"rank": rank, "confidence": .2, **state}}


class RLDecisionTests(SimpleTestCase):
    def test_the_explained_choice_is_the_one_the_policy_samples(self):
        engine = RLEngine(CANDIDATES)
        step = engine.start()
        if step["type"] == "question":
            engine.answer(step["question_id"], "probably_yes")
        for seed in range(20):
            decision = harness.rl_decision(engine)
            question, best, _ = engine.world.decide(engine._answers, engine._rejected, requests=engine.requests,
                                                    offers=0, rng=np.random.default_rng(seed))
            rng = np.random.default_rng(seed)
            expected = -1 if rng.choice(2, p=decision["modes"]) else int(
                rng.choice(len(decision["gains"]), p=decision["question_probabilities"]))
            self.assertEqual((question, best), (expected, int(decision["acceptance"].argmax())))

    def test_a_capped_session_is_forced_to_propose(self):
        engine = RLEngine(CANDIDATES, max_questions=1)
        step = engine.start()
        if step["type"] == "question":
            engine.answer(step["question_id"], "yes")
        self.assertTrue(harness.rl_decision(engine)["forced"])

    def test_each_rl_step_says_where_the_wanted_menu_stands_and_why(self):
        scenario = {"id": "x", "situation": "in_menu", "certainty": "high", "menu": "m", "targets": [ZZAMBBONG]}
        trace = harness.play(harness.EngineFactory("rl", MENU), scenario, ScriptedUser(accept=False), anytime=())["trace"]
        rejected = False
        for step in trace:
            state = step["state"]
            if rejected:  # the wanted menu itself was turned down: nothing wanted is left to rank
                self.assertIsNone(state["rank"])
            else:
                self.assertIn(state["rank"], range(1, len(CANDIDATES) + 1))
            rejected = rejected or step.get("proposal") == 4
            if "question" in step:
                self.assertGreaterEqual(state["asked"]["gain_rank"], 1)
                self.assertGreater(state["asked"]["probability"], 0)
            elif not state["forced"]:
                self.assertIsNone(state["asked"])
                self.assertGreater(state["propose_probability"], 0)
        proposals = [step for step in trace if "proposal" in step]
        self.assertEqual(proposals[0]["state"]["top"][0][0], proposals[0]["proposal"])  # it proposes its best
        self.assertNotIn(proposals[0]["proposal"], [food for food, _ in proposals[1]["state"]["top"]])

    def test_rank_counts_only_menus_not_rejected(self):
        self.assertEqual(harness.rank([5, 3, 4], {4}, set()), 3)
        self.assertEqual(harness.rank([5, 3, 4], {4}, {5}), 2)
        self.assertIsNone(harness.rank([5, 3, 4], set(), set()))


class CauseTests(SimpleTestCase):
    scenario = {"situation": "in_menu", "targets": [ZZAMBBONG]}

    def cause(self, *trace, closeness=.5):
        found = decisions.cause(record(list(trace)), self.scenario, lambda food_id: closeness)
        return found and found["cause"]

    def test_causes_are_checked_in_order(self):
        self.assertEqual(self.cause(question("rice", "no", 9), proposal(1, 9, forced=True), closeness=.99), "cap")
        self.assertEqual(self.cause(question("rice", "no", 9),
                                    proposal(1, 9, planning={"reason": "explicit_question_limit"})), "cap")
        self.assertEqual(self.cause(question("rice", "no", 2), proposal(1, 2), closeness=.96), "high_mean_similarity")
        self.assertEqual(self.cause(question("rice", "no", 2), proposal(1, 5)), "early_stop")
        self.assertEqual(self.cause(question("spicy", "no", 9), proposal(1, 6)), "wrong_belief_conflict")
        self.assertEqual(self.cause(question("rice", "no", 9), proposal(1, 6)), "wrong_belief_inference")

    def test_only_rejected_first_proposals_of_served_situations_have_a_cause(self):
        accepted = record([proposal(4, 1)], accepted=True)
        self.assertIsNone(decisions.cause(accepted, self.scenario, lambda food_id: 1.))
        missing = {"situation": "not_in_menu", "targets": [ZZAMBBONG]}
        self.assertIsNone(decisions.cause(record([proposal(1, None)]), missing, lambda food_id: .5))

    def test_the_raw_answer_counts_and_blurring_is_flagged(self):
        trace = [question("spicy", "yes", 9, raw="no"), proposal(1, 7)]
        found = decisions.cause(record(trace), self.scenario, lambda food_id: .5)
        self.assertEqual((found["cause"], found["blurred"], found["questions"]), ("wrong_belief_conflict", True, 1))

    def test_a_contradiction_needs_a_clear_feature(self):
        mild = [{"features": {"spicy": .5, "rice": .1, "milk": None}}]
        several = [{"features": {"spicy": .9}}, {"features": {"spicy": .1}}]
        self.assertFalse(decisions.contradicts("no", "spicy", mild))
        self.assertTrue(decisions.contradicts("probably_yes", "rice", mild))
        self.assertFalse(decisions.contradicts("yes", "milk", mild))  # unknown feature
        self.assertFalse(decisions.contradicts("any", "rice", mild))
        self.assertFalse(decisions.contradicts("yes", "spicy", several))  # true of one of them
        self.assertTrue(decisions.contradicts("no", "spicy", several))


class DecisionTableTests(SimpleTestCase):
    scenarios = {"in_menu-001": {"situation": "in_menu", "targets": [ZZAMBBONG]},
                 "in_menu-002": {"situation": "in_menu", "targets": [ZZAMBBONG]}}

    def test_trajectory_takes_the_rank_before_each_answer(self):
        records = [record([question("a", "yes", 9), question("b", "yes", 3), proposal(4, 1)]),
                   record([question("a", "yes", 5), question("b", "no", 1), proposal(4, 1)], scenario="in_menu-002")]
        rows = {row[2]: row for row in decisions.trajectory(records, self.scenarios)}
        self.assertEqual(rows[0][3:], [2, 7.0, 0.0])
        self.assertEqual(rows[2][3:], [2, 1.0, 1.0])

    def test_rl_questions_report_value_ranks_and_exploration(self):
        asked = lambda rank, gain: {"question": "?", "question_id": "q:a", "answer": "yes",
                                    "state": {"rank": 3, "asked": {"gain_rank": rank, "gain": gain, "probability": .5}}}
        records = [record([asked(1, .1), asked(4, -.01), proposal(4, 1, propose_probability=.8, forced=False)])]
        row = decisions.questions(records)[0]
        self.assertEqual(row[:4], ["in_menu", "rl", 2, 1])
        self.assertIn("asked the top-valued question 50.0%", row[5])
        self.assertIn("asked a question valued <= its cost 50.0%", row[5])

    def test_agreement_compares_raw_answers_with_clear_features(self):
        records = [record([question("spicy", "yes", 2), question("rice", "yes", 2), question("noodle", "any", 2)])]
        self.assertEqual(decisions.agreement(records, self.scenarios), [["in_menu", 3, 2, 0.5, 1, 0.0, 1 / 3]])


def session(situation, engine, scenario, accepted, exact=True, success=True, to_first=3, no_question=False):
    return {"scenario": scenario, "situation": situation, "engine": engine, "first_guess_accepted": accepted,
            "first_guess_exact": exact, "success": success, "questions_to_first_proposal": to_first,
            "no_question_pick": no_question, "random_pick": 0.01, "questions": to_first}


class CriteriaTests(SimpleTestCase):
    def criteria(self, sessions, records=None, expected=None):
        records = records or [{"scenario": s["scenario"], "situation": s["situation"], "engine": s["engine"],
                               "repeat": 0, "engine_ms": 10.0, "step_ms": [10.0], "outcome": "accepted"}
                              for s in sessions]
        expected = expected or {(r["scenario"], r["engine"], r["repeat"]) for r in records}
        baselines = report.baseline_rows(sessions)[1]
        paired = report.section_paired(sessions).get("summary", {}).get("rows", [])
        return report.section_criteria(sessions, records, baselines, paired, expected)

    def test_every_criterion_must_pass_in_a_judged_situation(self):
        sessions = [session("in_menu", engine, f"s{i}", accepted=engine == "rl" or i < 5)
                    for i in range(20) for engine in ("decision_tree", "rl")]
        result = self.criteria(sessions)
        self.assertEqual(result["summary"]["verdicts"]["in_menu"], {"decision_tree": False, "rl": True})
        self.assertTrue(result["summary"]["valid"])
        self.assertEqual(result["summary"]["default_engine"], "rl")
        rl = next(row for row in result["tables"][0][3] if row[1] == "rl")
        self.assertEqual(rl[-1], "pass")
        slow = self.criteria(sessions, [{"scenario": s["scenario"], "situation": "in_menu", "engine": s["engine"],
                                         "repeat": 0, "engine_ms": 1.0, "step_ms": [2000.0], "outcome": "accepted"}
                                        for s in sessions])
        self.assertFalse(slow["summary"]["verdicts"]["in_menu"]["rl"])  # P5

    def test_more_questions_or_fewer_successes_fail(self):
        sessions = [session("multiple", "rl", f"s{i}", True, to_first=9, success=i < 13) for i in range(20)]
        row = self.criteria(sessions)["tables"][0][3][0]
        self.assertEqual((row[4], row[5]), ("9.000 (FAIL)", "65.0% (FAIL)"))

    def test_not_served_situations_are_not_judged_on_first_pick(self):
        sessions = [session("not_in_menu", "rl", f"s{i}", False, exact=None, success=None) for i in range(5)]
        row = self.criteria(sessions)["tables"][0][3][0]
        self.assertEqual((row[2:6], row[-1]), (["-"] * 4, "pass"))

    def test_the_default_switches_when_it_is_worse_in_two_judged_situations(self):
        sessions = [session(situation, engine, f"{situation}{i}", accepted=engine == "decision_tree")
                    for situation in ("in_menu", "multiple") for i in range(20) for engine in ("decision_tree", "rl")]
        result = self.criteria(sessions)
        self.assertEqual(result["summary"]["default_engine"], "decision_tree")
        self.assertIn("below decision_tree's (95% interval of the difference below 0) in 2 of 3", result["lines"][3])

    def test_a_partial_run_gets_no_verdict_or_default_engine(self):
        sessions = [session("in_menu", engine, f"s{i}", accepted=engine == "rl")
                    for i in range(20) for engine in ("decision_tree", "rl")]
        planned = {(f"s{i}", engine, r) for i in range(200) for engine in ("decision_tree", "rl") for r in range(3)}
        result = self.criteria(sessions, expected=planned)
        self.assertEqual(result["summary"], {"valid": False})
        self.assertIn("40 of 1200, 0 extra (NOT MET)", result["lines"][2])
        self.assertFalse(any("Default engine" in line for line in result["lines"]))
        self.assertEqual({row[-1] for row in result["tables"][0][3]}, {"not judged"})
        self.assertFalse(any("pass" in str(cell) or "FAIL" in str(cell) for row in result["tables"][0][3]
                             for cell in row))

    def test_a_repeated_session_or_an_engine_error_is_not_valid(self):
        sessions = [session("in_menu", engine, f"s{i}", True) for i in range(5) for engine in ("decision_tree", "rl")]
        records = [{"scenario": s["scenario"], "situation": "in_menu", "engine": s["engine"], "repeat": 0,
                    "engine_ms": 1.0, "step_ms": [1.0], "outcome": "accepted"} for s in sessions]
        expected = {(r["scenario"], r["engine"], 0) for r in records}
        self.assertTrue(self.criteria(sessions, records, expected)["summary"]["valid"])
        repeated = self.criteria(sessions, records + records[:1], expected)
        self.assertIn("10 of 10, 1 extra (NOT MET)", repeated["lines"][2])
        failed = records[:-1] + [records[-1] | {"outcome": "error", "error_source": "engine"}]
        self.assertEqual(self.criteria(sessions, failed, expected)["summary"], {"valid": False})


class FeatureTests(SimpleTestCase):
    def test_unknown_features_are_left_out_of_similarity_and_gap(self):
        a, b = {"spicy": 1.0, "rice": None}, {"spicy": 0.5, "rice": 1.0}
        self.assertEqual(metrics.similarity(a, b, ["spicy", "rice"]), 0.5)
        self.assertEqual(scenarios.gap(a, b), 0.5)
        self.assertEqual(metrics.similarity({"rice": None}, b, ["rice"]), 0.0)

    def test_questions_before_the_first_proposal(self):
        self.assertEqual(metrics.to_first_proposal({"trace": [question("a", "yes", 1)] * 2 + [proposal(1, 1)]}), 2)
        self.assertIsNone(metrics.to_first_proposal({"trace": [question("a", "yes", 1)]}))

    def test_the_simulated_user_answers_with_the_apps_five_answers(self):
        self.assertEqual(simulator.ANSWER_IDS, ("yes", "probably_yes", "any", "probably_no", "no"))
        self.assertNotIn("unknown", simulator.SYSTEM_PROMPT)
        with self.assertRaises(ValueError):
            simulator.Reply(answer="unknown")
