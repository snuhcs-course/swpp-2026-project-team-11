"""HTTP glue between the Android client and the question engine.

    POST /api/sessions/  {"date"?, "meal"?, "engine"?, "allergies"?, "areas"?, "price_levels"?,
                          "language"?, "app_events"?}                      -> 201 state
    GET  /api/sessions/<id>/                                               -> state
    POST /api/sessions/prewarm/  {"meal"?, "areas"?, "allergies"?}             -> 204
    POST /api/sessions/<id>/answer/          {"question_id", "answer_id"}  -> state
    POST /api/sessions/<id>/feedback/        {"guess_id", "accepted"}      -> state
    POST /api/sessions/<id>/recommend-now/                                 -> state
    POST /api/sessions/<id>/undo/                                          -> state
    POST /api/sessions/<id>/ban/  {"food_id" | "food_group", "banned"}     -> state
    GET  /api/sessions/<id>/reason/              -> {"food_id", "reason", "source"}
    GET  /api/sessions/<id>/menu/?restaurant=<name>  -> {"restaurant", "dishes"}
    POST /api/sessions/<id>/event/  {"event", "restaurant"?}               -> 204
    GET  /api/health/                                                      -> {"status": "ok"}

Every success returns the same session state (see `RecommendSession.public_state`),
so the client always redraws from one shape. Errors are
`{"error": {"code", "message"}}`; a 409 `stale_step` also carries the current
`state`, so a double tap redraws instead of failing.

`reason` explains the dish of the current guess or recommendation in one or two
sentences of the session's language (recommend/reasons.py). The phone asks for it
after drawing the result, as it can take an LLM call; `source` is "llm", or
"template" when the server has no key or the LLM failed. With no dish on screen
it is a 409 `stale_step` with the state.

`menu` lists what one restaurant serves among the session's dishes, for the result
screen: each dish is {"food_id", "display_name", "meal", "price"}, breakfast first and
by name within a meal. A restaurant the session does not know has no dishes; a
missing `restaurant` is a 400.

`event` tells the interaction log what the user did in the app with the step on screen,
which no other request shows: one of SESSION_EVENTS, such as leaving for the start screen
(`home`) or opening directions to a `restaurant`. It changes nothing in the session and is a
204 even when the log is off; an unknown event, or a restaurant the session does not serve
from, is a 400, so the log holds no text the app made up. An app that sends events says so
with `"app_events": true` when it creates the session, which the log keeps at the start; the
report counts completion among those sessions only, including the ones that never sent an event.

`ban` keeps one dish (`food_id`) or every dish of a `food_group` out of the rest of the
session (`banned` true), or lets it back (false). The step on screen does not change;
the next action that would show a banned dish skips it, and an undo that would goes
back further (recommend/sessions.py).

A created session's reply carries a `Server-Timing` header with the milliseconds spent
reading the candidates and building and starting the engine (`candidates`, `engine`).

`prewarm` prepares what a session with these fields would read, so the phone can ask for
it when it opens and when the user changes them, and Start does not wait for it. It
creates no session and records nothing.

A session created with a signed-in user's `Authorization: Token ...` belongs to that
user: each dish it proposes (a guess or the recommendation) joins the user's history once
(accounts/history.py, GET /api/auth/history/). A missing or invalid token is a guest.

`health` touches nothing; it is for checking from a browser that the server can
be reached, for example through the tunnel of `manage.py serve_public`.

`engine` can be "decision_tree", "rl" or "llm". RL requires v2 features for a nonempty
catalogue. Missing RL features or unavailable LLM configuration return 503
`engine_unavailable`.

`price_levels` lists the price ranges the user picked, at least one of 1, 2 and 3, the number of
₩ signs (recommend/prices.py PRICE_BANDS); only dishes priced in one of those bands are proposed.
All three, null or missing is any price, dishes of unknown price included. An APK from before
i5-A7 sends one `price_level` instead (null for any price), which is read as a list of it.

`allergies` lists keys of menus/allergens.py ALLERGEN_KEYS, as the phone stores
them; no dish that may contain one is proposed. `language` is "en" (default) or "ko":
every text the session sends is in it, except dish and cafeteria names, which stay Korean.

`areas` lists where the user picked to eat (recommend/areas.py), at least one of "campus", the
day's SNU cafeteria menu, and "snu_station" and "nakseongdae", the restaurants near that
station; the session serves all of them. Null or missing reads the single `area` of an APK
from before i5-A7: one of those or "all" for every one; null or missing is campus, or every
area for an APK from before areas that sends `source` "all" or "general". The phone sends no
location. Only campus-only sessions support "llm"; asking for it with any other area is a 400
`area_llm_unsupported`. An omitted engine uses the server default, falling back to the decision
tree beyond campus if that default is "llm".
"""

from __future__ import annotations

import datetime
import json

from django.conf import settings
from django.http import HttpResponse, JsonResponse
from django.utils import timezone
from django.views.decorators.csrf import csrf_exempt
from django.views.decorators.http import require_GET, require_POST

from menus.allergens import ALLERGEN_KEYS
from question_engines.decision_tree.contracts import LANGUAGES

from accounts import history
from accounts.tokens import user_for

from . import interaction_log, rooms, sessions
from .areas import AREAS
from .prices import PRICE_BANDS

MEALS = ("BR", "LU", "DN")


def _error(status: int, code: str, message: str, **extra) -> JsonResponse:
    return JsonResponse({"error": {"code": code, "message": message}, **extra}, status=status)


def _body(request) -> dict:
    if not request.body:
        return {}
    payload = json.loads(request.body)
    if not isinstance(payload, dict):
        raise ValueError("Expected a JSON object body.")
    return payload


def _price_levels(payload: dict) -> tuple[int, ...]:
    """The picked bands in order. Without `price_levels`, an APK from before i5-A7 sends one
    `price_level`, or none for any price."""
    levels = payload.get("price_levels")
    if levels is None:
        level = payload.get("price_level")
        if level is None:
            return tuple(PRICE_BANDS)
        if type(level) is not int or level not in PRICE_BANDS:
            raise ValueError(f"price_level must be one of {', '.join(map(str, PRICE_BANDS))}.")
        return (level,)
    if (not isinstance(levels, list) or not levels
            or any(type(level) is not int or level not in PRICE_BANDS for level in levels)):
        raise ValueError(f"price_levels must be a non-empty list of {', '.join(map(str, PRICE_BANDS))}.")
    return tuple(level for level in PRICE_BANDS if level in levels)


def _areas(payload: dict) -> tuple[str, ...]:
    """The picked areas in AREAS order. Without `areas`, an APK from before i5-A7 sends one
    `area` ("all" is every one), and null or missing is campus, except for an APK from before
    areas, which sends `source` "all" and keeps every restaurant until it updates."""
    areas = payload.get("areas")
    if areas is None:
        area = payload.get("area") or ("all" if payload.get("source") in ("general", "all") else "campus")
        if area == "all":
            return AREAS
        if area not in AREAS:
            raise ValueError(f"area must be one of {', '.join(AREAS)}, all.")
        return (area,)
    if not isinstance(areas, list) or not areas or any(area not in AREAS for area in areas):
        raise ValueError(f"areas must be a non-empty list of {', '.join(AREAS)}.")
    return tuple(area for area in AREAS if area in areas)


def _catalogue_fields(payload: dict) -> tuple[str | None, tuple[str, ...], frozenset[str]]:
    meal = payload.get("meal")
    if meal is not None and meal not in MEALS:
        raise ValueError("meal must be one of BR, LU, DN.")
    areas = _areas(payload)
    allergies = payload.get("allergies")
    if allergies is not None and (not isinstance(allergies, list)
                                  or any(key not in ALLERGEN_KEYS for key in allergies)):
        raise ValueError(f"allergies must be a list of {', '.join(ALLERGEN_KEYS)}.")
    return meal, areas, frozenset(allergies or ())


@require_GET
def health(request):
    return JsonResponse({"status": "ok"})


@csrf_exempt
@require_POST
def create_session(request):
    try:
        payload = _body(request)
        date = payload.get("date")
        if date is not None:
            if not isinstance(date, str):
                raise ValueError("date must be an ISO date string such as 2026-11-02.")
            date = datetime.date.fromisoformat(date)
        meal, areas, allergies = _catalogue_fields(payload)
        engine = payload.get("engine")
        if engine is not None and engine not in sessions.ENGINES:
            raise ValueError(f"engine must be one of {', '.join(sessions.ENGINES)}.")
        price_levels = _price_levels(payload)
        language = payload.get("language", "en")
        if language not in LANGUAGES:
            raise ValueError(f"language must be one of {', '.join(LANGUAGES)}.")
        app_events = payload.get("app_events", False)
        if type(app_events) is not bool:
            raise ValueError("app_events must be true or false.")
    except ValueError as error:  # includes json.JSONDecodeError
        return _error(400, "invalid_request", str(error))
    if areas != ("campus",) and engine == "llm":
        return _error(400, "area_llm_unsupported", "Outside campus, the decision tree and RL engines are supported.")
    user = user_for(request)
    try:
        session = sessions.create(date, meal, engine, allergies, areas, language, price_levels,
                                  user.pk if user else None)
    except sessions.EngineUnavailable as error:
        return _error(503, "engine_unavailable", str(error))
    session.app_events = app_events
    state = session.public_state()
    interaction_log.record(session, "start", after=state["step"])
    history.record(session, state["step"])
    response = JsonResponse(state, status=201)
    response["Server-Timing"] = ", ".join(f"{name};dur={seconds * 1000:.1f}" for name, seconds in session.timings.items())
    return response


@csrf_exempt
@require_POST
def prewarm(request):
    try:
        meal, areas, allergies = _catalogue_fields(_body(request))
    except ValueError as error:
        return _error(400, "invalid_request", str(error))
    sessions.prewarm(meal, allergies, areas)
    return HttpResponse(status=204)


@require_GET
def session_state(request, session_id: str):
    session = sessions.get(session_id)
    if session is None:
        return _error(404, "session_not_found", "No such session. Start a new one.")
    with session.lock:
        return JsonResponse(session.public_state())


def _action(request, session_id: str, event: str, apply):
    """Run one engine action under the session lock and return the new state."""
    session = sessions.get(session_id)
    if session is None:
        return _error(404, "session_not_found", "No such session. Start a new one.")
    with session.lock:
        before = session.engine.next_step()
        try:
            body = _body(request)
            apply(session, body)
        except sessions.StaleStep as error:
            state = session.public_state()
            interaction_log.record(session, event, before=before, after=state["step"], outcome="stale_step")
            return _error(409, "stale_step", str(error), state=state)
        except KeyError as error:
            interaction_log.record(session, event, before=before, outcome="invalid_request")
            return _error(400, "invalid_request", f"Missing field: {error.args[0]}")
        except ValueError as error:
            interaction_log.record(session, event, before=before, outcome="invalid_request")
            return _error(400, "invalid_request", str(error))
        state = session.public_state()
        interaction_log.record(session, event, before=before, after=state["step"],
                               answer_id=body.get("answer_id") if event == "answer" else None,
                               accepted=body.get("accepted") if event == "feedback" else None)
        history.record(session, state["step"])
        return JsonResponse(state)


@require_GET
def reason(request, session_id: str):
    session = sessions.get(session_id)
    if session is None:
        return _error(404, "session_not_found", "No such session. Start a new one.")
    try:
        return JsonResponse(session.reason())
    except sessions.StaleStep as error:
        with session.lock:
            return _error(409, "stale_step", str(error), state=session.public_state())


@require_GET
def menu(request, session_id: str):
    session = sessions.get(session_id)
    if session is None:
        return _error(404, "session_not_found", "No such session. Start a new one.")
    restaurant = request.GET.get("restaurant")
    if not restaurant:
        return _error(400, "invalid_request", "Missing parameter: restaurant")
    with session.lock:
        # Only a restaurant the session serves from is named in the log, never text the app sent.
        interaction_log.record(session, "menu", before=session.engine.next_step(),
                               restaurant=restaurant if restaurant in session.menus else None)
    return JsonResponse(session.menu(restaurant))


# What the app reports with POST /api/sessions/<id>/event/: back to the start screen, back to a
# session left that way, directions or a bookmark for a restaurant, the app going to the background.
SESSION_EVENTS = ("home", "resume", "directions", "bookmark", "background")


@csrf_exempt
@require_POST
def session_event(request, session_id: str):
    session = sessions.get(session_id)
    if session is None:
        return _error(404, "session_not_found", "No such session. Start a new one.")
    try:
        body = _body(request)
        event = body.get("event")
        if event not in SESSION_EVENTS:
            raise ValueError(f"event must be one of {', '.join(SESSION_EVENTS)}.")
        restaurant = body.get("restaurant")
        if restaurant is not None and not (isinstance(restaurant, str) and restaurant in session.menus):
            raise ValueError("restaurant must be one the session serves from.")
    except ValueError as error:  # includes json.JSONDecodeError
        return _error(400, "invalid_request", str(error))
    with session.lock:
        interaction_log.record(session, event, before=session.engine.next_step(), restaurant=restaurant)
    return HttpResponse(status=204)


@csrf_exempt
@require_POST
def answer(request, session_id: str):
    return _action(request, session_id, "answer",
                   lambda s, body: s.answer(body["question_id"], body["answer_id"]))


@csrf_exempt
@require_POST
def feedback(request, session_id: str):
    def apply(session, body):
        if type(body["accepted"]) is not bool:
            raise ValueError("accepted must be true or false.")
        session.feedback(body["guess_id"], body["accepted"])
    return _action(request, session_id, "feedback", apply)


@csrf_exempt
@require_POST
def recommend_now(request, session_id: str):
    return _action(request, session_id, "recommend_now", lambda s, body: s.recommend_now())


@csrf_exempt
@require_POST
def undo(request, session_id: str):
    return _action(request, session_id, "undo", lambda s, body: s.undo())


@csrf_exempt
@require_POST
def ban(request, session_id: str):
    return _action(request, session_id, "ban",
                   lambda s, body: s.ban(body.get("food_id"), body.get("food_group"), body["banned"]))


# Group rooms (recommend/rooms.py). Every room request but create and join sends the
# member's token from those replies as `X-Member-Token`.
#
#   POST /api/rooms/        {"name"?, "allergies"?, "language"?, "date"?, "meal"?, "areas"?,
#                            "price_levels"?, "round_seconds"?}        -> 201 {"token", "state"}
#   POST /api/rooms/join/   {"code", "name"?, "allergies"?, "language"?} -> 201 {"token", "state"}
#   GET  /api/rooms/<code>/                                             -> state
#   POST /api/rooms/<code>/bots/                          (host)        -> state (adds a test bot in the lobby)
#   POST /api/rooms/<code>/start/                         (host)        -> state
#   POST /api/rooms/<code>/answer/  {"question_id", "answer_id"}        -> state
#   POST /api/rooms/<code>/recommend-now/                 (host)        -> state
#   POST /api/rooms/<code>/another/                       (host)        -> state (adds picks after the earlier ones)
#   POST /api/rooms/<code>/vote/    {"pick", "agree"}                   -> state
#   POST /api/rooms/<code>/decide/  {"pick"}              (host)        -> state
#   POST /api/rooms/<code>/leave/                                       -> 204
#
# `areas` and `price_levels`, and the single `area` and `price_level` of older APKs, are read as for
# sessions. A signed-in member (`Authorization: Token ...`) is shown by username; anyone else sends
# a `name`. Errors: 404 room_not_found, 429 too_many_attempts (wrong codes), 403 not_member or not_host,
# 409 room_started, room_full, too_few_members, group_unavailable or stale_step (with the state).

MAX_NAME = 20


def _member_fields(request, payload: dict) -> tuple[str, frozenset[str], str]:
    user = user_for(request)
    name = user.username if user else payload.get("name")
    if not isinstance(name, str) or not name.strip() or len(name.strip()) > MAX_NAME:
        raise ValueError(f"name must be 1 to {MAX_NAME} characters.")
    allergies = payload.get("allergies", [])
    if not isinstance(allergies, list) or any(key not in ALLERGEN_KEYS for key in allergies):
        raise ValueError(f"allergies must be a list of {', '.join(ALLERGEN_KEYS)}.")
    language = payload.get("language", "en")
    if language not in LANGUAGES:
        raise ValueError(f"language must be one of {', '.join(LANGUAGES)}.")
    return name.strip(), frozenset(allergies), language


def _joined(room, member) -> JsonResponse:
    with room.lock:
        return JsonResponse({"token": member.token, "state": room.public_state(member)}, status=201)


@csrf_exempt
@require_POST
def create_room(request):
    try:
        payload = _body(request)
        name, allergies, language = _member_fields(request, payload)
        date = payload.get("date")
        if date is not None:
            if not isinstance(date, str):
                raise ValueError("date must be an ISO date string such as 2026-11-02.")
            date = datetime.date.fromisoformat(date)
        meal = payload.get("meal")
        if meal is not None and meal not in MEALS:
            raise ValueError("meal must be one of BR, LU, DN.")
        areas = _areas(payload)
        price_levels = _price_levels(payload)
        round_seconds = payload.get("round_seconds", rooms.ROUND_SECONDS)
        if type(round_seconds) is not int or round_seconds not in rooms.ROUND_CHOICES:
            raise ValueError(f"round_seconds must be one of {', '.join(map(str, rooms.ROUND_CHOICES))}.")
    except ValueError as error:
        return _error(400, "invalid_request", str(error))
    room_settings = rooms.RoomSettings(date or settings.RECOMMEND_DEFAULT_DATE or timezone.localdate(),
                                       meal, areas, price_levels, round_seconds)
    return _joined(*rooms.create(name, allergies, language, room_settings))


@csrf_exempt
@require_POST
def join_room(request):
    try:
        payload = _body(request)
        code = payload.get("code")
        if not isinstance(code, str):
            raise ValueError("code must be the room's four digits.")
        name, allergies, language = _member_fields(request, payload)
    except ValueError as error:
        return _error(400, "invalid_request", str(error))
    try:
        joined = rooms.join(code, name, allergies, language, _client(request))
    except rooms.RoomError as error:
        status = {"room_not_found": 404, "too_many_attempts": 429}.get(error.code, 409)
        return _error(status, error.code, str(error))
    return _joined(*joined)


def _client(request) -> str:
    """Who is calling, for the limit on wrong codes. Behind the Cloudflare tunnel every request comes from
    the tunnel, so its CF-Connecting-IP header names the caller."""
    return request.headers.get("CF-Connecting-IP") or request.META.get("REMOTE_ADDR", "")


def _room_request(request, code: str, apply=None):
    """Finds the room and the caller, runs `apply` under the room lock, returns the caller's state."""
    room = rooms.get(code)
    if room is None:
        return _error(404, "room_not_found", "No room is open with this code.")
    with room.lock:
        member = room.member(request.headers.get("X-Member-Token"))
        if member is None or member.left:
            return _error(403, "not_member", "You are not in this room.")
        if apply is not None:
            try:
                apply(room, member, _body(request))
            except rooms.StaleStep as error:
                return _error(409, "stale_step", str(error), state=room.public_state(member))
            except rooms.RoomError as error:
                return _error(403 if error.code == "not_host" else 409, error.code, str(error))
            except rooms.EngineUnavailable as error:
                return _error(503, "engine_unavailable", str(error))
            except KeyError as error:
                return _error(400, "invalid_request", f"Missing field: {error.args[0]}")
            except ValueError as error:
                return _error(400, "invalid_request", str(error))
        return JsonResponse(room.public_state(member))


@require_GET
def room_state(request, code: str):
    return _room_request(request, code)


@csrf_exempt
@require_POST
def add_room_bot(request, code: str):
    return _room_request(request, code, lambda room, member, body: room.add_bot(member))


@csrf_exempt
@require_POST
def start_room(request, code: str):
    return _room_request(request, code, lambda room, member, body: room.start(member))


@csrf_exempt
@require_POST
def answer_room(request, code: str):
    return _room_request(request, code, lambda room, member, body:
                         room.answer(member, body["question_id"], body["answer_id"]))


@csrf_exempt
@require_POST
def recommend_room_now(request, code: str):
    return _room_request(request, code, lambda room, member, body: room.recommend_now(member))


@csrf_exempt
@require_POST
def another_room(request, code: str):
    return _room_request(request, code, lambda room, member, body: room.another(member))


@csrf_exempt
@require_POST
def vote_room(request, code: str):
    return _room_request(request, code, lambda room, member, body: room.vote(member, body.get("pick"), body.get("agree")))


@csrf_exempt
@require_POST
def decide_room(request, code: str):
    return _room_request(request, code, lambda room, member, body: room.decide(member, body["pick"]))


@csrf_exempt
@require_POST
def leave_room(request, code: str):
    room = rooms.get(code)
    if room is not None:
        with room.lock:
            member = room.member(request.headers.get("X-Member-Token"))
            if member is not None:
                room.leave(member)
    return HttpResponse(status=204)
