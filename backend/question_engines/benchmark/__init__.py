# AI-generated: written with Claude (Anthropic) and reviewed by the team.
"""Question engine benchmark: the personal RL policy (the app's default) vs the decision tree.

    build_engine_scenarios  -> scenarios.json   wanted menus + frozen candidate lists
    collect_engine_sessions -> sessions.jsonl   simulated users play the engines (LLM calls)
    play_engine_session     -> human sessions   a person plays every engine, hidden (user study, P21)
    validate_simulator      -> simulator check  the simulated user, asked what people were asked
    benchmark_engines       -> report.md        the sections below (no LLM call)
    run_engine_benchmark    -> all of it in engine_benchmark_results/NAME/

The main metrics, per situation and engine: questions per session, first-pick
acceptance rate, latency per session and cost per session. First pick is set against
baselines: proposing without a question, a random dish, and the other engine. The
pass criteria and the decision rule for the default engine are in report.py. The LLM
engine (switched off in the app) can still be played with --engines.

Situations (scenarios.py): the wanted menu is served, several served menus would
do, it is not served, or it is served next to a close alternative that no question
tells apart. Each scenario also has a certainty level: how often the user answers
vaguely or wrongly (simulator.py). The simulated user answers from the wanted
menu's name alone, so the decision tree is also tested against features that were
extracted wrongly. The engines face the same scenarios and the same answers.

A proposal is accepted when it is the wanted menu or a kind of it: wanting 볶음밥,
소고기볶음밥 is fine; wanting 닭고기볶음밥, it is not. When the wanted menu is not
served, the simulated user decides whether a proposal would do.
"""

SITUATIONS = ("in_menu", "multiple", "not_in_menu", "close_alternative")
COUNTS = {"in_menu": 40, "multiple": 20, "not_in_menu": 20, "close_alternative": 20}
CERTAINTY = ("high", "medium", "low")
ENGINES = ("decision_tree", "rl")  # played by default; STUDY_ENGINES orders every engine in tables
STUDY_ENGINES = ("decision_tree", "rl", "llm")  # the user study also plays the feature-only RL policy
REPEATS = 3  # sessions per scenario and engine, by default
STUDY_ROUNDS = len(SITUATIONS)  # user study: rounds per tester, one per situation, each on every engine


def engines_in(rows) -> tuple[str, ...]:
    """The engines that played in `rows` (sessions or their CSV rows), in STUDY_ENGINES order."""
    present = {row["engine"] for row in rows}
    return tuple(engine for engine in STUDY_ENGINES if engine in present)
