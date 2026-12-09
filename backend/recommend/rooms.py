"""Group rooms: friends on their own phones answer the same questions and get restaurants.

    create(name, allergies, language, settings) -> (Room, host Member)
    join(code, name, allergies, language)       -> (Room, Member)
    get(code)                                   -> Room | None
    room.start(member) / answer(member, question_id, answer_id) / recommend_now(member)
    room.another(member) / vote(member, pick, agree) / decide(member, pick) / leave(member)
    room.add_bot(member)                        -> the bot Member, for testing with one phone
    room.public_state(member)                   -> what that member's phone draws

A room has a four-digit code and 2 to 8 members. Each phone holds its member's secret
token. The host sets the meal, the areas (recommend/areas.py), the price ranges and how long a round
waits (one of ROUND_CHOICES seconds, ROUND_SECONDS unless picked), starts the questions,
may stop them early ("recommend now"), may ask for other restaurants ("find another")
and decides on a restaurant, once. Nobody joins after
the start, and a caller who tries JOIN_ATTEMPTS unknown codes waits JOIN_WINDOW seconds.
When the host leaves, the next member in join order who is still here becomes host.

In the lobby the host may add test bots ("Bot 1", "봇 1", ...), members without a phone
or allergies. At the start each bot picks a random dish of the room's and from then on
answers every question at once, as the decision-tree benchmark's ResponseOracle would for
that dish; bots never vote, host, or leave, and a room whose people have all left ends.
The state counts them (`bots`), so every phone can keep a test room out of its own telemetry.

Every round asks all members the same question (question_engines/group). A member who
has not answered the room's round time after the round began answers "unknown" (not sure), which
tells the engine nothing about them, unlike "any"; an answer cannot be changed. A member
who left answers "unknown" at once. Deadlines are
checked whenever the room is read or acted on, so phones polling the room move it on.

The result is up to two restaurants, each with where it is (`lat`, `lng` and the `address` of a
restaurant near a station, null for a cafeteria), every member's dish there, the restaurant's
other dishes (by meal and name, like a session's menu), and how well the place fits them: "great" among their best tenth of the restaurants they can eat at, otherwise
"good". Until the host decides, every member may agree with any of the restaurants; each
shows how many agree and whether this member does. A member who leaves takes their votes along. A member's allergies only remove dishes from their own choice. "Find another" adds
up to two restaurants the room has not been shown, with no votes yet, while one where everyone can
eat is left (`more`). The earlier ones stay at their positions with their votes, so members can still agree
with them and the host can still choose one; each pick's `batch` counts the finds before it (0 for the first result). For that the room keeps the group's result (each member's satisfaction and
menus at each restaurant, not the engine's tables) until the host decides or everyone has left. Rooms live in this process only, like sessions (recommend/sessions.py).

Each change of state, never a poll, is a room record in the interaction log (recommend/interaction_log.py):
create, join, start, the end of each round (how many answered, timed out or had left, and how many
bots answered), the result, the decision, each leave and the room's end; each counts the room's bots.
"""

from __future__ import annotations

import datetime
import random
import secrets
import statistics
import threading
import time
from collections import OrderedDict, deque
from dataclasses import dataclass, field, replace

import numpy as np

from menus.offers import safe_offers
from question_engines.decision_tree.contracts import Answer, answer_options, translate
from question_engines.decision_tree.evaluation import ResponseOracle
from question_engines.group import GroupConfig, GroupEngine, GroupResult
from question_engines.group.engine import MAX_MEMBERS, place, offer_identity

from . import interaction_log
from .prices import PRICE_BANDS
from .sessions import EngineUnavailable, StaleStep, load_candidates, restaurant_menus

ROUND_SECONDS = 15
ROUND_CHOICES = (10, 15, 30, 60)
TIMEOUT_ANSWER = Answer.UNKNOWN.value
ANSWER_IDS = {answer.value for answer in Answer}
MAX_ROOMS = 200
MAX_ROUNDS = GroupConfig().max_rounds
# A phone may try this many unknown codes per JOIN_WINDOW seconds: guessing a four-digit code takes long.
JOIN_ATTEMPTS = 10
JOIN_WINDOW = 60
GREAT_SHARE = 0.1
BOT_NAMES = {"en": "Bot {}", "ko": "봇 {}"}
clock = time.monotonic


class RoomError(Exception):
    """A request the room cannot take; `code` is the API error code."""

    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code


@dataclass(frozen=True)
class RoomSettings:
    date: datetime.date
    meal: str | None
    areas: tuple[str, ...]
    price_levels: tuple[int, ...] = tuple(PRICE_BANDS)
    round_seconds: int = ROUND_SECONDS


@dataclass
class Member:
    id: int
    name: str
    allergies: frozenset[str]
    language: str
    token: str = field(default_factory=lambda: secrets.token_urlsafe(24))
    left: bool = False
    bot: bool = False


class Room:
    def __init__(self, code: str, settings: RoomSettings):
        self.code = code
        self.settings = settings
        self.members: list[Member] = []
        self.host_id = 0
        self.status = "lobby"
        self.engine: GroupEngine | None = None
        self.result: GroupResult | None = None  # kept for "find another" until the host decides
        self.round_started = 0.0
        self.round_answers: dict[int, str] = {}
        self.rounds = 0  # the engine's count, kept once the engine is let go
        self.picks: list[dict] | None = None
        self.shown: set[int] = set()  # the engine's indices of every restaurant picked so far
        self.more = False
        self.menus: dict[tuple, list[dict]] = {}
        self.decided: int | None = None
        self.votes: list[set[int]] = []  # per pick, the members who agree with it
        self.bots: dict[int, ResponseOracle] = {}  # from the start, how each bot answers
        self.lock = threading.Lock()
        # For the interaction log (recommend/interaction_log.py): a random ID, not the code.
        self.interaction_id = secrets.token_hex(16)
        self.created_at = clock()
        self.started_at = self.result_at = None
        self.round_by: dict[int, tuple[str, float]] = {}  # member -> (self|timeout|left, seconds into the round)
        self.ended = False

    def _log(self, event: str, **fields) -> None:
        # The rounds a room runs on by itself once everyone has left are nobody's behaviour.
        if event in ("leave", "end") or self._people():
            interaction_log.record_room(self, event, **fields)

    def _since(self, then: float | None) -> float | None:
        return None if then is None else round(clock() - then, 1)

    def _finds(self) -> int:
        """How many times the host asked for other restaurants."""
        return self.picks[-1]["batch"] if self.picks else 0

    def _end(self, reason: str) -> None:
        if not self.ended:
            self.ended = True
            self._log("end", reason=reason, decided=self.decided is not None, finds=self._finds(),
                      total_s=self._since(self.created_at))

    def member(self, token: str | None) -> Member | None:
        return next((m for m in self.members if token and secrets.compare_digest(m.token, token)), None)

    def _add(self, name: str, allergies: frozenset[str], language: str) -> Member:
        if self.ended:
            raise RoomError("room_not_found", "No room is open with this code.")
        if self.status != "lobby":
            raise RoomError("room_started", "The questions have already started.")
        if len(self._present()) >= MAX_MEMBERS:
            raise RoomError("room_full", f"A room has at most {MAX_MEMBERS} people.")
        member = Member(len(self.members), name, allergies, language)
        self.members.append(member)
        return member

    def _present(self) -> list[Member]:
        return [m for m in self.members if not m.left]

    def _people(self) -> list[Member]:
        """The members still here who are not bots."""
        return [m for m in self._present() if not m.bot]

    def add_bot(self, member: Member) -> Member:
        self._require_host(member)
        number = sum(m.bot for m in self.members) + 1
        bot = self._add(BOT_NAMES[member.language].format(number), frozenset(), member.language)
        bot.bot = True
        self._log("join", member=bot.id)
        return bot

    def _require_host(self, member: Member) -> None:
        if member.id != self.host_id:
            raise RoomError("not_host", "Only the host can do that.")

    def start(self, member: Member) -> None:
        self._require_host(member)
        if self.status != "lobby":
            raise StaleStep("The questions have already started.")
        present = self._present()
        if len(present) < 2:
            self._log("start", outcome="too_few_members")
            raise RoomError("too_few_members", "A group needs at least two people.")
        # The engine numbers members 0..n-1; members who left the lobby are dropped for good.
        self.members = [replace(m, id=i) for i, m in enumerate(present)]
        self.host_id = next(m.id for m in self.members if m.token == member.token)
        s = self.settings
        candidates, schema, _ = load_candidates(s.date, s.meal, frozenset(), s.areas, s.price_levels)
        self.menus = restaurant_menus(candidates, place)
        offers = _offers(candidates)
        excluded = []
        offer_filters = []
        try:
            for m in self.members:
                if m.allergies:
                    allowed, _, _ = load_candidates(s.date, s.meal, m.allergies, s.areas, s.price_levels)
                    excluded.append(offers - safe_offers(candidates, allowed))
                    offer_filters.append({offer_identity(c["food_id"], o) for c in allowed for o in c["offers"]})
                else:
                    excluded.append(set())
                    offer_filters.append({offer_identity(c["food_id"], o) for c in candidates for o in c["offers"]})
            self.engine = GroupEngine(candidates, schema, excluded, config=GroupConfig(max_rounds=MAX_ROUNDS, language="en"), offer_filters=offer_filters)
        except ValueError as error:
            self._log("start", outcome="group_unavailable", candidate_count=len(candidates))
            raise RoomError("group_unavailable", str(error)) from error
        catalog, rng = self.engine.catalog, random.Random()
        self.bots = {m.id: ResponseOracle(catalog, rng.choice(catalog.candidates).food_id, rng.randrange(2**32), m.id)
                     for m in self.members if m.bot}
        self.status = "asking"
        self.started_at = clock()
        self._log("start", allergic_members=sum(bool(m.allergies) for m in self.members),
                  candidate_count=len(candidates), waited_s=self._since(self.created_at))
        self._new_round()

    def _new_round(self) -> None:
        self.round_started = clock()
        self.round_answers = {}
        self.round_by = {}
        if self.engine.finished:
            self._finish()
            return
        self._answer_for([m.id for m in self.members if m.left or m.bot], "left")

    def _answer_for(self, member_ids: list[int], by: str) -> None:
        """Answers for those members until the round they were in ends: a bot as its dish would,
        anyone else "unknown", `by` saying why."""
        round_ = self.engine.round
        for member_id in member_ids:
            if self.status != "asking" or self.engine.round != round_:
                return
            step = self.engine.questions().get(member_id)
            if step is None:
                continue
            if member_id in self.bots:
                self._give(self.members[member_id], self.bots[member_id].answer(step["question_id"]), "bot")
            else:
                self._give(self.members[member_id], TIMEOUT_ANSWER, by)

    def _give(self, member: Member, answer_id: str, by: str) -> None:
        """Records one answer; when it completes the round, moves to the next round or the result."""
        step = self.engine.questions()[member.id]
        before = self.engine.round
        self.engine.answer(member.id, step["question_id"], answer_id)
        self.round_answers[member.id] = answer_id
        self.round_by[member.id] = (by, clock() - self.round_started)
        if self.engine.round != before:
            self._log_round(step["question_id"])
        if self.engine.round != before or self.engine.finished:
            self._new_round()

    def _log_round(self, question_id: str) -> None:
        """Counts how the round's answers came, never who gave which."""
        ways = [way for way, _ in self.round_by.values()]
        own = [seconds for way, seconds in self.round_by.values() if way == "self"]
        self._log("round", question_id=question_id, answered=ways.count("self"), timeout=ways.count("timeout"),
                  left=ways.count("left"), bot=ways.count("bot"), answer_s=round(statistics.median(own), 1) if own else None,
                  round_s=self._since(self.round_started))

    def tick(self) -> None:
        """Answers for everyone still silent once the round's time is up."""
        if self.status == "asking" and clock() - self.round_started >= self.settings.round_seconds:
            self._answer_for(sorted(self.engine.questions()), "timeout")

    def answer(self, member: Member, question_id: str, answer_id: str) -> None:
        self.tick()
        if answer_id not in ANSWER_IDS:
            raise ValueError(f"Unknown answer_id: {answer_id!r}")
        step = self.engine.questions().get(member.id) if self.status == "asking" else None
        if step is None or step["question_id"] != question_id:
            raise StaleStep("That question is no longer waiting for your answer.")
        self._give(member, answer_id, "self")

    def recommend_now(self, member: Member) -> None:
        self._require_host(member)
        self.tick()
        if self.status != "asking":
            raise StaleStep("The questions are over.")
        self.engine.stop()
        self._finish("recommend_now")

    def _finish(self, how: str = "engine") -> None:
        self.status = "done"
        self.result, self.rounds, self.engine = GroupResult(self.engine), self.engine.round, None
        self._choose()
        self.result_at = clock()
        self._log("result", how=how, picks=len(self.picks), asking_s=self._since(self.started_at))

    def _choose(self) -> None:
        """Adds up to two restaurants the room has not been shown yet, with no votes, after the earlier ones."""
        result = self.result.recommendation(self.shown)
        batch = self.picks[-1]["batch"] + 1 if self.picks else 0
        satisfaction = self.result.satisfaction
        picks = []
        for pick in result["picks"]:
            at, r = (pick["restaurant"], pick["lat"], pick["lng"]), pick["index"]
            suggested = {food["food_id"] for food in pick["menus"] if food}
            picks.append({
                "restaurant": pick["restaurant"], "kind": pick["kind"], "batch": batch,
                "lat": pick["lat"], "lng": pick["lng"],
                "address": next((food["offers"][0]["address"] for food in pick["menus"] if food), None),
                "menus": [{"member_id": m.id, "food": food, "fit": _fit(satisfaction[m.id], r)}
                          for m, food in zip(self.members, pick["menus"])],
                "others": [dish for dish in self.menus.get(at, []) if dish["food_id"] not in suggested]})
        # All at once, so a failure above leaves the picks and their votes as they were.
        self.picks, self.votes, self.more = (self.picks or []) + picks, self.votes + [set() for _ in picks], result["more"]
        self.shown.update(pick["index"] for pick in result["picks"])

    def another(self, member: Member) -> None:
        """Adds restaurants the room has not been shown yet; the earlier picks keep their positions and votes."""
        self._require_host(member)
        if self.status != "done" or not self.more:
            raise StaleStep("There is no other restaurant to suggest.")
        self._choose()

    def _let_go(self) -> None:
        """Drops what later picks would need, once there will be none."""
        self.result, self.menus, self.more = None, {}, False

    def _pick(self, pick: int) -> int:
        """Checks a pick's position: two branches of one chain share a name."""
        if self.status != "done":
            raise StaleStep("There is no result yet.")
        if type(pick) is not int or not 0 <= pick < len(self.picks):
            raise ValueError("pick must be the position of a suggested restaurant.")
        return pick

    def vote(self, member: Member, pick: int, agree: bool) -> None:
        if self.decided is not None:
            raise StaleStep("The host has already decided.")
        self._pick(pick)
        if type(agree) is not bool:
            raise ValueError("agree must be true or false.")
        (self.votes[pick].add if agree else self.votes[pick].discard)(member.id)

    def decide(self, member: Member, pick: int) -> None:
        """Once only: phones stop polling at the decision, so a second one would reach nobody."""
        self._require_host(member)
        if self.decided is not None:
            raise StaleStep("The host has already decided.")
        self.decided = self._pick(pick)
        self._let_go()
        self._log("decide", pick=pick, batch=self.picks[pick]["batch"], votes=len(self.votes[pick]),
                  finds=self._finds(), deciding_s=self._since(self.result_at), total_s=self._since(self.created_at))

    def leave(self, member: Member) -> None:
        if member.left:
            return
        member.left = True
        if self.decided is None:  # the decided restaurant keeps the votes it was chosen with
            for voters in self.votes:
                voters.discard(member.id)
        present = self._people()
        was_host = member.id == self.host_id
        if was_host and present:
            # Everyone who joined before the host has left, so the next one still here is the first.
            self.host_id = present[0].id
        self._log("leave", member=member.id, was_host=was_host)
        if self.status == "asking":
            self._answer_for([member.id], "left")
        if self.status == "done" and not present:
            self._let_go()
        if not present:
            self._end("all_left")

    def public_state(self, member: Member) -> dict:
        self.tick()
        asking = self.status == "asking"
        limit = self.settings.round_seconds
        pending = self.engine.questions() if asking else {}
        question = None
        if asking:
            step = next(iter(pending.values()))
            question = {"question_id": step["question_id"], "text": translate(step["text"], member.language),
                        "options": answer_options(member.language)}
        return {
            "code": self.code,
            "status": self.status,
            "date": self.settings.date.isoformat(),
            "meal": self.settings.meal,
            "me": member.id,
            "host": self.host_id,
            "members": [{"id": m.id, "name": m.name, "allergies": sorted(m.allergies), "left": m.left,
                         "answered": asking and m.id not in pending} for m in self.members],
            "bots": sum(m.bot for m in self.members),
            "round": self.engine.round if self.engine else self.rounds,
            "max_rounds": MAX_ROUNDS,
            "question": question,
            "my_answer": self.round_answers.get(member.id) if asking else None,
            "seconds_left": max(0.0, round(limit - (clock() - self.round_started), 1)) if asking else None,
            "round_seconds": limit,
            "more": self.more,
            "picks": None if self.picks is None else [
                {**pick, "votes": len(voters), "voted": member.id in voters}
                for pick, voters in zip(self.picks, self.votes)],
            "decided": self.decided,
        }


def _offers(candidates: list) -> set:
    """Every (food ID, place) a catalogue offers, as the engine's `excluded` names them."""
    return {(c["food_id"], place(o)) for c in candidates for o in c["offers"]}


def _fit(satisfaction: np.ndarray, r: int) -> str:
    """"great" when restaurant r is among the member's best tenth of the places they can eat at, else "good"."""
    own = satisfaction[satisfaction > 0]
    return "great" if satisfaction[r] >= np.quantile(own, 1 - GREAT_SHARE) else "good"


_rooms: OrderedDict[str, Room] = OrderedDict()
_rooms_lock = threading.Lock()
_failed_joins: dict[str, deque] = {}


def _register(room_settings: RoomSettings) -> Room:
    with _rooms_lock:
        code = f"{secrets.randbelow(10000):04d}"
        while code in _rooms:
            code = f"{secrets.randbelow(10000):04d}"
        room = Room(code, room_settings)
        _rooms[code] = room
        while len(_rooms) > MAX_ROOMS:
            # Logged without that room's lock, which a slow start may hold for seconds; the record only reads.
            _rooms.popitem(last=False)[1]._end("evicted")
    return room


def create(name: str, allergies: frozenset[str], language: str, room_settings: RoomSettings) -> tuple[Room, Member]:
    room = _register(room_settings)
    with room.lock:
        host = room._add(name, allergies, language)
        room._log("create")
        return room, host


def join(code: str, name: str, allergies: frozenset[str], language: str, client: str) -> tuple[Room, Member]:
    """`client` names the caller for the limit on unknown codes (JOIN_ATTEMPTS per JOIN_WINDOW)."""
    with _rooms_lock:
        now = clock()
        tries = _failed_joins.setdefault(client, deque(maxlen=JOIN_ATTEMPTS))
        while tries and now - tries[0] >= JOIN_WINDOW:
            tries.popleft()
        if len(tries) == JOIN_ATTEMPTS:
            raise RoomError("too_many_attempts", "Too many wrong codes. Try again in a minute.")
        room = _rooms.get(code)
        if room is None:
            tries.append(now)
            if len(_failed_joins) > MAX_ROOMS * 10:  # forget callers whose tries have all expired
                for key in [k for k, t in _failed_joins.items() if not t or now - t[-1] >= JOIN_WINDOW]:
                    del _failed_joins[key]
            raise RoomError("room_not_found", "No room is open with this code.")
    with room.lock:
        try:
            member = room._add(name, allergies, language)
        except RoomError as error:
            room._log("join", outcome=error.code)
            raise
        room._log("join", member=member.id)
        return room, member


def get(code: str) -> Room | None:
    with _rooms_lock:
        return _rooms.get(code)


__all__ = ["EngineUnavailable", "Room", "RoomError", "RoomSettings", "StaleStep", "create", "get", "join"]
