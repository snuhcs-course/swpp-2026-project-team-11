# AI-generated: written with Claude (Anthropic) and reviewed by the team.
"""python manage.py benchmark_engines --scenarios scenarios.json --sessions sessions.jsonl

Write the question engine benchmark (question_engines/benchmark/report.py):
report.md, summary.json, sessions.csv and one folder per section. No LLM call.
--human adds sessions played by people (the user study) and --simulator-check the
simulated user's agreement with them; --human-only in place of --sessions writes only the
user study, so a forgotten --sessions does not overwrite a full report.
--engines and --repeats are the plan the sessions are checked against (as collect_engine_sessions
played them): a run missing or adding sessions is reported without a verdict.
"""

from __future__ import annotations

import json
import pathlib

from django.core.management.base import BaseCommand, CommandError

from question_engines.benchmark import ENGINES, REPEATS, STUDY_ENGINES, report, scenarios

from .collect_engine_sessions import parse_list


def read_lines(paths) -> list[dict]:
    rows = []
    for path in paths:
        rows += [json.loads(line) for line in pathlib.Path(path).read_text(encoding="utf-8").splitlines() if line.strip()]
    return rows


class Command(BaseCommand):
    help = "Report the question engine benchmark (no LLM call)."

    def add_arguments(self, parser):
        parser.add_argument("--scenarios", required=True)
        parser.add_argument("--sessions", nargs="*", default=[], help="files from collect_engine_sessions")
        parser.add_argument("--human", nargs="*", default=[], help="files from play_engine_session")
        parser.add_argument("--human-only", action="store_true", help="no --sessions: write only the user study")
        parser.add_argument("--simulator-check", nargs="*", default=[], help="files from validate_simulator")
        parser.add_argument("--engines", default=",".join(ENGINES), help="the engines the plan plays")
        parser.add_argument("--repeats", type=int, default=REPEATS, help="the plan's sessions per scenario and engine")
        parser.add_argument("--output-dir", default="engine_benchmark_report")
        parser.add_argument("--no-plots", action="store_true")

    def handle(self, *args, **options):
        if bool(options["sessions"]) == options["human_only"]:
            raise CommandError("--sessions와 --human-only 중 하나만 주세요.")
        try:
            data = scenarios.load(options["scenarios"])
            records = read_lines(options["sessions"])
            human = read_lines(options["human"])
            checks = read_lines(options["simulator_check"])
            engines = parse_list(options["engines"], STUDY_ENGINES)
        except (OSError, ValueError) as error:
            raise CommandError(str(error)) from error
        if not records and not human:
            raise CommandError("세션 파일에 세션이 없습니다.")
        path = report.write(data, records, options["output_dir"], human=human, checks=checks,
                            plots=not options["no_plots"], engines=engines, repeats=options["repeats"])
        self.stdout.write(self.style.SUCCESS(f"세션 {len(records)}개, 사람 세션 {len(human)}개 -> {path}"))
