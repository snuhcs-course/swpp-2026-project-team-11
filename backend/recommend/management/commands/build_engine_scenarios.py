# AI-generated: written with Claude (Anthropic) and reviewed by the team.
"""python manage.py build_engine_scenarios --date 2026-10-20 [--date ...] [--area ...] --output scenarios.json

Make the scenarios the engines and the human test play, on the given menus:
--counts users per situation (default in_menu:40, multiple:20, not_in_menu:20,
close_alternative:20), with certainty levels taken in turn. Each menu is loaded
as a session loads it (load_candidates: the --area picks, no allergy, every price),
and its candidate list is copied into the file. The not-served targets are the campus
menus of the OTHER_DAYS days before each date. See question_engines/benchmark/scenarios.py.
No LLM call.
"""

from __future__ import annotations

import datetime

from django.core.management.base import BaseCommand, CommandError
from django.utils import timezone

from menus.features.schema import FEATURE_VERSION
from menus.services import get_catalog
from question_engines.benchmark import COUNTS, SITUATIONS, scenarios
from recommend.areas import AREAS
from recommend.sessions import load_candidates

DEFAULT_COUNTS = ",".join(f"{situation}:{count}" for situation, count in COUNTS.items())
OTHER_DAYS = 7


def parse_counts(text) -> dict[str, int]:
    """"in_menu:40,multiple:20" -> {"in_menu": 40, "multiple": 20}."""
    counts = {}
    for part in filter(None, (p.strip() for p in text.split(","))):
        situation, _, count = part.partition(":")
        if situation not in SITUATIONS or not count.isdigit() or int(count) < 1:
            raise CommandError(f"--counts takes situation:count pairs from {', '.join(SITUATIONS)}: {part!r}")
        counts[situation] = int(count)
    if not counts:
        raise CommandError("--counts is empty.")
    return counts


def load_menus(dates, meals, areas, write) -> dict:
    menus = {}
    for date in dates:
        for meal in meals:
            candidates, _, _ = load_candidates(date, meal, frozenset(), tuple(areas))
            if candidates:
                menus[scenarios.menu_id(date, meal)] = {"date": date.isoformat(), "meal": meal, "areas": list(areas),
                                                        "feature_version": FEATURE_VERSION, "candidates": candidates}
            else:
                write(f"{date} {meal}: 태깅된 후보가 없어 건너뜁니다.")
    if not menus:
        raise CommandError("후보가 있는 메뉴가 없습니다. run_daily_pipeline이나 loaddata를 먼저 하세요.")
    return menus


def not_served(dates, meals) -> list[dict]:
    """The campus menus of the OTHER_DAYS days before each date, once per name."""
    seen = {}
    for date in dates:
        for back in range(1, OTHER_DAYS + 1):
            for meal in meals:
                for c in get_catalog(date - datetime.timedelta(days=back), meal)[0]:
                    seen.setdefault(c["display_name"], {"name": c["display_name"], "features": c["features"],
                                                        "food_group": c["food_group"]})
    return list(seen.values())


def build(dates, meals, areas, counts, seed, write) -> dict:
    menus = load_menus(dates, meals, areas, write)
    others = not_served(dates, meals)
    try:
        return scenarios.build(menus, others, counts, seed)
    except ValueError as error:
        raise CommandError(str(error)) from error


class Command(BaseCommand):
    help = "Build the scenarios for the question engine benchmark."

    def add_arguments(self, parser):
        parser.add_argument("--output", required=True)
        parser.add_argument("--date", type=datetime.date.fromisoformat, action="append",
                            help="a menu date; repeat for several (default: today in Asia/Seoul)")
        parser.add_argument("--meal", action="append", choices=("BR", "LU", "DN"),
                            help="repeat for several (default: LU)")
        parser.add_argument("--area", action="append", choices=AREAS, help="repeat for several (default: campus)")
        parser.add_argument("--counts", default=DEFAULT_COUNTS, help=f"default: {DEFAULT_COUNTS}")
        parser.add_argument("--seed", type=int, default=0)

    def handle(self, *args, **options):
        counts = parse_counts(options["counts"])
        data = build(options["date"] or [timezone.localdate()], options["meal"] or ["LU"], options["area"] or ["campus"],
                     counts, options["seed"], lambda text: self.stdout.write(self.style.WARNING(text)))
        scenarios.save(options["output"], data)
        made = ", ".join(f"{s} {sum(x['situation'] == s for x in data['scenarios'])}" for s in counts)
        self.stdout.write(self.style.SUCCESS(f"메뉴 {len(data['menus'])}개, 시나리오 {made} -> {options['output']}"))
