# Metchu! — Iteration 5 Demo (SNU SWPP 2026 Team 11)

Metchu helps you decide what to eat around SNU. It asks a few quick questions
and proposes a dish from that day's menus, with the places that sell it, a map
and why it suits you. Friends can also decide together in Group Mode.
This branch is the working demo at the end of Iteration 5: `main` at `c36c72b`
plus the demo video and this guide. The same app is on ONE Store as version 1.1.

## Demo video

[docs/iteration-5-demo.mp4](docs/iteration-5-demo.mp4) (3 min 20 s, no audio)
was recorded on December 4, 2026 on an Android emulator against the team
server, with that evening's real menus. A caption beside the screen explains
each part:

1. **First launch** (0:03). The mascot Churi sets the language, explains the
   location permission and asks for allergies.
2. **Deciding alone** (0:25). Meal, places and price ranges, a few questions,
   one dish with an LLM-written reason, the places on a NAVER map, a place's
   full menu, "Find another", and switching back to an earlier dish.
3. **Accounts and saved places** (1:13). Signing up, starring a restaurant,
   opening it from Bookmarks, and History.
4. **Group Mode, the host's phone** (1:50). The host creates a room, a friend
   joins from another phone, both answer four rounds, the friend agrees, and the
   host finds other places and decides.
5. **Group Mode, a friend's phone** (2:39). The friend joins with the code and a
   name, answers, sees their own dish first, agrees with a heart and gets the
   host's decision.

In parts 4 and 5 the other member is played by a script through the same REST
API, so each part is its own room. The recordings are sped up 2 to 2.7 times.
Opening a route in a map app and the failure screens are not shown. The setup below uses a small committed fixture,
so its dishes and places differ from the video. Earlier recordings are on the
[`iteration-4-demo`](https://github.com/snuhcs-course/swpp-2026-project-team-11/tree/iteration-4-demo)
and
[`iteration-3-demo`](https://github.com/snuhcs-course/swpp-2026-project-team-11/tree/iteration-3-demo)
branches.

## How to run the demo

The demo has two parts: a Django server that runs the question engines and the
group rooms, and an Android app that plays a session against it.

You need:

- Python 3.12 (with [uv](https://docs.astral.sh/uv/), which reads
  `pyproject.toml`) or Python 3.12 or newer with pip
- JDK 21 (the Android build fails on JDK 25)
- Android Studio with an emulator (we used "Medium Phone", API 36) or an
  Android phone; two devices for Group Mode
- Optional: a NAVER Maps client ID for the maps, and an OpenRouter API key for
  LLM-written reasons

### 1. Start the server

Clone the demo branch and set up Python from the repository root:

```bash
git clone --branch iteration-5-demo https://github.com/snuhcs-course/swpp-2026-project-team-11.git
cd swpp-2026-project-team-11
python -m venv .venv
source .venv/bin/activate            # Windows: .venv\Scripts\Activate.ps1
python -m pip install -r backend/requirements.txt
```

The RL engine, the app's default, runs on PyTorch (CPU). On Linux, add
`--extra-index-url https://download.pytorch.org/whl/cpu` to the `pip install`
line to get the CPU build instead of the much larger CUDA one. With uv instead of
pip, skip the venv and prefix each `python` command below with
`uv run --isolated --locked`; it uses the CPU build everywhere.

Then fill a local database and start the server:

```bash
export DATABASE_URL=                 # local SQLite, even if .env names the shared DB
python backend/manage.py migrate
python backend/manage.py loaddata menus_v3_contract
METCHU_MENU_DATE=2026-11-02 python backend/manage.py runserver 0.0.0.0:8000
```

`loaddata` fills the local database with a small synthetic fixture in the
current 53-feature format: 15 campus places and 127 dishes on November 2, 2026,
already tagged, so no API key is needed. The fixture has only that day, which is
why the server is started with `METCHU_MENU_DATE`, and it has no restaurants near
the stations, so pick **Campus** in the app.

On PowerShell, use `$env:DATABASE_URL = " "` and set
`$env:METCHU_MENU_DATE = "2026-11-02"` before running the server command without
its inline `METCHU_MENU_DATE=...` prefix.

Leave this terminal open. To check the server from a second terminal:

```bash
curl -X POST http://127.0.0.1:8000/api/sessions/ -H 'Content-Type: application/json' \
  -d '{"meal": "LU", "engine": "rl", "areas": ["campus"], "language": "en"}'
```

It answers with a JSON session whose `candidate_count` is 103 and whose first
`step` is a question.

### 2. (Optional) Add an API key

The decision tree and RL engines need no key. With an
[OpenRouter](https://openrouter.ai/keys) key (ask the team), the reason for each
dish is written by an LLM; without one, the server writes it from a template.
Put the key in a `.env` file in the repository root **before** starting the
server:

```bash
cp .env.example .env      # then set OPENROUTER_API_KEY=your-key
```

`.env` is gitignored. If the server is already running, stop it with Ctrl-C and
run the last command of step 1 again. Signing in with Google also needs a Google
client ID on both sides; see [backend/README.md](backend/README.md), "Accounts".
Signing in is optional, and a username and password work without it.

### 3. Run the app

Open the `client/` folder (not the repository root) in Android Studio and wait
for the Gradle sync. The app defaults to the team server, which is up only while
the team runs it. To use the local server from step 1 instead, create the
untracked `client/local.properties` with:

```properties
metchu.baseUrl=http://10.0.2.2:8000/
metchu.naverMapClientId=...          # optional; without it the map areas stay blank
```

Then start an emulator from the Device Manager and run the `app` configuration.
From a terminal instead, with the emulator running and JDK 21 as `JAVA_HOME`:

```bash
cd client && ./gradlew installDebug
```

For Group Mode, start a second emulator and install the app there too; both
reach the local server at `10.0.2.2`. To run two copies of one virtual device,
start each with `emulator -avd Medium_Phone -read-only`.

For a phone on a USB cable, run `adb reverse tcp:8000 tcp:8000` and use
`metchu.baseUrl=http://127.0.0.1:8000/`. The
[client guide](client/README.md#run-it) covers this and the NAVER client ID.

If the app says it can't reach the server, the server is not running or
`metchu.baseUrl` points somewhere else.

### 4. Try it

**Alone**

1. On the first launch, Churi asks for the language, the location (used only to
   show you on the map; it never leaves the phone) and any allergies.
2. On Home, tap **Find my meal**. Pick the meal, any of the places (Campus,
   SNU Stn, Nakseongdae) and any price ranges, then **Start**.
3. Answer each question on the five-step scale and tap **Continue**. Back undoes
   the last answer, and **Recommend now** asks for a dish right away.
4. Churi names the dish, then says why it suits you. The result shows the places
   that serve it on a map, each with its own menu name and price. **All menus**
   lists what a place serves; **Directions** and **Open in maps** open a map
   app.
5. The yellow **+** finds another dish; a dish turned down does not come back
   in the session. Tap the dish name at the top to go back to an earlier one.
   Home returns to the start, where **Back to your last session** continues.

**Saved places**

1. In Settings (the gear), open **Bookmarks** and sign up with a username and a
   password.
2. Star a place on a result. Bookmarks open it on a map with directions, and
   **History** lists the dishes recommended to you.

**With friends** (two devices)

1. On the first device, tap **Create a room**, pick the meal, places, price
   ranges and the time per question (10 to 60 seconds), and create it. A guest
   types a name first; a signed-in user appears by username.
2. On the second device, tap **Join by code** and enter the 4-digit code. The
   lobby lists each member's allergies. The host can also add test bots.
3. The host taps **Start · 2** (a room holds 2 to 8). Everyone answers the same
   question; a member who does not answer in time counts as "I'm not sure".
   After at most four rounds, every phone shows the same restaurants and each
   member's dish there.
4. Members tap the heart to agree. The host's **+** offers **Find other
   places**, which adds restaurants and keeps the earlier ones and their votes,
   and **Go here**. After the host confirms, every phone shows "It's … ! See you
   there!".

Questions and dishes depend on your answers and allergies.

### Tests

```bash
python -m pytest backend                                           # no API key or network
(cd client && ./gradlew testDebugUnitTest)                          # JDK 21
(cd client && ./gradlew connectedDebugAndroidTest)                  # needs an emulator
```

On `c36c72b`: 815 backend tests, 286 Android unit tests and 107 on-device tests
pass.

## Environment we used

| | |
| --- | --- |
| OS | macOS 26 (Apple Silicon) and Windows 11 |
| Server | Python 3.12 (uv) or 3.13, Django 5.2, PyTorch 2.14 on CPU, local SQLite or the shared Supabase Postgres |
| Team server | A mini PC run by the team, reached through an ngrok address (the app's default) |
| Question engines | RL (`personal.53.3`, the default) and decision tree for solo sessions; Group Mode uses the decision tree's model; the LLM engine stays on the server |
| Menu features | 53 features per dish; restaurant menus mapped to 267 dish types; computed ahead of time, no key needed for the demo |
| Android build | Android Studio 2026.1, Gradle 8.13, Android Gradle Plugin 8.12, Kotlin 2.0.21, Jetpack Compose, JDK 21 |
| Android target | `compileSdk` 36, `minSdk` 26, NAVER Maps SDK 3.24; Firebase reporting in release builds only |
| Devices | Emulator "Medium Phone" (API 36); Samsung Galaxy S23 (Android 14) in the in-class UAT |

## What the demo demonstrates

### Features implemented

- **Menu database.** A daily job fetches, cleans and stores the SNU cafeteria
  menus, and each menu is tagged with food features and possible allergens.
  Restaurants near 서울대입구역 and 낙성대역 come from Naver Place menus, each
  sales menu mapped to one of 267 dish types.
- **Question engines behind one API.** An RL policy (the default) and a decision
  tree pick the next question from the dishes' features and decide when to
  propose. Both run without an API key.
- **Group Mode.** Rooms for 2 to 8 people with shared, timed rounds, a pick that
  every member can eat, votes, and the host's decision.
- **Accounts.** Optional sign-up with a username and password, or Google, which
  keeps bookmarks and history.
- **Android app.** Solo and group flows in English and Korean, with allergies,
  meal, place and price filters, a map-based result, the places' menus and
  walking directions.

### Major progress during Iteration 5

- **Places instead of distance (A1 #70, A7 #72).** The user picks any of campus,
  서울대입구역 and 낙성대역 and any price ranges, so the server never needs the
  phone's location. The location now only puts the user on the map (A19 #78).
- **Redesigned app (P22 #77, A28 #81).** One animated mascot, Churi, guides
  every screen; NAVER maps with restaurant addresses (A16 #75, A19 #78) replace
  Google Maps.
- **Bookmarks and history (P25 #69, A4 #71)**, kept with the account.
- **Group Mode (P2 #65, P17 #64, P8 #66, P11 #67, A25 #80).** Earlier restaurants
  stay when the host finds others, the host confirms the decision, the host
  role passes on when the host leaves, the host picks the time per question,
  and test bots let one person try a room. UAT cycle 1 asked for the handoff
  and the adjustable time.
- **Five-answer RL policy (#76).** `personal.53.3`, trained jointly on a
  five-answer population.
- **Telemetry for the beta (A10 #73, A13 #74, A22 #79).** A private server log of
  sessions, rooms and app events, and Firebase crash, ANR, usage and
  response-time reports from release builds.
- **Release (P33 #82).** Version 1.1 on ONE Store.
- **Testing.** UAT cycle 2 on November 23 (79 of 102 step results accepted) and
  the in-class alpha test on November 30 (4 testers, mean SUS 81.3). See the
  [UAT analysis](https://github.com/snuhcs-course/swpp-2026-project-team-11/wiki/UAT-Analysis-%E2%80%93-Iteration-5),
  [Testing Documentation](https://github.com/snuhcs-course/swpp-2026-project-team-11/wiki/Testing-Documentation)
  and the [Beta Testing Plan](https://github.com/snuhcs-course/swpp-2026-project-team-11/wiki/Beta-Testing-Plan).

### Known limits

- The committed fixture is small and synthetic, with campus places only. Real
  menus need a menu fetch, and the restaurant menus also need the dish-type
  mapping import ([docs/personal-catalogue.md](docs/personal-catalogue.md)); the
  team server has both.
- Allergen tags are LLM estimates from menu names, not the restaurants' data.
  Two UAT cycle 2 allergy cases are still being reproduced.
- Sessions and rooms live in server memory; restarting the server ends them.
- Group Mode uses the decision tree's model only.
- Recommendation quality with real users is measured in the beta, December 7
  to 11.

## Agent workflow

Codex and Claude Code share [AGENTS.md](AGENTS.md). The
[agent workflow](docs/agent-workflow.md) describes the local task and usage records,
Google Sheets setup, PR/wiki handoff and iteration reports. Start with
`python tools/harness.py --help`; local records and credentials stay out of Git.

## Component guides

- [Android client and REST contract](client/README.md)
- [Menu database and feature extraction](backend/README.md)
- [Decision-tree engine](backend/question_engines/decision_tree/README.md)
- [LLM engine](backend/question_engines/llm/README.md)
- [Requirements, design and testing Wiki](https://github.com/snuhcs-course/swpp-2026-project-team-11/wiki)
