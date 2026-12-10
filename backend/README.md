# Metchu! backend

Current catalogue and model: [53-feature canonical mapping and daily extraction](../docs/personal-catalogue.md). General sales menus resolve to the reviewed 267 types; whole campus menus are tagged directly. All DT, group and personal RL questions use the same Korean/English definitions. The former v2 extraction/evaluation sections below describe historical work; operational setup follows the linked v3 guide.

Use `uv run --isolated --locked python -m pytest backend` from the repository root.

The live team deployment now uses the Windows mini PC and its local SQLite database.
See [host updates and rollback](../docs/mini-pc-host.md); the Supabase instructions
below describe the earlier deployment and recovery reference.

Django 5.2 server, on local SQLite or the team's shared Supabase Postgres
([Shared database](#shared-database-supabase-p8)). For now it holds the MVP's candidate set:
**the SNU cafeteria dishes of a given day**, split and merged into real dishes
([Daily menu preprocessing](#daily-menu-preprocessing-p7)) and each tagged by an LLM with the
features the question engines use. General menu mode adds the restaurants near
서울대입구역 and 낙성대역 ([General restaurants](#general-restaurants-near-the-stations-i3-p9)).

The P10 question engine now consumes this candidate set. See the
[engine integration guide](question_engines/decision_tree/README.md) for its
Python API, interactive demo, snapshots, and paired benchmark. Its demo requires
no model API key when using the shared fixture.

Group mode (i4-P3) recommends up to two restaurants for a group from per-member questions
on the same model; see the [group mode guide](question_engines/group/README.md).

The P13/P14 LLM engine (MVP2) consumes the same candidate set but sends only the
food names to an LLM through OpenRouter. It needs `OPENROUTER_API_KEY` in the same
`.env` as step B.1 below. See the
[LLM engine guide](question_engines/llm/README.md) for its API, settings and
failure handling.

- Without `DATABASE_URL`, the DB is **one local file, `backend/db.sqlite3`**. It is gitignored, so everyone builds their own.
- With `DATABASE_URL`, everyone shares the team's Supabase DB (see below).
- Two ways to fill a DB:
  - **A. Load the shared snapshot**: no API key. Enough for engine development.
  - **B. Build any day yourself**: fetch that day's menu and tag it with Gemini using your own API key.

## 0. One-time setup

```bash
cd backend
pip install -r requirements.txt
python manage.py migrate          # creates an empty db.sqlite3 (Restaurant / Food / MenuItem)
pytest                           # every backend test; no API key needed
```

## A. Load the shared snapshot (no API key)

```bash
python manage.py loaddata menus_v3_contract
```

This loads `menus/fixtures/menus_v3_contract.json`: 15 cafeterias and 127 dishes with
allergen tags and synthetic, partial v3 features ([details](../docs/personal-catalogue.md#verification-and-fixtures)).

> **주의:** 스냅샷에는 2026-11-02 데이터만 있습니다. 날짜를 생략하면 "오늘" 기준이라 빈 목록이 나오니, 반드시 날짜를 넘기세요.
> 예: `--date 2026-11-02`, `services.get_catalog(datetime.date(2026, 11, 2))[0]`

## B. Build a day's DB with your own API key

### 1) Put your key in `.env`

Create `.env` in the **repo root** (one level above `backend/`):

```bash
cp .env.example .env              # git bash / macOS
Copy-Item .env.example .env       # PowerShell
```

Its content is a single line. Get the key from [Google AI Studio](https://aistudio.google.com).

```
GOOGLE_API_KEY=your-key
```

`manage.py` loads it automatically (see `backend/env.py`). To preprocess and tag with an OpenAI
model instead, add `METCHU_MENU_MODEL=openai:<model>` (e.g. `openai:gpt-5.4-mini`) and
`OPENAI_API_KEY` to the same file; see `backend/menus/llm.py`. The LLM question engine reads
`OPENROUTER_API_KEY` from the same file instead; it and the optional settings are listed in the [LLM engine guide](question_engines/llm/README.md#configuration-and-failures-p14).

> **보안 규칙**
> - `.env`는 `.gitignore`에 있습니다. `git status`에 `.env`가 보이지 않아야 정상이며, **절대 커밋하지 마세요.**
> - 키를 채팅·카톡·Slack·이슈에 붙여 넣지 마세요.
> - 키는 서버에서만 씁니다. **Android 앱 코드에는 넣지 마세요** (APK를 풀면 그대로 보입니다).
> - 유출이 의심되면 AI Studio에서 키를 바로 삭제하고 새로 발급하세요.

Check that the key is picked up (prints `True`, never the key itself):

```bash
python -c "from env import load_env; import os; load_env(); print(bool(os.environ.get('GOOGLE_API_KEY')))"
```

If `GOOGLE_API_KEY` is already set as a Windows environment variable, that value wins over `.env`.

### 2) Fetch, preprocess and tag the day's menu

Today (Asia/Seoul), in one command:

```bash
python manage.py run_daily_pipeline --review review.csv
```

It runs `fetch_menus` (download, split combos, merge duplicates, store), `extract_features`
(tag the new dishes), `extract_allergens` (tag their allergens, [Allergens](#allergens-i3-a1))
and, with `--review`, writes the CSV for a person to check
([Daily menu preprocessing](#daily-menu-preprocessing-p7)). A specific day: `--date 2026-09-30`.
Siksha usually has the whole week's menu in advance.

The steps can also run one by one:

```bash
python manage.py fetch_menus --date 2026-09-30        # without a key: --no-llm, each new line stays one dish
python manage.py extract_features --date 2026-09-30
python manage.py extract_allergens --date 2026-09-30
```

- Try a small batch first: `python manage.py extract_features --limit 25 --dry-run` prints tags without saving.
- On days with no menu (no Siksha menu and no fixed board, e.g. Sundays), `fetch_menus` prints
  `오늘 운영 메뉴 없음` and exits. A fixed board does not know holidays: it is added on each of its weekdays.
- `fetch_menus` is safe to re-run; it replaces that day's menu items.
- `extract_features` and `extract_allergens` skip dishes that are already tagged. Use `--force` to re-tag them.

### 3) Cost and consistency

- Lines on fixed menu boards are handled by the committed catalog with no LLM call. On 2026-10-13,
  167 of 206 lines were, and Gemini resolved the other 39 in 2 calls.
- On an empty database the first day also tags every dish (about 145, 6 calls). Lines and dishes
  resolved before are cached, so later days only pay for new ones.

> **주의:** LLM 결과는 실행할 때마다 조금씩 달라서, 각자 뽑은 feature 값이 서로 다를 수 있습니다.
> MVP1 vs MVP2 비교나 사용자 테스트처럼 **같은 조건이 필요한 경우에는 공유 스냅샷(방법 A)을 쓰세요.**

### 4) Inspect the result

```bash
python manage.py export_candidates --date 2026-09-30 --meal LU --output candidates.json
python manage.py createsuperuser && python manage.py runserver   # then http://127.0.0.1:8000/admin
```

To start over, delete `backend/db.sqlite3` and run `python manage.py migrate` again.

## Short menu display names

Every candidate keeps the original sales line in `name`. Its `display_name` starts
with `clean_name(raw_name)[0]`; if that base exceeds 20 characters or contains
characters other than letters, digits, whitespace and parentheses, a current
`MenuLabel` can replace it. Without a current label the cleaned base is shown.
The rule applies to both cafeteria and restaurant sales menus. The restaurant
catalogue caches the labels with the menu for up to `RECOMMEND_STORE_MENU_CACHE_S`.

`tag_menu_labels --date YYYY-MM-DD`, `--stores`, and `--all` select the menu
lines to label. The command deduplicates by the original line and skips labels at
`LABEL_VERSION`; `--force` refreshes them. `--dry-run` makes no model call and
writes nothing. It prints the number of distinct names, initial batches and the
maximum calls if every item requires a single-item retry. A real run uses the
configured menu model and can incur costs; review its count first. It saves
successful batches even if other names fail; rerun to retry failures.
`run_daily_pipeline` includes the date-scoped label step.

Labels are estimates for presentation, not menu, allergen or feature corrections.
The preprocessing prompt and `PREPROCESS_VERSION` are unchanged.



## Interaction logs

Set `METCHU_INTERACTION_LOG_DIR` to a private directory to collect server-side
interaction events. It is disabled when unset. The server appends one JSON line
for each session start, answer, recommendation request, feedback, undo or ban, each opened
menu (`menu`, with its `restaurant` when the session serves from it), and each app event sent to
`POST /api/sessions/<id>/event/` (i5-A10): `home` (back to the start screen), `resume` (back to
that session), `directions` or `bookmark` (with the `restaurant`), and `background` (the app went
to the background). An app event records the step it happened on as `before` and changes nothing
in the session. A restaurant is only recorded when the session serves from it; an app event naming
another one is a 400, so no text the app made up reaches the log. An app that sends app events says
so with `"app_events": true` when it creates the session, and the `start` line keeps it
(`app_events`, false for older apps).
Events include a random session-specific logging ID, UTC time, engine, meal,
menu date, the picked areas and price levels (`areas`, `price_levels`, every level for any price),
candidate counts before the area and price filters (`candidates_before_area`) and after every filter,
and the server-generated question or recommendation step (`"version": 3`; version 2 lines, i5-A1,
had one `area` and one `price_level` or null; version 1 lines, before i5-A1, had the source,
distance scope and location instead). Recommendations
include the dish ID, display name and up to ten restaurant names. Validated allergy
choices are recorded once at session start. No IP, device identifier,
API session token, question text, explanation text or raw request body is recorded.

Files use UTC dates (`interactions-YYYY-MM-DD.jsonl`). The current day and previous
29 calendar days are retained; the running server prunes older matching files at
startup and hourly, even when no sessions occur. Logs are outside the recommendation
DB, which can stay read-only. A file error is reported to the operational log and
never fails a recommendation request. The current writer is thread-safe within one
server process. Keep the directory private; these records include sensitive allergy
selections.

Only server requests, their resulting steps and the app events above are captured: other
app-only navigation and a request that never reaches the server are not tracked, and an app
that predates the event endpoint sends no app events. The session ID in the log is independent
of the public API session token; it is not a persistent user identifier. Without an app event,
do not treat missing later events as proof that a user accepted, quit or was dissatisfied.

Group rooms (i5-A10) write their own lines to the same files, marked `"record": "room"`
(`"version": 1`), each with a random room ID (not the four-digit code), UTC time, meal, menu
date, areas, price levels, round time, the room's status, finished rounds and members still
there. A line is written at each change of state, never for a poll: `create`; `join` (the
member's number, or the refusal `room_full`/`room_started` as `outcome`); `start` (members with
allergies, candidates, seconds in the lobby, or the refusal `too_few_members`/`group_unavailable`);
`round` at the end of each round (its question ID, how many answered, timed out or had left, how
many bots answered, the median seconds to answer, the round's seconds); `result` (`how`: `engine` or the host's
`recommend_now`, picks, seconds of questions); `decide` (the pick, its find batch, its agreeing
members, finds so far, seconds from the result and from creation); `leave` (the member's number,
whether they were host); and `end` once (`all_left` or `evicted` from the full room list, whether
the host decided, finds, seconds since creation). Names, tokens, codes, accounts, allergies and
each member's answers are not recorded. Rounds a room runs on its own after everyone has left
are not recorded. Every room line counts the room's test bots (`bots`, i5-A25); a bot's join is a
`join` line, and `interaction_report` leaves out every room that had one. Member numbers restart at the start, as the members' IDs do.

`python manage.py interaction_report [--dir DIR] [--since YYYY-MM-DD] [--all]` prints the key
numbers from these files (recommend/interaction_report.py). A session or room counts once it
has been quiet for 30 minutes, or a room has ended; younger ones are only counted as open.

- Solo:
  - for each k, the sessions that showed question k+1 after k answers and how many ended there
    (the drop at k), and the share that reached k answers;
  - the questions that most often ended a session (shown in at least 3);
  - the share that reached a proposal, with the median questions and seconds to the first;
  - the share completed with directions or a bookmark, among sessions started with `app_events`,
    including those that ended without sending any event.
- Rooms:
  - the share of started rooms the host decided, and where the others ended (lobby, a round
    or the result);
  - the share of timed-out answers in each round among members still there;
  - the median minutes from start to result and from result to decision.

`--all` adds answer times, "recommend now", sessions that ended on a proposal, how sessions
ended, the lobby wait, leaves, the host stopping early, finds, agreement and the timed-out share
per round time. The report prints no allergies, names or restaurant choices.

One line costs about 1 ms to write on a Windows laptop (1,000 writes each: about 1.1 KB for a
solo line with ten restaurant names, about 370 bytes for a room round); a room writes about ten to
fifteen lines in all.

## Daily menu preprocessing (P7)

A cafeteria menu line is not always one dish. `fetch_menus` resolves every line into the dishes
it stands for before storing anything:

| Menu line | Becomes |
|---|---|
| 돈가스 카레우동 | 돈까스, 카레우동 (each lists 220동식당 and the combo price in its offers) |
| 즉석 마라탕 (75-1동), 마라탕 (공대간이식당) | one dish, 마라탕, with both cafeterias in its offers |
| 눈꽃 치즈 돈까스 / 눈꽃치즈 돈까스, 육회 비빔밥(S) / (L) | one dish each (spacing and size markers ignored by rule) |
| 공기밥, 탄산음료, 치즈스틱 2조각 | not a meal, not stored |
| 핫치킨버거, 통새우버거, 양념치킨, 후라이드치킨 | stay separate dishes |

Each line is answered by the first of these that knows it:

1. `menus/preprocess/overrides.json`: a person's corrections (always wins)
2. `menus/preprocess/fixed_menus.json`: the reviewed **fixed-menu catalog**
3. the `MenuLine` cache: lines resolved on an earlier day
4. Gemini (`gemini-3.5-flash`, structured output), only for lines never seen before
5. without a key (or `--no-llm`), or if Gemini fails: the whole line stays one dish, and the next run retries

**Fixed menus.** Half of a weekday's lines come from fixed boards (버거운버거, 공대간이식당,
220동식당, 75-1동 푸드코트) or fixed items in daily cafeterias (두레미담's order menu, 301동's
헬스팩). `build_fixed_menus` finds them in the menu history, resolves each once, and writes the
catalog, so they are handled the same way in every database. When a fixed board shows lines the
catalog does not know, `fetch_menus` warns; rebuild then (hand corrections in the file are kept):

```bash
python manage.py build_fixed_menus --start 2026-09-28 --end 2026-10-13 --review fixed_review.csv
```

**Cafeterias Siksha does not list.** `menus/data/fixed_cafeterias.json` holds their boards: 구시아푸드마켓
(300동) from 2026-11-03, every meal Monday to Saturday. `fetch_menus` adds a board's lines to every
day it serves, so they go through the same preprocessing, tagging and allergy filter, and a session
offers them like any cafeteria. A corner is named like Siksha's 자하연식당>2층 (구시아푸드마켓>비비고고);
the map shows one pin at 300동. When a board changes, edit the file; when Siksha starts listing a cafeteria, delete its entry, or its
lines are offered twice. The SETs with a plate of 제육 are split in `overrides.json`.

**Human review.** Check the day's results in Excel and record corrections:

```bash
python manage.py export_preprocess_review --date 2026-10-13 --output review.csv   # no LLM call
```

Rows are `split` (a line split into dishes), `merge` (different lines that became one dish),
`not_meal`, and `maybe_same` (dish names that differ only by a word like 즉석 or 왕).
Mark wrong rows `N` and write the fix, then put it in `overrides.json`
(or in `fixed_menus.json` for a fixed line) and re-run `fetch_menus --date`:

```json
{"lines":  {"돈가스 카레우동": ["돈까스", "카레우동"], "공기밥": []},
 "dishes": {"즉석마라탕": "마라탕"}}
```

> **주의:** 이 파일들은 사람이 검토한 결과라 git으로 공유합니다. 고칠 때는 PR로 남겨 주세요.

## Areas (i5-A1, i5-A7)

The server never learns where the user is. A session or a room picks `areas` instead
(`recommend/areas.py`), any of: `campus`, the day's cafeteria menu; `snu_station` and
`nakseongdae`, the restaurants inside the circle `fetch_naver_menus` crawled around that
station (600 m around 서울대입구역, 500 m around 낙성대역, straight line). The candidates are the
union of the picked areas; with all three picked no restaurant is cut, not even one without
coordinates. The circles are `STATIONS`, which the crawl reads too. On the
2026-11-02 crawl the circles hold 467 and 193 restaurants and none falls in both, although
the circles overlap by about 20 m; a restaurant without coordinates is in neither. The cut
runs before the engine starts, so every question, proposal and menu stays in the area. Offers
and room picks carry no distance; they carry `lat`, `lng` and, since i5-A16, the `address` of their
`Restaurant` row (null for the campus cafeterias, which have none). Only `["campus"]` supports the LLM engine; any other set asking
for it is a 400 `area_llm_unsupported`. An empty list or an unknown area is a 400.

Installed APKs keep working. Without `areas` the server reads one `area`, as an i5-A1 APK sends
it: one of the three, or `all` for every one. A missing or null `area` is campus, except that an
APK from before areas, which sends `source` `"all"` (or `"general"`), gets every area, so it
keeps every restaurant until it updates; its `location` and `distance_scope` are ignored.
`METCHU_MAX_DISTANCE_M` is gone.

**Rollout: the server first, then the APK.** A server from before i5-A7 ignores `areas` and
`price_levels` and answers 201 with the cafeterias at any price, so a new APK on an old server
shows campus meals under any pick without an error. Deploy the server, check the new fields
against it (an `"areas": ["snu_station"], "price_levels": [1]` session whose dishes are all from
restaurants near 서울대입구역 and under 8,000원), then hand out the APK.

## General restaurants near the stations (i3-P9)

General menu mode recommends from the restaurants near 서울대입구역 and 낙성대역 instead of the
cafeterias. Their menu boards come from a crawl: the 소상공인시장진흥공단 상가(상권)정보 stores within
600 m / 500 m of the stations, each matched to its Naver Place menu by `fetch_naver_menus`
(i3-A2). The snapshot is committed as `menus/data/naver_menus_YYYY-MM-DD.json`; the format
`import_stores` reads is in `menus/sources/naver_stores.py`. The crawl is not daily: import
a new snapshot whenever the stores are crawled again. It replaces the menus of the earlier import,
so a file with failed stores, or fewer stores than its `counts` say, is refused: `--allow-partial`
imports it and keeps the earlier menus of those stores. The snapshot is added by #22.

```bash
S=menus/data/naver_menus_2026-11-02.json
python manage.py import_stores --file $S --dry-run                     # no LLM call, no write
python manage.py import_stores --file $S --limit 30 --review review.csv  # try on a local DB
python manage.py run_store_pipeline --file $S --mapping mapping.csv --review review.csv  # import + mapping + allergens
```

- **Restaurants.** Matched stores with a menu are kept. Cafes, bakeries and dessert shops are left
  out (상가정보 중분류 `비알코올`, a bakery or dessert 소분류, or such a Naver category). Bars stay.
- **Menu lines.** Rules drop banners and notices ("🔥 중식은 불향이 반입니다 🔥": no price and
  framed by decorations, sentence-like or a notice word; "★모둠회" stays) and drinks (소주, 생맥주
  500cc, 콜라) for free. The LLM
  resolves the rest with the cafeteria's dish rules (`menus/preprocess/store_prompt.py`), using the
  restaurant's category and the menu description: it splits sets ("A세트: 짜장면+탕수육(소)"), drops
  side dishes such as 마른안주, and leaves a vague line with no description ("점심특선") without a dish.
- **Shared dishes.** A dish has the same name and the same `Food` row as in the cafeterias, so its
  features are extracted once. `extract_features --stores` tags only the new ones.
- **Allergens per menu line.** The dishes kept for recommendation leave sides out, so
  `extract_allergens --stores` tags each whole line with its description ("낙지볶음+계란찜" may
  contain egg) in `StoreMenu.allergens`; a session with allergies leaves out lines whose tags match
  or are not current. Tags carry over to the same line (name and description) in a new snapshot.
- **Cache.** Answers are cached in `MenuLine` under `store:` keys and `STORE_VERSION`, apart from the
  cafeteria lines. A key holds everything the LLM sees: the name, the restaurant's category and the
  description (its first 60 characters). "A세트" is also keyed by its restaurant.
- **Review.** `--review` adds `rule_notice` / `rule_drink` (dropped by a rule) and `unnamed` rows to
  the usual ones. Corrections go into `overrides.json`; a vague line is written with its restaurant,
  as the CSV shows it: `{"lines": {"A세트 @홍콩반점 낙성대점": ["짜장면", "탕수육"]}}`.
- **Sessions.** `POST /api/sessions/` with `"areas"` holding `"snu_station"` or `"nakseongdae"` serves these dishes
  (`services.get_store_catalog`). Offers keep the cafeteria shape, with the session's meal (the
  current one in Seoul when the session has none). The menus are read from the database at most
  every `RECOMMEND_STORE_MENU_CACHE_S` seconds (5 minutes), so an import shows within that time.
  The catalogue built from them for each meal and allergy set (about a second for 4,400 menus) is
  kept for the same time, for at most 16 sets, and built by one request at a time, so a Start
  during a prewarm waits for it. `POST /api/sessions/prewarm/` builds it before Start, and a created
  session's `Server-Timing` header gives the milliseconds for `candidates` and `engine`.
  The default general engine is the decision tree. Use `"engine": "rl"` for feature-only
  RL, or set `METCHU_ENGINE=rl` for clients that omit the engine. Station sessions reject
  the LLM option. DT setup takes about 0.1 s with 500, 1 s with 2,000 and 5 s with 4,000
  candidates. `"areas"` with `"campus"` and a station combines cafeteria and restaurant menus
  and preserves both sources' allergy filters. Like the stations, it supports DT and RL; an
  explicit LLM request is rejected.
- **Price range.** `"price_levels"` lists one or more of 1, 2 and 3 (the number of ₩ signs on the
  start screen), which keep the offers under 8,000원, from 8,000원 to under 15,000원, and 15,000원
  and up (`recommend/prices.py`); an offer is kept if it falls in any picked band, and an offer
  without a price is left out. All three, omitted or null is any price, offers without a price
  included; an empty list is a 400. An APK from before i5-A7 sends one `"price_level"` (null for
  any price), read as a list of it. The filter applies to every source and engine and to rooms,
  after the area filter, so every proposal, "find another" and a restaurant's menu stay in the
  bands. The phone's price guide repeats the bands, so a change goes in both.
- **Pipeline.** If `import_stores` fails (a quota error), `run_store_pipeline` stops before tagging:
  the lines it stored as they read are replaced by the next run.

> **주의:** `--dry-run`이 LLM에 보낼 줄 수를 알려 줍니다. 실제 실행 전에 호출 수를 확인하세요. 2026-11-02 스냅샷은 640곳, 서로 다른 메뉴 줄 9,659개로 전처리 호출이 약 387회, 알레르기 호출이 약 366회입니다.
> 머지 후 첫 07:00 매일 작업의 `migrate`가 Supabase에 새 테이블 `menus_storemenu`를 만듭니다. 그 뒤 RLS SQL을 다시 실행하세요.

## Accounts (i4-P6)

Signing in is optional; it is there so that the group mode can tell users apart, and to keep a
user's bookmarks and recommendation history (i5-P25).
`accounts/` keeps Django's own `auth.User` (a username and a PBKDF2 password hash) and adds
two tables: `AuthToken`, one per signed-in device, holding only the SHA-256 of the token the
app sends as `Authorization: Token <token>`, and `GoogleIdentity`, the Google account (its
stable `sub` and, when Google verified it, the address) linked to a user. The full API is in
the docstring of `accounts/views.py`:

| Request | Body | Reply |
| --- | --- | --- |
| `POST /api/auth/signup/` | `{"username", "password"}` | 201 `{"token", "user"}` |
| `POST /api/auth/login/` | `{"username", "password"}` | `{"token", "user"}` |
| `POST /api/auth/google/` | `{"id_token"}` | `{"token", "user", "created"}`, 201 for a new account |
| `POST /api/auth/google/link/` | `{"id_token"}`, signed in | `{"user"}` |
| `GET /api/auth/me/` | signed in | `{"user"}` |
| `POST /api/auth/logout/` | signed in | 204, ends this device's token only |
| `GET /api/auth/bookmarks/` | signed in | `{"bookmarks"}`, newest first |
| `POST /api/auth/bookmarks/` | `{"restaurant"}`, signed in | 201 `{"bookmark"}`, 200 if saved already |
| `DELETE /api/auth/bookmarks/` | signed in | 204, removes all the user's bookmarks |
| `DELETE /api/auth/bookmarks/<id>/` | signed in | 204, also when gone already |
| `GET /api/auth/history/` | signed in | `{"history"}`, the newest 100, newest first |
| `DELETE /api/auth/history/` | signed in | 204, removes all the user's history |

`user` is `{"username", "google_email", "has_password"}`. Usernames are 3–30 letters, digits or
`. @ + - _`, unique ignoring case; passwords must pass `AUTH_PASSWORD_VALIDATORS`. A wrong
username and a wrong password get the same 401. Google sign-in makes an account named after the
address, without a password, the first time; linking lets an existing account sign in either way.

A bookmark (`Bookmark`) is one per user and restaurant (i5-A4), by the name a result's offer
showed: `{"id", "restaurant", "address", "lat", "lng", "created_at"}`. `address`, `lat` and `lng`
(i5-A16) are looked up in the menu tables by that name when the reply is made; each is the value
every `Restaurant` of that name shares, and null for a name no restaurant has, for a name whose
restaurants differ in it (two branches), and when there is none: the campus cafeterias have no
address, and `lat` and `lng` are null together. Saving a
restaurant saved already returns it unchanged with 200; extra fields, such as the dish an APK
from before i5-A4 sends, are ignored. A bookmark is removed by its own `id`, and only the
owner's. It does not point at the menu tables, so it survives a new snapshot. History (`HistoryEntry`) is recorded by the server: a solo session created with the
token (`POST /api/sessions/`) belongs to that user, and each dish it proposes, a guess or the
recommendation, is kept once per session as `{"date", "meal", "food_id", "display_name",
"restaurant", "created_at"}` (`accounts/history.py`). The restaurant is the dish's first
offer; `meal` is null for a whole-day session. The list adds the restaurant's `address`, `lat`
and `lng`, looked up as for a bookmark (i5-A16); no column stores them. Only a user's
newest 100 entries are kept. A history write that fails is logged and never fails the session
request. Group rooms record no history. Without a valid token, all six
requests are 401 `not_authenticated`, and every list holds the signed-in user's rows only.

Google sign-in needs `METCHU_GOOGLE_CLIENT_ID`, the client ID of the team's **web** OAuth client
(the app's `metchu.googleWebClientId`, see client/README.md); without it those two requests answer
503 and password accounts still work. The server checks each ID token with `google-auth`
(signature, expiry, issuer and that audience); that fetches Google's public keys, so it needs the
network. Tests patch the check and need neither. Creating a solo session reads the token for the
history above; group rooms use it to name members.

> **Note:** `accounts/migrations/0002_bookmarks_history.py` creates the tables `accounts_bookmark` and `accounts_historyentry`. After the merge, once `migrate` has run on the shared DB, run the RLS SQL again.

> **Note (i5-A4):** `0003_one_bookmark_per_restaurant` keeps one bookmark per user and restaurant, the earliest saved (by `created_at`, then `id`), and deletes the other dish bookmarks of that restaurant; `0004_bookmark_per_restaurant` then drops `food_id` and `display_name`. There is no way back once a bookmark exists: unapplying 0004 then stops with `IrreversibleError` and changes nothing, so take a database backup before `migrate` and restore it to go back. No table is new, so the RLS SQL need not run again. An APK from before i5-A4 still saves (the restaurant of the dish), but its Bookmarks list expects dish names and cannot show the new replies, so hand out the new APK with this server.

## Group rooms (i4-P9)

Friends on their own phones answer the same questions and get up to two restaurants, each with
every member's dish there (`question_engines/group`, i4-P3). `recommend/rooms.py` keeps each room
in server memory, like sessions; the API is commented at the end of `recommend/views.py`:

| Request | Body | Reply |
| --- | --- | --- |
| `POST /api/rooms/` | `{"name"?, "allergies"?, "language"?, "date"?, "meal"?, "areas"?, "price_levels"?, "round_seconds"?}` (or the single `area` and `price_level` of older APKs, read as for sessions) | 201 `{"token", "state"}` |
| `POST /api/rooms/join/` | `{"code", "name"?, "allergies"?, "language"?}` | 201 `{"token", "state"}` |
| `GET /api/rooms/<code>/` | | `state` |
| `POST /api/rooms/<code>/bots/` | host, lobby | `state` |
| `POST /api/rooms/<code>/start/` | host | `state` |
| `POST /api/rooms/<code>/answer/` | `{"question_id", "answer_id"}` | `state` |
| `POST /api/rooms/<code>/recommend-now/` | host | `state` |
| `POST /api/rooms/<code>/another/` | host | `state` |
| `POST /api/rooms/<code>/vote/` | `{"pick", "agree"}` (`agree: false` takes the vote back) | `state` |
| `POST /api/rooms/<code>/decide/` | `{"pick"}` (its position in `picks`), host | `state` |
| `POST /api/rooms/<code>/leave/` | | 204 |

Every request after create or join sends the returned member token as `X-Member-Token`. A
signed-in member (`Authorization: Token ...`) is shown by username; anyone else sends a `name`.
`state` is `{"code", "status": "lobby" | "asking" | "done", "date", "meal", "me", "host",
"members", "bots", "round", "max_rounds", "question", "my_answer", "seconds_left", "round_seconds", "picks",
"more", "decided"}`; `bots` counts the room's test bots (i5-A25);
`members` are `{"id", "name", "allergies", "left", "answered"}` and each pick is `{"restaurant",
"kind", "batch", "lat", "lng", "address", "menus": [{"member_id", "food", "fit"}], "others", "votes", "voted"}`;
`address` is that of the restaurant the pick's offers come from, null for a cafeteria (i5-A16); `others` are the
restaurant's other dishes, shaped like a session's `menu` dishes. `fit` is `great` when
the restaurant is among that member's best tenth of the places they can eat at, otherwise `good`.
`votes` counts the members who agree with the pick and `voted` says whether the caller does.
`batch` counts the "find another"s before the pick: 0 for the first result.

- The creator hosts. A room has a four-digit code and 2 to 8 members; nobody joins after the start
  (409 `room_started`). A caller who tries 10 unknown codes within a minute waits out the minute
  (429 `too_many_attempts`); behind the tunnel the caller is its `CF-Connecting-IP`. The host's meal, area ([Areas](#areas-i5-a1)), price range and round time apply to everyone.
- Each member reads the question in their own language. An answer cannot be changed. A member
  silent for the room's `round_seconds` answers "unknown". The host picks it at create from
  `ROUND_CHOICES` (10, 15, 30 or 60; 15 when left out, i5-P11); any other value, a string included,
  is a 400 `invalid_request`. Unlike "any" ("doesn't matter"), "unknown" moves
  neither the engine's belief about their dish nor how relevant it takes the question's family to
  be. Deadlines are checked whenever the room is read or acted on, so the phones' polling moves it on.
- For testing with one phone, the host may add bots in the lobby (`bots`, i5-A25): members named
  "Bot 1", "Bot 2", ... ("봇 1" for a Korean host), without allergies, who take a place like anyone
  (409 `room_full`, `room_started`). At the start each bot picks a random dish of the room's
  and answers each question the moment it is asked, as the decision-tree benchmark's
  `ResponseOracle` would for that dish. Bots never vote, host or leave; once every person has
  left, the room ends as before. A bot is listed like any other member, and the state's `bots`
  counts them, so every phone in the room keeps it out of its telemetry.
- Once the result is shown, any member may agree with any of the picks, to help the host choose.
  Votes change nothing in the engine, end with the host's decision (later ones get 409 `stale_step`)
  and leave with the member who cast them.
- Only the host starts, stops early ("recommend now": the engine's `stop()`), asks for other
  restaurants ("find another") and decides, once: phones stop polling at the decision, so a second
  `decide` is a 409 `stale_step` (i5-P17). When the host leaves, the next member in join order still
  here hosts (i5-P8);
  a member who leaves after the start answers "unknown".
- "Find another" (`another`, i4-A13) adds up to two restaurants the room has not been shown to the
  end of `picks`, chosen the same way among the rest (`recommendation(shown)`), with no votes yet and
  the next `batch`. The earlier picks keep their positions and votes (i5-P2), so members can still
  agree with them and the host can still decide on one. `more` is true while a restaurant where every
  member can eat is left; without one, or once the host has decided, it is a 409 `stale_step`.
- A member's allergies remove offers only from their own choice. They are matched to the full menu's
  offers by `menus/offers.py`, since a merged menu can come back without an allergen under another ID.
  Every member's allergies are shown to the whole room, by design.
- Picks are told apart by position (`decided` is one): two branches of one chain share a name. The
  room lets its engine go with the result. For "find another" it keeps only a `GroupResult` (each
  member's satisfaction and menus at each restaurant, without the engine's fit tables of about
  29 MB per allergic member at 586 restaurants × 6,227 menus) until the host decides or everyone
  has left. A pick that fails to build leaves the picks and their votes as they were; after the
  decision every vote is a 409 `stale_step`, and a member who leaves no longer takes votes along.
  Rooms end with the process; each change of state is a room line in the interaction log
  (see Interaction logs). With every area picked, starting a room and each
  round take seconds (the engine's tables over thousands of menus).

## Shared database: Supabase (P8)

The team shares one Postgres database on Supabase, so every teammate's server sees the same
menu and the daily pipeline runs once for everyone. Each server reads it through `DATABASE_URL`;
without it nothing changes (local SQLite). **Tests always use SQLite**, even when `DATABASE_URL`
is set, so they never touch the shared data.

### Connect

1. Ask to be invited to the team's Supabase organization (or create the project: region
   **Northeast Asia (Seoul)**, Free plan, a DB password of letters and digits only).
2. In the project, open **Connect** and copy the **Session pooler** URI. The direct connection is
   IPv6-only on the free plan and often fails on campus and home networks; the pooler is IPv4.
3. Put it in the repo-root `.env`, with the real password in place of `[YOUR-PASSWORD]`:

```
DATABASE_URL=postgresql://postgres.<project-ref>:<password>@aws-<n>-ap-northeast-2.pooler.supabase.com:5432/postgres
```

4. Check: `python manage.py showmigrations menus` lists the migrations from Supabase.

> **보안 규칙:** `DATABASE_URL`에는 DB 비밀번호가 들어 있습니다. `.env`에만 두고 커밋·채팅에 올리지 마세요.
> 유출이 의심되면 Supabase에서 DB 비밀번호를 바로 바꾸세요. 앱(Android)은 Supabase에 직접 접속하지 않습니다.

### First-time setup (once per project)

```bash
python manage.py migrate                       # creates the tables in Supabase
python manage.py run_daily_pipeline            # today's menu
```

Then lock down Supabase's automatic API, which would otherwise expose these tables to anyone
with the project's public key: turn off the **Data API** in the project settings, and run this
once in the **SQL Editor** (Django owns the tables, so it is not affected):

```sql
DO $$ DECLARE r record; BEGIN
  FOR r IN SELECT tablename FROM pg_tables WHERE schemaname = 'public' LOOP
    EXECUTE format('ALTER TABLE public.%I ENABLE ROW LEVEL SECURITY', r.tablename);
  END LOOP; END $$;
```

Run it again after a migration that adds tables.

### Moving local data

Only needed for data that exists only in someone's local `db.sqlite3`. Dump it with
`DATABASE_URL` pointing at SQLite for that one command, then load it into Supabase:

```bash
DATABASE_URL=sqlite:///db.sqlite3 python -X utf8 manage.py dumpdata menus --indent 1 -o local_menus.json   # git bash
python manage.py loaddata local_menus.json
```

```powershell
$env:DATABASE_URL="sqlite:///db.sqlite3"; python -X utf8 manage.py dumpdata menus --indent 1 -o local_menus.json; Remove-Item Env:DATABASE_URL
python manage.py loaddata local_menus.json
```

`loaddata` resets the Postgres ID sequences by itself.

> **Free plan:** a project that sees little activity for 7 days is paused (restore it from the
> dashboard), and the database is limited to 500 MB. Running the pipeline daily keeps it active.

### Daily automation (GitHub Actions)

`.github/workflows/daily-menu.yml` runs `run_daily_pipeline` against the shared database
every day at **07:00 KST** (22:00 UTC), right after `migrate`. The day's review CSV is kept as
a run artifact for 14 days. Days without a menu (weekends, holidays) finish without changes.

Setup, once (needs admin rights on the repository):

1. **Settings → Secrets and variables → Actions → New repository secret**: add
   `DATABASE_URL` (the Session pooler URI above) and `GOOGLE_API_KEY`. To run the menu steps
   on OpenAI instead, also add the secret `OPENAI_API_KEY` and, under **Variables**, the
   repository variable `METCHU_MENU_MODEL` (e.g. `openai:gpt-5.4-mini`). Deleting the variable
   goes back to Gemini.
2. **Keep `main` the default branch** (**Settings → General → Default branch**). GitHub only
   runs scheduled and manual triggers for workflow files on the default branch.
3. Test it: **Actions → Daily menu pipeline → Run workflow** (a date is optional).

- The job runs the code on `main`. To use another branch, set the repository variable
  `MENU_PIPELINE_REF`.
- A run fails when a secret is missing (the key of the configured model) or when the model
  could not resolve every new line or tag every new dish (an expired key, an exhausted quota).
  What it could store is kept, the next run retries the rest, and GitHub emails the person who
  last changed the schedule in the workflow file.
- In a public repository, GitHub disables scheduled workflows after 60 days without repository
  activity; turn it back on from the Actions tab.
- The daily run also keeps the free Supabase project from pausing.

> **주의:** 설정한 모델의 키(`GOOGLE_API_KEY` 또는 `OPENAI_API_KEY` 시크릿)로 매일 LLM이 몇 번 호출됩니다. 누구의 키를 쓸지 팀에서 정해 두세요.
> 새 테이블을 만드는 마이그레이션이 머지되면 위의 RLS SQL을 다시 실행하세요(이 작업이 `migrate`를 자동으로 돌립니다).

## Using it from the question engines (`menus/services.py`)

```python
import datetime
from menus import services

services.get_feature_schema()
# [{"key": "spicy", "question": "Do you feel like something spicy?",
#   "question_en": "...", "family": "taste"}, ...]  (53 features)

candidates, schema = services.get_catalog(datetime.date(2026, 11, 2), meal="LU")   # meal=None: whole day, date=None: today
# One candidate per sales menu, named as the restaurant lists it:
# [{"food_id", "name", "display_name", "food_group", "menu_profile": "rms-v1",
#   "features": {"spicy": 0.9, "soupy": 1.0, ...}, "feature_std": {"spicy": 0.1, ...},
#   "offers": [{"restaurant": "학생회관식당", "meal": "LU", "price": 3000,
#               "lat": 37.45932, "lng": 126.95058, "address": None}, ...]}, ...]

# The same for the restaurants near the stations (offers carry the given meal):
candidates, schema = services.get_store_catalog(meal="DN")
```

A menu is a candidate only when every main dish is tagged with the current
`FEATURE_VERSION` (v2); `get_catalog` logs how many of the served menus it kept.

### Actual menu candidates and feature profiles

`get_catalog` and `get_store_catalog` return `(candidates, schema)`. Candidates
preserve the purchasable dish/set title, whole price and restaurant offers; only
mechanical source prices and notices are stripped from titles. Imported menu-level
profiles take precedence over the RMS of complete current-version main vectors.
Malformed, stale or incomplete menus are withheld without breaking other menus.

`food_id` belongs to the durable sales-menu registry. It is independent of source
row replacements, prices and dates, and is not a `Food` primary key. Raw source
names, descriptions and source namespaces define recipe identity, so changed
recipes/size variants remain separate. Pure-engine callers can still use groups;
actual-menu catalogues disable them.

See [profile import, identity and deployment](../docs/menu-profiles.md). Collected
menus, generated features and checkpoints belong outside Git, for example in
`.local/menus/`. Importing profiles makes no model calls. New catalogue features
alone do not retrain the frozen RL policy or establish human recommendation accuracy.

### Personal RL

Select **Reinforcement learning (RL)** in Android Settings or send `"engine": "rl"`
to `POST /api/sessions/`. The model compares 267 mapped canonical types with
whole-campus menus using the single v3 53-feature schema. English and Korean
questions are shared with DT/group mode. Group inference remains DT-only.

The 561,813-parameter predictor and policy were jointly trained and run on CPU
through the locked uv environment. Personal RL uses five answer levels. With
older clients, RL interprets “Not sure” as “Doesn't matter.” Food choice is
acceptance argmax, questions are sampled by value, and after 20 interactions the
service proposes remaining candidates without asking again. See [the model/candidate contract](../docs/personal-catalogue.md) and the
[checkpoint manifest](question_engines/rl/assets/manifest.json).

### Allergens (i3-A1)

A user's allergies are a hard rule. `POST /api/sessions/` takes `"allergies"`, a list of
keys from `menus/allergens.py` (the 19 allergens Korean food labels must declare: `egg`,
`milk`, `buckwheat`, `peanut`, `soybean`, `wheat`, `mackerel`, `crab`, `shrimp`, `pork`,
`peach`, `tomato`, `sulfite`, `walnut`, `chicken`, `beef`, `squid`, `shellfish`, `pine_nut`).
`get_catalog(date, meal, allergies)` then drops every menu line with a dish tagged with one of
them **or a dish without current tags**, before the selected engine sees the candidates. A combo line
("돈가스 카레우동") is bought whole, so 카레우동 is not offered there to someone allergic to pork,
though it can still be offered where it is served alone. The feature version is chosen among
the dishes that are left. Without allergies nothing changes. The phone keeps the allergies; the server does not store them, also for a signed-in user (see "Accounts").

The result screen can also ban a food group, or a menu without one, for the rest of
the session (i3-A14): `POST /api/sessions/<id>/ban/` takes a `food_group` or the
candidate's `food_id`. Rather than changing the engines, the session turns down any
guess of a banned menu with `feedback` as soon as an action reaches it, and an undo
that reaches one goes back further, so it does not return after Back either. A new
session starts with no bans. The phone no longer offers bans (i4-A10, i4-A22): "Find
another" turns the menu down, and the engines do not propose it again in the session.
The endpoint stays for now. A menu is left out when any of its dishes is in a banned
group: each candidate's `food_groups` lists them, a set dish taking the group of its
single variant, so banning 버거 also leaves out the 버거운버거 sets. New dishes get no
`food_group` (only rows that already had one keep it).

`extract_allergens` asks the menu model which allergens each dish name may contain, sauces,
broths and batters included; the prompt tells it to leave a key out only when it is sure.
It runs once per name (about one call per 25 new names) and stores `Food.allergens` with
`Food.allergen_version`. Changing the list or the prompt bumps `ALLERGEN_VERSION`, after
which every food counts as untagged until it is tagged again. The tags are an estimate from
names, not cafeteria data, and the app says so.

### Feature extraction v2 (P11)

`schema.py` declares 33 features: 32 name-based measurements and deterministic
`meal_variety`. The accepted rubric is `menus/features/rubric.json`, version
`food-name-32-v2-mean-std-draft7`; `instructions.txt` supplies the common rules.
The extractor prompt contains no user questions, food filtering or combo splitting.
Filling uses the dish's usual one-person serving, including its conventional meal
composition; extra ingredients do not imply a larger serving. No dish-score
overrides are applied in code.

Each model measurement is `{"mean": number, "std": number}`. Mean is expected
feature intensity across ordinary recipes and serving styles; std describes
variation across those recipes, **not model confidence or a standard error**.
These are initial judgments from a name, not calibrated nutritional statistics
or response probabilities. No distribution family is assumed.

The DT default is now the `preference` policy (configurable on the server via
`METCHU_DT_POLICY=preference|greedy|lookahead` / `settings.RECOMMEND_DT_POLICY`):
explicit signed answers determine recommendation fit, and six-outcome expected
decision value determines questions and stopping, with a bounded two-question
check before proposing a food. Recipe std affects both fit and the answer
forecast. This policy has no default question-count cap or fixed
acceptance-probability threshold. The previous `greedy` and `lookahead` policies
remain available for comparison and runtime fallback.
See `question_engines/decision_tree/README.md` for utility units, assumptions,
regressions, and the distinction between fit and forecast probability.
Both numbers have at most two decimal places. Validation rejects nonfinite values,
mean outside [0,1], std outside [0,0.5], and
`std² > mean * (1 - mean)`; endpoints require zero std. Invalid output is retried,
never silently clipped or filled with 0.1/0.5.

Migration 0003 adds `Food.is_set=False` and `Food.feature_std={}`, preserving
old data and menu links. Identity is now `(name, is_set)`. After preprocessing,
two or more dishes in a line select set rows, regardless of mapping source.
The feature command evaluates each distinct name once and shares its 32
measurements across variants served on the target date (reusing any cached v2
variant from another date without modifying rows not served on the target date).
`features` remains a scalar mean dictionary; `feature_std` stores the matching
std dictionary. `meal_variety` is 1 for sets and 0 otherwise, always with std 0.
Existing food groups are preserved; new groups are left empty rather than
introducing a second model task. Recommendation names come from the original menu line.

Valid v2 data on an existing variant supplies a new variant without an API call.
`--force` reevaluates each name once, `--limit` counts distinct names, and failed
names keep their old version while the command exits with an error. `--dry-run`
still calls the model when needed, but writes nothing. Tests use fake responses.

`export_candidates` writes the same candidates, std included. The decision tree uses
the std for question selection and answer updates; REST reply shapes do not carry it.

- Only real meals (`is_food=True`) are returned. Drinks, 공기밥 and side orders are excluded.
- Working in plain Python without Django? Read the JSON written by `export_candidates`.
- The feature list lives in `menus/features/schema.py`. If you change it, bump `FEATURE_VERSION` and re-run `extract_features`.

## Feature extraction benchmark (P12)

Benchmarks are experiments that inform design choices; tests check that the code works.
`menus/features/benchmark/` measures how good the extracted mean/std values are, as far as
that can be measured. One command runs it end to end and keeps everything in
`feature_benchmark_results/NAME/`, committed so the team shares runs, reports and rating
forms (`benchmark_features` alone writes to the gitignored `feature_benchmark_report/`).
Running the same name again continues a stopped run and rewrites the report. Its
extraction settings (dishes, model, prompt version, seed, batch size, git commit) are kept
in `config.json` from the first extractions, and a rerun with other settings is refused, so a
folder never mixes two setups; `collect_feature_runs` likewise refuses to continue a run made
with another model or prompt. A git commit ending in `-dirty` had uncommitted changes:

```
NAME/
  config.json              extraction settings (fixed), conditions, ratings, git commits
  report.md, summary.json  every section's results
  runs/runs.jsonl          every extraction
  1_integrity/ 2_distribution/ 3_stability/ 4_human_reference/ 5_triplets/ 6_downstream_impact/
  4_human_reference/forms/     blank rating forms and the LLM's answers in the same format
  4_human_reference/ratings/   the raters' filled copies, read when --ratings is not given
```

```bash
python manage.py run_feature_benchmark --name 2026-10-20 --date 2026-10-20 --dry-run   # LLM calls only
python manage.py run_feature_benchmark --name 2026-10-20 --date 2026-10-20
R=../feature_benchmark_results/2026-10-20
python manage.py export_feature_rating_form --runs $R/runs/runs.jsonl \
    --output $R/4_human_reference/forms/rating_form.xlsx --all invariant --close variant --n 0
# filled copies into $R/4_human_reference/ratings/, then the same run adds sections 4 and 6:
python manage.py run_feature_benchmark --name 2026-10-20 --date 2026-10-20
```

The steps it runs can also be used one by one. Only `collect_feature_runs` costs API calls:

```bash
python manage.py build_eval_menu_set --output menu_set.json                    # variant / invariant dishes of past days
python manage.py collect_feature_runs --menu-set menu_set.json --output runs.jsonl --condition repeat --dry-run
python manage.py collect_feature_runs --menu-set menu_set.json --output runs.jsonl --condition repeat
python manage.py collect_feature_runs --menu-set menu_set.json --output runs.jsonl --condition shuffle_foods
python manage.py collect_feature_runs --menu-set menu_set.json --output runs.jsonl --condition shuffle_features
python manage.py export_feature_rating_form --runs runs.jsonl --output rating_form.xlsx \
    --all invariant --close variant --n 0                                     # one copy per rater
python manage.py benchmark_features --runs runs.jsonl --ratings kim.xlsx lee.xlsx         # no LLM call
```

| Section | What it measures | Needs |
|---|---|---|
| 1. Integrity | 33 keys (32 measured + `meal_variety` for stored foods), bounds, two decimals, std² <= mean(1 - mean). The only pass/fail | any run |
| 2. Distribution | each feature's histogram of means, and dish pairs the features cannot tell apart (collisions) | any run |
| 3. Stability | spread over repeated runs: `repeat`, `shuffle_foods` (batch neighbours), `shuffle_features` (rubric order); each dish over all its runs | 2+ runs per condition |
| 4. Human reference | LLM means and stds against human ratings, next to how far raters are from each other on the same dishes | `--ratings` |
| 5. Triplets | "anchor is closer to near than to far", by kind (`close` / `distinct`) and source (`ai` / `human`) | the triplet dishes |
| 6. Downstream impact | the decision tree with AI vs human features, same policy and simulated user: first-pick acceptance, interactions to acceptance | `--ratings` |

- Sections 2-4 are also reported apart for variant dishes (daily menus) and invariant dishes
  (the fixed-menu catalog). `--date D` instead of `--menu-set` takes one day from the database,
  and `--stored` copies its v2 features as a run with no LLM call, into a file of its own (it
  has 33 keys, extraction runs 32).
- Stability: the default conditions have 3 `repeat` runs and 2 of each shuffle. An SD from two
  runs is noisy, so small differences between conditions are not meaningful; the report says so.
- Human reference, the ratio (LLM-to-rater gap over rater-to-rater gap): about 1 means the LLM
  looks like one more rater; an LLM at the raters' true average would score about 0.7 (1/√2).
- The rating form has a `<feature>_mean` and `<feature>_std` column per rubric feature and a
  `recipe_notes` column. A `.xlsx` form checks the input as raters type and carries the guide
  and the rubric; a `.csv` form is the same columns as plain text. Raters use the extractor's
  rubric (`menus/features/instructions.txt`, `rubric.json`) and look at real recipes or serving
  examples before judging a std.
- The form's dishes: `--all KIND` takes every dish of a kind, `--close KIND` each dish of a kind
  whose closest dish is a collision, with that dish (can raters tell them apart?), and `--n` a
  sample of the rest. A `kind` column shows 고정 메뉴 / 매일 바뀌는 메뉴 / 비교용 예시 (triplet-only);
  rows are grouped by it and shuffled within; `<output>_selection.csv` keeps why each dish is there.
  `--llm-values` writes the same form filled with the LLM's answers (averaged over the runs) to
  set side by side with the raters' copies; it is not a rating, so do not pass it to `--ratings`.
- Triplets are a JSON list or CSV of `anchor, near, far, kind, source, note`;
  `menus/features/benchmark/data/triplets.json` is an AI draft, and `--triplets` takes another file.
- The downstream simulated user is the decision tree's `ResponseOracle`. Its answer
  probabilities are assumptions that real user logs should calibrate once the app records them.
- Downstream favours the human features by design: the simulated user answers from them, so
  the human-feature engine plays against its own truth. The gap measures how much the AI
  features' disagreement with the raters changes recommendations, not that human features
  recommend better.
- `feature_benchmark_results/2026-10-20-luna/` was collected at `e76162b` with the menu model
  setting (#12) applied but not yet committed, hence `e76162b-dirty` in its config. The prompts
  are unchanged since: every run's `prompt_hash` matches the prompt this code builds.

### Human review of the extracted features (P21)

The rating form above asks people for their own values; the review asks whether the LLM's values
are reasonable, value by value. One row per dish shows its 32 means and stds, each with a cell to
mark X when that value is wrong, a status and a comment (`menus/features/benchmark/review.py`).
No LLM call; the database is only read.

```bash
R=../feature_benchmark_results/2026-11-02-review
python manage.py export_feature_review --date 2026-11-02 --n 80 --raters 구본재,김신서,이민규,이승호 --output-dir $R
python manage.py export_feature_review --workbook 메추_음식별_feature_학식_일반_20261104.xlsx --n 66 \
    --raters 구본재,김신서,이민규,이승호 --output-dir $R    # or --stores, from a database with the restaurants
# each rater fills cafeteria_<name>.xlsx and general_<name>.xlsx in place, then:
python manage.py report_feature_review --reviews $R/*.xlsx --output $R/report.md
```

- Marks: X beside a wrong value, blank for a reasonable one. A mean is wrong when it is 0.3 or more
  off the rubric; a std when it plainly contradicts how much the recipes vary. Status 완료 once a row
  is judged; 판단 불가 for an unknown dish (left out); rows without a status are not counted.
- Hard dishes are half of each sample, so the review sees the cases that are easy to get wrong. A
  dish is hard with 2 or more of: a set; no cuisine or several at 0.3 or more; the most means
  between 0.3 and 0.7 (top quarter of its pool); the largest mean std (top quarter). Raters are
  not told which dishes are hard; the hidden sheet 표본 and `<source>_assignment.csv` record it.
- Accuracy: the share of reasonable values on completed rows, for means and stds separately, the
  hard and other dishes weighted by their share of the pool so the oversampling does not lower it;
  the report also gives each stratum's own accuracy. Pass, per source and field, fixed before the
  review: overall >= 95% and every feature >= 85%; a source passes when both fields pass. While a
  stratum of the pool has no completed row, the report says incomplete instead of a pass.
- Each rater reviews different dishes, as many hard ones as the others; `<source>_assignment.csv`
  says who has which. `--overlap` would give that many dishes to every rater, and the report would
  add their agreement (none here).
- `--n` dishes are sampled, in each stratum each group given its share: the cafeteria of a day's
  dishes, the restaurant category of the general menus' (of the dish's menus). A dish is what the
  features were extracted for, not a menu line: `--workbook` groups the team's per-dish export
  (sheet 일반 음식, one row per menu) by linked dish and values, so 6,226 menus become 1,598
  dishes; set = `meal_variety` mean >= 0.5. The 판매 예 column shows up to 3 menus.
- The id, dish and status columns stay in view while scrolling, means are shaded from 0 to 1, and
  the 요약 sheet gives the file's accuracy per feature. The 안내 and 루브릭 sheets hold the guide and rubric.
- `feature_benchmark_results/2026-11-02-review/` holds the cafeteria workbooks of the 2026-11-02
  snapshot (80 of 127 dishes, all 39 hard ones; 20 per rater) and the general ones from the
  2026-11-04 export (snapshot of 2026-11-03; 66 of 1,598 dishes, 33 of the 465 hard; 16-17 per
  rater). Steps: [the handout](../docs/p21-human-evaluation.md); plan revisions, collection log
  and results: [its README](../feature_benchmark_results/2026-11-02-review/README.md).

## Making a new shared snapshot

The snapshot holds one day: its menu items and the cafeterias and dishes they use. Every
dish must already carry v2 features. To make one from the DB you use (the shared Supabase
is only read):

```bash
python -X utf8 manage.py shell -c "
import datetime
from django.core import serializers
from menus.models import Food, MenuItem, Restaurant
items = MenuItem.objects.filter(date=datetime.date(2026, 11, 2)).order_by('pk')
objects = [*Restaurant.objects.filter(pk__in=items.values('restaurant_id')).order_by('pk'),
           *Food.objects.filter(pk__in=items.values('food_id')).order_by('pk'), *items]
with open('menus/fixtures/menus_2026-11-02.json', 'w', encoding='utf-8') as f:
    serializers.serialize('json', objects, indent=1, ensure_ascii=False, stream=f)
"
```

> **Windows 주의:** `-X utf8`을 빼면 파일이 cp949로 저장되어 한글이 깨질 수 있습니다.

Replace the old snapshot, update the date in the tests, docs and `METCHU_MENU_DATE` examples,
and commit. Teammates then run `python manage.py loaddata menus_<date>`.

## Command reference

| Command | What it does | API key |
|---|---|---|
| `migrate` | create the empty DB and tables | no |
| `loaddata menus_YYYY-MM-DD` | load a shared snapshot | no |
| `run_daily_pipeline [--date] [--review PATH]` | fetch + preprocess + tag a day (+ review CSV); runs daily on GitHub Actions | **yes** |
| `fetch_menus [--date] [--no-llm]` | fetch, preprocess and store a day's menu | for new lines |
| `extract_features [--date \\| --stores] [--limit N] [--dry-run] [--force]` | tag new dishes with features | **yes** |
| `extract_allergens [--date \\| --stores] [--limit N] [--dry-run] [--force]` | tag new dishes (with `--stores`, restaurant menu lines) with the allergens they may contain | **yes** |
| `fetch_naver_menus --stores CSV --output PATH` | save the Naver Place menus of the food shops near 서울대입구역 and 낙성대역 to JSON | no |
| `import_stores --file [--dry-run] [--limit N] [--allow-partial] [--no-llm] [--review PATH]` | import the restaurants near the stations from a crawl file | for new lines |
| `run_store_pipeline --file --mapping [--review PATH]` | import, map and tag the restaurants near the stations | **yes** |
| `build_fixed_menus [--start] [--end] [--review PATH]` | rebuild the fixed-menu catalog | for new lines |
| `export_preprocess_review [--date] --output PATH` | the day's results as a review CSV | no |
| `export_candidates [--date] [--meal] [--output]` | candidates + feature schema as JSON | no |
| `build_eval_menu_set --output [--start] [--end] [--dry-run]` | variant and invariant dishes of past days, for the benchmark | for new lines |
| `collect_feature_runs --output --condition [--menu-set \\| --date] [--repeats] [--stored] [--dry-run]` | extract dishes repeatedly for the benchmark | **yes** (not with `--stored`) |
| `export_feature_rating_form --runs --output [--all] [--close] [--n] [--segment] [--llm-values]` | blank human rating form, or the LLM's answers in its format | no |
| `run_feature_benchmark --name (--menu-set \\| --date) [--conditions] [--ratings ...] [--dry-run]` | the whole benchmark into `feature_benchmark_results/NAME/` | **yes** |
| `benchmark_features --runs [--ratings ...] [--triplets] [--policy]` | the feature extraction benchmark report | no |
| `export_feature_review (--date \\| --stores \\| --workbook) [--n] --raters --output-dir [--overlap]` | per-rater workbooks for judging the extracted features value by value | no |
| `report_feature_review --reviews ... [--output]` | the feature review's accuracy, pass and agreement | no |
| `serve_public [--port] [--write-client-config] [--debug]` | run the server behind a Cloudflare Tunnel, reachable from any network ([guide](../client/README.md#from-another-network-cloudflare-tunnel)); needs `cloudflared` | no |
| `demo_llm_engine --date [--meal] [--smoke] [--output]` | run the MVP2 LLM question engine | **yes** (OpenRouter) |
| `benchmark_group --dir --date [--area ...] [--meal] [--simulator oracle\\|llm] [--groups] [--seed] [--workers] [--timeouts]` | group mode against separate sessions on frozen simulated groups ([guide](question_engines/group/README.md)) | with `--simulator llm` |
| `run_engine_benchmark --name [--date ...] [--area ...] [--engines] [--counts] [--repeats] [--limit] [--dry-run]` | the question engine benchmark into `engine_benchmark_results/NAME/` ([guide](question_engines/benchmark/README.md)) | **yes** (the simulated user; OpenRouter for the LLM engine) |
| `build_engine_scenarios` / `collect_engine_sessions` / `benchmark_engines` | its steps one by one; only `collect_engine_sessions` calls an LLM | for sessions |
| `play_engine_session --scenarios --output --tester --order` / `validate_simulator` | the benchmark's user study: a person plays one wish on every engine, hidden (P21) | for LLM sessions |

## Data model (`menus/models.py`)

| Model | One row per | Notes |
|---|---|---|
| `Restaurant` | cafeteria or restaurant | `source` `siksha`: `code` is the Siksha id, e.g. `220동식당`; `lat`/`lng` come from Siksha and are null when it has none. `source` `naver`: `code` is the 상가업소번호, with `category`, `address` and the Naver `place_id` |
| `Food` | distinct (dish name, set status) | a main dish of a sales menu; holds mean `features`, `feature_std`, preprocessing `is_food`, `food_group`, `allergens`. Users see the menu line's `raw_name`, never this name |
| `MenuItem` | dish x restaurant x meal x day | `meal` is `BR` / `LU` / `DN`; `price` in won. A combo line has one row per dish |
| `StoreMenu` | dish x restaurant menu line | the menu boards of the restaurants near the stations; no date or meal. A set has one row per dish; `allergens` are the whole line's |
| `MenuLine` | distinct menu line (`dish_key`) | cache of the dishes a line stands for (`is_meal`, `dishes`, `source`); restaurant lines use `store:` keys |

## Data source

Menus come from the public [Siksha](https://siksha.wafflestudio.com) API by Waffle Studio.

- Endpoint: `https://siksha-api.wafflestudio.com/menus/?start_date=...&end_date=...`
- One request per day (`build_fixed_menus` fetches day by day; long ranges time out).
- The official SNU co-op page (`https://snuco.snu.ac.kr/foodmenu/`) is the planned fallback.

### Naver Place menus of shops near the stations (i3-A2)

The shop list comes from 소상공인시장진흥공단 상가(상권)정보 (data.go.kr, a quarterly
zip of CSVs per province; unzip the 서울 one, about 300 MB). `menus/sources/stores.py`
reads its food shops (대분류 `I2`) other than cafés, bakeries, rice-cake shops and ice
cream. The menus come from Naver Place: Naver has no official API that returns menus
(the Search API's local search and the NCP Maps APIs give names and coordinates only),
so `menus/sources/naver.py` reads the public mobile pages a signed-out visitor sees:

- List: `https://m.place.naver.com/restaurant/list?query=...&x=<lng>&y=<lat>`, searched
  with the shop's name and branch near the shop. The match is the nearest place within
  150 m whose name contains the shop's name (ignoring spaces, case and symbols).
- Menu: `https://m.place.naver.com/restaurant/<place id>/menu/list`. A menu shown only as
  photos gives no items; a price that is not a single amount ("변동", a range) is `null`.
- Both pages embed `window.__APOLLO_STATE__`; if Naver changes it, parsing raises
  `ValueError`. Naver answers non-browser user agents with 429, so a mobile browser's is sent.
  Requests are a second apart.

```bash
python manage.py fetch_naver_menus --stores PATH/소상공인시장진흥공단_상가(상권)정보_서울_202609.csv \
    --output menus/data/naver_menus_YYYY-MM-DD.json
```

`AREAS` in the command sets the stations and radii (서울대입구역 600 m, 낙성대역 500 m):
1132 shops in the 2026-09 file, so about 2000 requests and 40 minutes. Each shop is kept
with a `status`: `matched` (with `naver` and `menus`), `not_found` (Naver lists no such
place nearby, or the shop has closed) or `failed` (a request failed). After five failures
in a row the command writes what it has and exits with an error.

It goes to a JSON file. `import_stores` cleans its menus (drinks, notices, per-person fees)
and puts them into the DB as `StoreMenu`; see
[General restaurants](#general-restaurants-near-the-stations-i3-p9).

#### Committed snapshot: `menus/data/naver_menus_2026-11-02.json`

- Shops: `소상공인시장진흥공단_상가(상권)정보_서울_202609.csv`, from the data.go.kr zip
  `소상공인시장진흥공단_상가(상권)정보_20260930.zip`.
- Menus: Naver Place, fetched on 2026-11-02 from 15:28 to 16:19 KST (51 minutes) with the
  command above, from one machine, signed out, a second between requests.
- Result: 1132 shops in the radii; 809 matched (서울대입구역 581 of 826, 낙성대역 229 of 307),
  323 not found, 0 failed; 11,464 menu items. 149 matched places list their menu only as
  photos and have no items.
- Check: 12 random matches were all the same shop; the two sources' coordinates differ by
  at most 125 m (90% within 12 m). Shops not found are mostly not real names
  ("그외기타간이음식점"), karaoke and hold'em bars, closed shops, and some chains whose
  Naver name differs (e.g. BHC 낙성대점).
- Refresh it by running the command again with a newer CSV; do not edit it by hand.
