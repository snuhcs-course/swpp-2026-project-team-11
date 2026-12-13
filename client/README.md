# Metchu Android client

The app plays a recommendation session against the Django server. The question
engine runs on the server; the app draws whatever step the engine is on and
sends the user's taps back. The screens follow the first UI/UX design (i3-P4,
11/02): Jetpack Compose, the Pretendard font, one orange key color, English and
Korean text. Settings → Recommendation style offers Default (decision tree) and
Quick picks (RL). The app saves the choice on the device and applies it to new
personal sessions. With no saved choice, it uses Default.

## Run it

1. Start the server from the repository root (see the root README for the
   one-time Python setup):

   ```bash
   python backend/manage.py migrate
   python backend/manage.py loaddata menus_v3_contract
   METCHU_MENU_DATE=2026-11-02 python backend/manage.py runserver 0.0.0.0:8000
   ```

   The shared fixture only has November 2. Without `METCHU_MENU_DATE` the
   server uses today's date in Seoul and the app shows "Nothing to recommend"
   unless that day's menu has been fetched and tagged.

   The shared fixture works with the decision tree and RL; RL runs on CPU without a
   model API key. For the LLM engine, put `OPENROUTER_API_KEY` in the repo-root
   `.env` (see `.env.example`) before starting the server; without it, choosing LLM
   in the app shows an error and the decision tree keeps working.

2. Open the `client/` folder in Android Studio, wait for the Gradle sync, and
   run the `app` configuration on an emulator. Command line:
   `./gradlew installDebug`.

The app defaults to the team's mini PC at `https://theology-panning-custody.ngrok-free.dev/`. To use
your local server from an emulator instead, set the following in the untracked
`client/local.properties` and rebuild:

```properties
metchu.baseUrl=http://10.0.2.2:8000/
```

For a physical phone on the same Wi-Fi, set your machine's LAN address instead,
and start the local server with that address in `METCHU_ALLOWED_HOSTS`
(comma-separated, or set it in `.env`):

```properties
metchu.baseUrl=http://192.168.0.3:8000/
```

```bash
METCHU_ALLOWED_HOSTS=192.168.0.3 python backend/manage.py runserver 0.0.0.0:8000
```

A phone on a USB cable needs no shared network. Forward the phone's port 8000 to
your machine and point the app at the phone's own localhost, which is already in
`ALLOWED_HOSTS`:

```bash
adb reverse tcp:8000 tcp:8000
```

```properties
metchu.baseUrl=http://127.0.0.1:8000/
```

The forwarding is lost when the cable is replugged or adb restarts; the app then
shows "Could not reach the server". Run the `adb reverse` command again.

### From another network (Cloudflare Tunnel)

The setups above need the phone next to the server machine. `serve_public` runs
the server together with a Cloudflare Tunnel, which gives it a public https
address that works from mobile data or any other network. Install
[`cloudflared`](https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/)
on the server machine once (`brew install cloudflared`,
`winget install Cloudflare.cloudflared`), then start the server with this command
instead of `runserver`:

```bash
METCHU_MENU_DATE=2026-11-02 python backend/manage.py serve_public --write-client-config
```

```
Public address: https://calm-red-fox-demo.trycloudflare.com/
Check it:       https://calm-red-fox-demo.trycloudflare.com/api/health/
App setting:    metchu.baseUrl=https://calm-red-fox-demo.trycloudflare.com/   (client/local.properties)
```

1. Open the "Check it" address in any browser; it shows `{"status": "ok"}`. The
   address is printed once the tunnel has connected, but some networks find a new
   address only after about a minute. On SNU campus Wi-Fi, a lookup before then fails
   and the campus DNS remembers the failure for 60 s, so wait a minute before the
   first try, and if it fails, wait another minute rather than retrying at once.
2. `--write-client-config` has replaced `metchu.baseUrl` in `client/local.properties`
   with the address (without the flag, copy the printed "App setting" line there).
   Rebuild and install the app from `client/` (`./gradlew installDebug`, JDK 21); it
   now works on any network for as long as the command keeps running.
3. Ctrl-C, `kill` or closing the terminal stops the server and the tunnel. The app
   then shows "Could not reach the server".
4. To return to the team server, remove `metchu.baseUrl` and rebuild. For an
   emulator or USB phone using a local server, set the corresponding URL above.

Things to know:

- **The address changes on every start** of a quick tunnel, so the app must be
  rebuilt each time. For a fixed address, use a named tunnel (below).
- **Anyone who has the address can use the server**, including the LLM engine and
  so your Gemini quota. Share it only with the team and stop the command when done.
  `serve_public` turns Django's `DEBUG` off and keeps the server itself bound to
  `127.0.0.1`; `--debug` turns `DEBUG` back on.
- The emulator and `adb reverse` setups keep working while it runs, on `--port`
  (default 8000).
- `-v 2` shows cloudflared's own log, for when no address appears.
- Mobile data, or Android's Private DNS (Settings > Network > Private DNS, e.g.
  `one.one.one.one`), avoids the slow campus DNS.
- Quick tunnels do not start if `~/.cloudflared/config.yml` exists; rename it or
  use a named tunnel.

#### A fixed address (named tunnel)

This needs a Cloudflare account with a domain on it. In the Zero Trust dashboard,
create a tunnel (Networks > Tunnels), add a public hostname such as
`metchu.example.com` with the service `http://localhost:8000`, and copy the
tunnel's token. Put both in the repo-root `.env`:

```
METCHU_TUNNEL_TOKEN=eyJh...
METCHU_PUBLIC_URL=https://metchu.example.com
```

`serve_public` then runs that tunnel instead of a quick one, and the app can be
built once with `metchu.baseUrl=https://metchu.example.com/`. The token is a
secret like the API key: keep it in `.env` only.

### Maps (NAVER Maps client ID)

Home shows a still map in a circle around the phone or the campus, and the result screens
show the restaurants on a map; both are NAVER maps (`com.naver.maps:map-sdk`, from NAVER's
own Maven repository, `settings.gradle.kts`). They need the client ID of a NAVER Cloud Platform
**Maps** application (console > Application Services > Maps > Application) with **Dynamic Map**
selected and the Android package `com.example.metchu` registered. Put it in the untracked
`client/local.properties` and rebuild:

```properties
metchu.naverMapClientId=...
```

A build without `local.properties` (CI) reads it from the `METCHU_NAVER_MAP_CLIENT_ID`
environment variable instead. The manifest hands it to the SDK as `com.naver.maps.map.NCP_KEY_ID`.
Without the ID the app works and draws no map: a grey circle on home, a plain grey area on the
result screens, and the launch splash does not wait for a map. With a wrong ID, or one without
the package registered, the SDK shows a toast with the error code (401 the ID or package, 429
Dynamic Map not selected or over quota) and the maps stay grey. The ID ends up inside the APK;
the package registered in the console is what restricts it. Never commit it. NAVER's terms
require its logo to stay uncovered and as provided (the SDK has no other colours of it): home
keeps it inside the circle with a logo margin, and the result maps keep it just above the sheet
(no higher than its half stop). The logo takes no tap on any map (`logoClickEnabled(false)`, `plainOptions` in
`ui/result/NaverMapView.kt`): a tap would open the SDK's dialog with its legend, legal notice
and open source licences. NAVER's guide
asks an app that turns the tap off to offer the legal notice and the open source licences in a
menu of its own, so Settings has a box with "NAVER Map legal notice" (네이버 지도 법적 공지) and
"Open source licences" (오픈소스 라이선스) that open the SDK's own screens,
`com.naver.maps.map.app.LegalNoticeActivity` and `OpenSourceLicenseActivity` (`MapNotices`).

The result maps (a solo result, a room's restaurants, one saved restaurant) stand still
whatever the sheet does: their content padding keeps the bar and the sheet clear and follows the
sheet down to its folded stop, but no higher than its half stop, moving the camera with it
(`setContentPadding(..., false)`), so NAVER's logo and the my-location button ride just above the
sheet (the sheet covers them when pulled up) while nothing on the map moves. While the map follows
the phone the camera stays put instead (`fixed`), since the SDK stops following on any camera
move but its own; the dot then keeps to the middle of what shows. The camera fits the
restaurants above the sheet once it has first reached half, and a chosen restaurant glides to the middle of what shows: the
camera sets off at once and slows into it over 450 ms (`glide`, frame by frame; the SDK's own
easing starts slowly), and stops if the map is moved by hand.
Each restaurant is an SDK `Marker`: a pin drawn once per screen (`Pins`) with a round white hole,
as beside the names in the sheet, 22 dp `LineStrong` grey, or 30 dp `Accent` yellow for the
chosen restaurant (`pinColor`), with the name as the SDK's caption under it (12 sp grey, or 13 sp
dark for the chosen one) on a white halo; the dish, price or votes stay in the sheet. The SDK
places a caption under the pin, else beside or above it, and hides the captions that would still
collide (`isHideCollidedCaptions`), keeping every pin, and hides its own map symbols under the
pins (`isHideCollidedSymbols`); the chosen marker is on top and always shows its pin and caption.
A marker changes only when it is chosen or unchosen, so moving the sheet or the camera redraws no
marker. Two restaurants at one spot (자하연 2층 and 3층, 3식당 and 두레미담) share one pin, the
chosen one's. A tap on a pin chooses it as soon as the finger lifts (`detectPlaceTaps` finds the
marker with `pickAll`; the SDK's own marker clicks wait about 300 ms to rule out a double tap)
and scrolls the sheet's list to its row (`revealing`).

### Room invites in KakaoTalk (Kakao native app key)

The lobby's share button sends the invite as a KakaoTalk message (`com.kakao.sdk:v2-share`, from
Kakao's Maven repository, `settings.gradle.kts`) whose "앱에서 열기" button opens the app on the
join screen with the code (`kakao<key>://kakaolink?code=<code>`, post-A2). There is no web page
or server request in between. It needs the native app key of a Kakao Developers app whose Android
platform has the package `com.example.metchu` and the key hash of every keystore that signs a
build (debug and release; `keytool -exportcert -alias <alias> -keystore <file> | openssl sha1
-binary | openssl base64`). Put the key in `client/local.properties` (or
`METCHU_KAKAO_NATIVE_APP_KEY`) and rebuild:

```properties
metchu.kakaoNativeAppKey=...
```

Without the key, or on a phone without KakaoTalk, or if KakaoTalk refuses (a key hash that is
not registered), the share button opens Android's share sheet with the code alone. A friend
without the app who taps the button goes to the market URL set in the console. Like the NAVER
ID, the key ends up inside the APK and is restricted by the registered package and key hashes.

### Google sign-in (optional)

Signing in with a username and password needs nothing more. "Continue with Google" and
the Account page's Google row (to link one) appear only in a build with a web OAuth client ID; set it up once in
the Google Cloud project (Google Auth Platform):

1. **Branding / Audience**: an External app in testing, with the team's Google accounts as
   test users.
2. **Clients > Web application**: its client ID is what the app asks Google to address the
   sign-in token to, and what the server checks it against. No client secret is used.
3. **Clients > Android**: package `com.example.metchu` and the SHA-1 of the keystore that
   signs your build. Everyone who builds an APK adds one with their own SHA-1. Read it from
   Gradle, which names the keystore it actually signs with (`ANDROID_USER_HOME` can move the
   debug keystore away from `~/.android`):

   ```bash
   ./gradlew signingReport    # Variant: debug -> Store: ... and SHA1: ...
   ```

   With a SHA-1 the project does not know, Google's sheet closes without a token and the
   device log (`adb logcat -s Auth.Api.Credentials`) says `UNREGISTERED_ON_API_CONSOLE`.

4. Put the **web** client ID in `client/local.properties` and, as `METCHU_GOOGLE_CLIENT_ID`,
   in the server's `.env`, then rebuild:

   ```properties
   metchu.googleWebClientId=1234567890-abc.apps.googleusercontent.com
   ```

The device needs Google Play services and a Google account (an emulator with a Play Store
image works once you sign in to Google on it). Google shows its own account picker; closing
it changes nothing.

The phone's position stays on the phone (i5-A19): it is only drawn as NAVER's blue dot on the
result maps, and no request carries it (`NoLocationSentTest` checks the session, prewarm and room
bodies). With location allowed the dot shows as soon as a result map opens, without moving the
map (`NoFollow`). The first launch asks for location once (allowing it is optional), and the result maps'
my-location button (a white 40 dp circle at the bottom right, just above the sheet) asks again on
its first tap, or opens the app's system settings once Android will not ask any more; allowed,
taps go round (`nextTracking`): the first moves the map to the phone and follows it (the icon
turns blue, `Palette.Location`), the second also turns the map the way the phone faces (`Face`,
a blue arrow; the heading comes from the rotation vector sensor while this lasts, and again when
the app comes back to the screen, `CompassSwitch`), and the third stops and glides back to the
restaurants; the map turns upright at once whenever it stops turning with the phone (moving the
map also stops following). The position comes from Android's own `LocationManager` (`ui/result/PhoneLocation.kt`),
so the app needs no Google Play location library. Home's map only centres on it, with no dot:
it opens at once on the last known fix, of any age (`lastFix`), or without location or a fix on
the point of the SNU Gwanak campus's address (서울특별시 관악구 관악로 1, 37.459882,
126.951905; `CampusAddressPoint`; `homeCenter`). With location allowed it
then listens for one new fix within 100 m for up to 10 s (`freshFix`) and, once the map has
first drawn, glides there over 700 ms at the same zoom; the reveal does not run again and the
splash does not wait for the fix. Settings shows
whether location is allowed and its row asks for it, or opens the system settings to change it.
An app cannot take back its own location permission (`revokeSelfPermissionsOnKill` and a
restart took nothing back on an Android 15 phone), so with location allowed the developer
menu's reset first opens the app's page in the system settings (`AppContainer.openAppSettings`,
which UI tests replace) for the user to turn location off there, and resets once the app is back
on screen (`ON_RESUME`; the pending reset is saved state, so it also survives the process Android
ends when the permission is taken back). Without location it resets at once. While location is
allowed the first launch passes over the location ask (`setupStep`), going forward and back, and
shows Churi's yes in its place.

The filter picks where to eat instead of a position (i5-A1), one or more of: on campus (the
cafeterias), near 서울대입구역 and near 낙성대역 (i5-A7); the server keeps only the restaurants
of those areas (backend/README.md, "Areas", which also gives the rollout order: the server
before the APK). The home map centres on the phone or the campus (see above), whatever is picked. The maps show
no distances or walking times. Walking directions pass only the destination, and the map app
picks the start itself.


### Telemetry (Firebase)

The beta's telemetry (i5-A22) goes to the team's Firebase project. Two things must both be true
for a build to report:

- **It has the project's config.** `client/app/google-services.json` is shared privately and never
  committed (`client/.gitignore`). Without it the Firebase plugins are not applied, Firebase does
  not start, and the app reports nothing (`Telemetry.None`), so tests, CI and builds without it work
  as before.
- **Telemetry is on for the build.** It is always on in a release build. A debug build is off unless
  it is one for testers: `metchu.telemetry=on` in `client/local.properties`, or
  `./gradlew assembleDebug -Pmetchu.telemetry=on`. That keeps developers' runs and the UI tests
  out of the beta's numbers. Off, the manifest turns Firebase's own collection off too
  (`firebase_*_collection_enabled`, from `BuildConfig.TELEMETRY`).

| Metric | Where it comes from | Where to read it |
| --- | --- | --- |
| Crashes | Crashlytics, by itself | Crashlytics > Issues |
| ANRs (Android 11+) | Crashlytics, by itself, from the system's exit reasons on the next launch | Crashlytics > Issues, filtered to ANRs; ANR rate = users with an ANR / users (goal < 1%) |
| Feature usage | `Telemetry.feature`: one Analytics event per action, named in `data/telemetry/Telemetry.kt` (`Feature`): `solo_*`, `room_*`, `account_*`, `menu_open`, `directions_open`, `map_open` (these three with `from`: `solo`, `group` or `saved`), `bookmark_add`, `saved_clear`. An action counts when its request goes out: not a retry, not a second tap while one is on its way, not a closed Google picker. Once a room has test bots (the server's `bots`, i5-A25), no phone in it counts its room actions; creating and joining it count, since no bot is known yet | Analytics > Events (counts), DebugView (live) |
| Response time | `TimingInterceptor` on every Retrofit client: one Performance network trace per request, with its code and the sizes that are known, under a URL with `:id`, `:code` and `:n` in place of session IDs, room codes and bookmark IDs. Performance drops a request that got no reply (a timeout, no network), so that one is the Analytics event `request_failed` (`method`, `path`, `waited_ms`). A request the app cancelled itself (a poll it no longer needs, a room it left) is not reported | Performance > Network requests; Analytics > Events for `request_failed` |
| Logs | Each feature is also a line in the Crashlytics log (`FirebaseCrashlytics.log`), so a crash or ANR report shows the steps before it. A reply the app could not use (cut short, malformed or with unexpected fields), and an unexpected room error, are non-fatal reports. They keep only the exception types and the stack (`ReportedError`): messages can hold a reply's raw values | Crashlytics > the issue's Logs tab |

Analytics also counts sessions and active users by itself (`session_start`, `user_engagement`),
the denominator for the ANR and crash rates. Performance traces the app's start by itself.

**What is sent.** Feature parameters are choices the app offers:
- the engine, meal, areas and price ranges;
- the answer ID;
- whether the user is signed in;
- the screen a map was opened from.

Restaurant names, typed text, allergies, positions and tokens are never sent. The advertising
ID and ad personalisation are off, and the advertising permissions Analytics would merge in
(`AD_ID`, `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`) are removed
(`AndroidManifest.xml`). Firebase itself still collects:
- an installation ID;
- the device model and OS;
- an approximate region from the IP address.

The privacy policy and the store's data forms must list these.

**Setting it up.** In the Firebase console, add an Android app `com.example.metchu` to the team
project, with Analytics, Crashlytics and Performance Monitoring turned on. Download its
`google-services.json` into `client/app/`. Rebuild with telemetry on (see above) for a build that
reports.

To watch events live while testing:

```bash
adb shell setprop debug.firebase.analytics.app com.example.metchu   # Analytics > DebugView
adb shell setprop debug.firebase.analytics.app .none.                # afterwards
```

Crashlytics sends a crash or ANR report when the app next starts, and shows it under Issues within
a few minutes.

**Telemetry is separate from the server's interaction log.** That log records the server's
side of sessions and rooms (backend/README.md, "Interaction logs"). It also records the app
events, which `RecommendViewModel.track` sends with the session.

## Screens

The app stays in portrait: it does not turn with the phone.

| When | Screen | Actions |
| --- | --- | --- |
| first launch | After the "metchu!" splash, Churi says hello (in both languages), asks the language (Korean or English, asked in both), confirms it in that language ("Let’s talk in English!", 한국어로 얘기해요!), asks for location (Figma intro4-location: "To show where you are on the map, I need your location!" over a drawing of Android's dialog with "While using the app" ringed in yellow, a white "Not now" over a yellow "Allow location") and answers (intro4-granted "Nice! Now you can see where you are on the map.", shown in place of the ask when location is allowed already, or intro4-denied "No problem! You can allow it later in Settings." with a white "Allow location" over Continue), asks about allergies (a four-column grid of round toggles that scrolls, a note that they change in Settings; English names in 12 sp), then, still at the top right, "Great! Shall we find something to eat today?" | each step is a full screen; its continue button turns yellow once Churi has finished talking; a language switches the app at once; ‹ returns to the step before; Start goes home; Allow location shows Android's dialog, and Not now or a refusal goes on to the denied line; an install that stopped at the removed account or old location step (both after the language) goes on at the location step, and one already at Allergies or past them goes on without it, and one that stopped at the removed start-screen tip goes home |
| no session | Home: the "metchu!" wordmark, "A few questions, and I'll pick your meal.", Churi on a round map around the phone's last known place, or the campus's address point (관악로 1) without location or a fix, which glides to a fresh fix when one comes (zoom 15.5, no gestures, no location dot; a grey circle without a NAVER Maps client ID), "Find my meal", and "Create a room" and "Join by code" side by side | "Find my meal" opens the filter; the two room buttons open the room's screens (a guest names themselves first); the gear (top-right) opens Settings; while a session was left with home, an underlined grey "Back to your last session" (지난 추천으로 돌아가기) centred just above "Find my meal" returns to it, fading in and out |
| Find my meal | Filter: Churi asks "What kind of meal are we after?" over a box with rows Meal (Breakfast / Lunch / Dinner), Place (Campus / SNU Stn / Nakseongdae; 교내 / 서울대입구 / 낙성대; English picks in 12 sp so the row fits on a 360 dp phone) and Price (₩ / ₩₩ / ₩₩₩), a two-line note (pick every place and price range; what each ₩ covers) and Start | the meal is one pick and starts at the next one the cafeterias serve; places and price ranges take one or more, each tap turning one on or off, and are kept for the next launch; with no place or no price range Start turns grey, does not start and reads "Pick a place" or "Pick a price range" (장소를 선택해주세요, 가격을 선택해주세요); Start sends the session, Churi nods and says "Hang on, I'm looking for your meal!" while the button stays grey (at least 0.7 s), then the question fades in; ‹ or Back goes home |
| Create a room, Join by code (guest) | Name: Churi asks "What should I call you?", a name field, a note that everyone in the room sees it and signing in uses the account name | "Next" needs a name and goes on to the room's screen; the name is offered again next time; ‹ goes home |
| Create a room | The filter's rows plus Time limit (10, 15, 30 or 60 s; 15 at first), the note and "Create a room" | the choices work and are kept as on the filter; the button is grey and takes no taps while the room is created; a failure covers the screen (see "Problems" below); ‹ returns to the name (a guest) or home |
| Join by code | Four round code places filled from an in-app number pad with round keys (the next place ringed in yellow) | "Join" turns yellow once four digits are there and is grey while joining; a wrong, started or full room, too many attempts or no server cover the screen (see "a failed request" below), and "Go back" returns to the code; ‹ returns to the name (a guest) or home |
| gear | Settings: the account row (signed out: "Not signed in"; signed in: the username), a box with Bookmarks and History, one with Allergies, Recommendation style, Location permission ("Allowed" / "Not allowed") and Language (what is picked or allowed on the right), a box with "NAVER Map legal notice" and "Open source licences" (the SDK's screens; see "Maps"), the Developer menu in its own box, and the team's names | every change is kept at once; the account row opens Log in (one box for the username and password, "Log in", "Continue with Google" when built with it, and "No account yet? Sign up" under them, whose underlined link adds the confirmation) or, signed in, Account (username, Google link, "Log out"); a guest who opens Bookmarks or History logs in first and then sees the list; Allergies is the first launch's grid with the AI note; Language checks the one shown; Recommendation style checks the active choice and saves a tap immediately; the Developer menu resets the app to its first launch (choices, allergies, language and a session left with home forgotten, still signed in; with location allowed, the app's system settings page opens first so the user can turn location off, and the reset follows on the way back) and deletes all bookmarks or all history (signed in only; the row then says "Deleted") |
| Bookmarks, History | The account's saved restaurants (name, the address under it when the server knows one, since the campus cafeterias have none, and a yellow star) or the dishes it was recommended (name, then restaurant and the local time, e.g. "26/11/07 오후 1:23" or "11/07/26 1:23 PM"), newest first | ‹ returns to Settings; a list that takes more than a moment shows pulsing grey rows until it comes; an empty list says so in a grey line ("No bookmarks yet." / "No recommendations yet."); only a failed load offers "Try again"; a row opens its restaurant alone on the map (Figma 즐겨찾기 → 식당, 추천 기록 → 식당): the bar names the restaurant (a bookmark) or the dish it was recommended (history), with ‹ only; the sheet has the restaurant with its yellow pin, its address when the server knows one (under the dish, for history), its star, and Directions and Open in maps; no home, no chevron, no + and no All menus (there is no session to read the menu from); ‹ or Back returns to the list. The map, the pin and the two buttons use the `lat` and `lng` the list's item carries (i5-A16); an item without them opens on campus with no pin and no buttons |
| Account | Log in or Create an account: username, password (twice to create one), the rules, "Continue with Google" in a build with a Google client ID | "No account yet? Sign up" / "Already have an account? Log in" under the buttons switches between the two (only the underlined word is a link); a problem shows in yellow under the line below the fields (the rules, when signing up), which stays; the token is kept in its own preferences file, which backup leaves out |
| `question` | Churi in the middle asks the question in its bubble (typed in); the progress bar across the top between ‹ and home, on the line of their icons, with the phase right under it and "Recommend now" once there is an answer; the answer picked in words under Churi; the five-circle slider (✕ … ✓) under "No", "Doesn't matter" and "Yes"; Continue | a tap or a finger drawn along the slider picks an answer (letting go well off the row keeps the earlier pick) and the yellow fill glides to it; Continue waits for an answer and for Churi to finish typing, then sends it while Churi nods, and stays grey until the reply; ‹ or Back undoes (on the first question, leaves for the filter); home leaves |
| `guess`, `recommendation`, before the map | The reveal (Figma result · 째릿, 안내 1, 안내 2): the question fades, Churi hops with a "!" and glares, then says "For lunch today… how about **dish**?" and, after Continue, why: the server's reason, "Working out why this suits you…" while it is written, or a short line when there is none | Continue is grey while Churi types; on the session's first dish (a `guess`) Churi adds "Fancy something else? Tap + on the map."; Continue on the reason fades the map in over Churi and slides its sheet up; ‹ goes from the reason to the dish and from the dish back to the last question |
| `guess`, `recommendation`, map | The dish in the bar (with a chevron that lists the dishes found so far when there are several), a 1 dp line under it, a NAVER map with a grey pin and name for each restaurant (the chosen one a larger yellow pin; names that would collide are hidden by the SDK, the pins stay; see "Maps") and the my-location button, and a sheet listing the restaurants, one item each however many menus it sells the dish as: the name (always dark) with a 16 dp pin 2 dp after it (yellow for the chosen restaurant, grey `LineStrong` for the others, fading over 150 ms; Figma 04-result, C2), a "dish · price" line for each of its menus and meals (the folded sheet joins them on one line), the address when the server knows one (none for the campus cafeterias), a star when signed in, and All menus / Directions / Open in maps; the folded sheet keeps the chosen name with its yellow pin | the sheet rests at half, up under the bar (no grabber, no corners) or down to the chosen restaurant's line; its grabber drags it or a tap moves it one stop, and its list scrolls at every stop but the lowest; a row or pin chooses the restaurant and glides the map to it, and a pin also scrolls the list to its row; once the list is scrolled its top fades out under white; the star saves or removes the restaurant (A4); All menus is outlined in yellow and opens the restaurant's dishes at its meals under it, the dish found in yellow (pulsing grey rows while they take more than a moment); Directions opens a walking route in Naver Map, else Kakao Map's web link, with only the destination; Open in maps shows the place in Naver Map, any map app (`geo:`) or Kakao Map's web link; the yellow + opens into "Find another" and a tap on that turns the dish down and asks on, a tap elsewhere closes it; leaving (‹, which undoes, Find another or home) drops the sheet and fades the map out blurring (API 31+) |
| room `lobby` | Churi asks the host to share the code (others: it waits for the host; a full room: "The room is full! Shall we start?"), the code in four round places, "n here · up to 8" ("8 here" once full) over a list of who is here (this phone's row in yellow with "(you)", "Host" and allergies on the right, then "Waiting for friends to join" until the room is full; the host also has "+ Add a test bot" in every build while the room has space, i5-A25), a note on the time limit and private answers, and at the bottom a round share button (a KakaoTalk message with an "Open in metchu!" button, else Android's share sheet with the code, post-A2; always there) left of the main button | the host's "Start · N" is grey while the host is alone or the room is starting (TalkBack then reads it as loading); others have a grey "We'll start when the host does" in its place; a full list scrolls inside its box; ‹ or Back leaves the room and goes home |
| room `asking` | The progress bar across the top on the line of the home icon (no ‹), with "Question n / max · phase" under it; the members' initials over Churi's bubble, this phone's first, four to a row with a second row above (yellow ring and check once answered, never what); the shared question in the bubble; "Answer within N s" under Churi (`round_seconds`, the host's pick) until an answer is picked; the slider and Continue as on a solo question | Continue sends the answer picked, which is final; the button then reads "Waiting for the others"; a press still held when the round moves on picks nothing; in the last 5 s without an answer the phone ticks once; at 0 the server answers "not sure" for the silent; home or Back asks before leaving on a full screen (Churi: "Leave the room? You can't come back in.", "Leave" / "Stay"), since nobody can come back |
| room `done`, before the list | The reveal as on a solo result, without ‹: "For lunch today… how about A or B?" (A이나/A나 B by A's last sound), then why (the engine's reason kind: balanced, or no one unhappy) | Continue on the reason opens the restaurants |
| room `done` | The bar names the restaurant shown, with a chevron that lists them all, and home; the map with every restaurant the room has been shown, as on a solo result; the sheet lists them, the newest find first and each find in the server's order: the name with its pin (yellow for the one shown, as on a solo result) and a chevron, the address under it when known, "Agree n" and a heart at the right (filled yellow, the count bold, once this phone agrees); the restaurant shown is open: each member's name ("(you)" first) with their dish and its price there in a box, then All menus (the restaurant's dishes at this meal, the ones suggested to the room in yellow), Directions and Open in maps | a row, a pin or the bar's list shows a restaurant and opens it, closing the other; a tap on an open row folds it; the heart agrees and a second tap takes it back, until the host decides; the host's yellow + opens into "Go here" and, while the server says `more`, "Find other places", which adds restaurants the room has not been shown, with no votes yet, and every phone moves to the first new one; the earlier ones keep their votes; members have no +; "Go here" asks on a full screen ("Shall we go with **A**?", A으로/A로 by A's last sound; "Go back" / "Decide"); once the host decides every phone hears it once ("It's **A**! See you there!", Continue), then the sheet keeps only that restaurant, open, with no votes, chevrons or +; home or Back asks before leaving until the host has decided, and leaves at once after |
| room `done`, no restaurant | A problem screen: no restaurant everyone can eat at | "Go back", ‹, home or Back leave the room and go home |
| `unavailable` | A problem screen (below): every dish seen, no dish in the picked price ranges, none free of the saved allergies, or no menu for the meal yet | ‹ undoes when it can, else returns to the filter; home and "Go back" go home |
| a failed request | A problem screen (Figma 05-states): Churi in the middle says what went wrong, ‹ and home at the top, one white button at the bottom | "Try again" (no server, server error) sends the request again, except a room's "Find other places", which may have gone through, so it reads the room instead; "Go back" returns to the screen under it (a wrong, started or full room code, too many attempts, no restaurant for everyone, settings the server cannot start with) or goes home (a lost session, an unavailable engine, the LLM away from the cafeterias, a closed room); ‹ or Back puts it away without retrying |

The five circles send `no`, `probably_no`, `any`, `probably_yes` and `yes`, left
to right; the app no longer offers `unknown` (the frames have no "I'm not sure"; a
silent group member still gets it from the server). The scale is drawn by the app for the
answer IDs the engines share (`AnswerId`); a circle whose ID the server does
not offer, and every circle while an answer is on its way, is dimmed: its outline and icon
fade to 30 %, and the line behind them with them in the same colour, while their white stays
solid, so the line does not show through. Each change of pick gives a firmer tick than before (the 03-session memo
asked for stronger haptics) and Continue a confirm. An answer sent is dropped if Back
moved the session meanwhile. The progress bar fills by `1 − 0.72^answers` (at least answers ÷
`max_questions` when the server caps them), up to 95 %.

The app fetches a reason after displaying a proposal and fetches it again if
the user changes the answers and sees the same proposal. With `OPENROUTER_API_KEY`
set, a reason request for any engine can make up to two model calls. Without the
key, or without evidence that a dish fits the user's answers, the server can
give a template explanation. A Korean reason is drafted from the questions and the dish's traits
in Korean (`label_ko`), so the model copies words instead of translating them (post-A3). Churi says it after naming the dish; until it arrives Churi says it is
working out why, and a network failure falls back to a short line.

"Find another" is `feedback` with `accepted: false`: the result screen shows a
`guess`, and the app never accepts one. Leaving with "Start over" simply drops
the session; home keeps a session with an answer or a dish in it so home can
offer to resume it until a new one starts. Home on a question or result goes home; ‹ on the
first question (and on `unavailable`) goes back to the filter. The result's cafeteria list
is in the server's order; the session already holds only the picked areas. The
selected cafeteria is kept by name.

Since the app never accepts a guess, it tells the server's interaction log what the user did
instead (`POST /api/sessions/<id>/event/`, i5-A13): `home` when a session is left for the start
screen, `resume` when one is taken up again, `directions` when a map app or the browser opened a
cafeteria's walking directions (nothing when no app could), `bookmark` once the server has saved one
(not for a removal or a save that failed), for the session on screen at the tap, and `background`
when the whole app goes to the background with a session on screen (`ProcessLifecycleOwner`, which
does not stop for a rotation). `RecommendViewModel.track` sends them beside the other requests; a
failure is only logged on the phone, never shown, and holds nothing up. Every new session sends
`"app_events": true`, so the server's report counts a session that ended without any event too.

The meal starts at the next one the cafeterias serve (breakfast before 10,
lunch before 15, dinner after); one the user picks is kept until the app closes. The areas and price ranges (every one until the user changes them; the single area or price an app from before i5-A7 kept becomes its set), round time, engine and allergies are kept on
the phone (`SettingsStore`, `AllergyStore`, SharedPreferences). So is the room the phone is in
(`DeviceRoomStore`, its own file, which backup leaves out, post-A1): each time the app comes to
the front outside a room it goes back into that one, with an empty question history, so a phone
that closed the app or lost its process during a room comes back to it. Leaving the room, or
finding it closed, forgets it; a room already decided or from another day is left instead of
entered. An invite's KakaoTalk button (see "Room invites in KakaoTalk")
opens the join screen with the code filled in, after a guest's name; it parks a solo session as
home does and is ignored inside a room. The language
follows the phone until Settings picks one (`AppCompatDelegate` per-app
locales). A new session asks the server for the app's language (`en` or `ko`), so
questions come in that language too. Food and cafeteria names are shown as the
server sends them, in Korean.

While an answer's request runs Continue is grey and other taps are ignored. A failed request
covers the screen with a problem screen; becoming a room's host is the one piece of news without
one: a small grey note under the top bar until the next request.
Screens are white under a transparent navigation bar; scrolling ones fade into
white above it. Every cold start shows the "metchu!" splash for at least 0.7 s over the first screen; when
that is home, the splash stays until home's map has drawn (2.5 s at most), then fades. Android
12+ shows a plain white system splash before it. Every time home comes in (after the splash or
the first launch's steps, during which the map is started unseen so it is ready, back from the
settings, a session, a room or a result), its round map
opens out from the centre as a growing circle (600 ms) once the screen has come in and the map
has drawn a full, settled frame with its labels (2.5 s at most), the map itself staying still.
The map is drawn while still clipped away, since a TextureView map that is not drawn stops
rendering. Screens change with short fades,
but Churi does not fade between two screens that both show it: there is one Churi
(`ui/common/ChuriStage.kt`), and each screen only marks where it stands (`ChuriSpot`). Churi
flies there from the last screen's spot (420 ms) above both screens, keeping its breath, blinks,
nods and glare, and settles into the new screen once the old one has gone. A screen with
Churi's bubble then fades in as the bubble pops in, and only then does the bubble type (and the
continue button wait for it); a leaving screen keeps what it showed (a result keeps its dishes,
so the bar's chevron does not appear on the way out). Home stays, unseen, until the next screen
is in, so its map goes once Churi has landed, and a map that leaves shuts down 600 ms later
(`NaverMapView`) so its teardown does not stall a screen change. Picks (capsules) are grey,
or white with a yellow outline and dark text once picked; the small buttons (All menus,
Directions, Open in maps) look like unpicked capsules. The reveal's timings (`Motion`, `ChuriTiming`)
come from client/tools/churi-result-sim.html and churi-tuner.html.

Within a screen nothing pops. Toggles change colour over 150 ms (`COLOR_FADE_MS`) and pressed
controls shrink a little, the star and heart included. Text that changes in place crossfades over
the same 150 ms: button labels, page titles, a row's value (and it fades out when it goes), the
bar's title, the folded sheet's line, the vote count, the lobby's member count and the seconds left
turning into the answer picked. A check, the "Recommend now" link, a star once the bookmarks load
and home's way back to a session fade in and out (`Fading`); a row's dividers fade too. A box that
opens under what opened it unfolds down from its top edge, fading in and growing from 96 %, and
folds back up the same way (`Unfolding`, `Motion.UNFOLD_MS` = 220 ms, the yellow +'s easing): the
bar's list of dishes or restaurants (its chevron turns up with it; a tap outside, Back or a pick
folds it), All menus, an open group restaurant, a login or account problem, the sign-up's second
password field, and a member joining or leaving the lobby. Grey placeholder rows crossfade into
what they wait for. A result sheet's first line stands as far below its top at half as folded
(24 dp; 18 in a room), so folding it only hides what is under that line. The sheet keeps its
full size and slides (its shadow is drawn once), and only its list fits to what shows; folded,
the list stays composed but hidden, so unfolding builds no rows. Every top
bar puts its icons and title halfway down the bar (`TopBar`, 65 dp; 57 dp on the maps), with as
much room above them as below. A map's title stays in the middle of the screen with 60 dp
clear on each side, even when the bar has only home (a group result). A typed room code digit pops in, and an answered member's check pops onto
their chip. With the system's animations off all of this is instant.

An LLM step waits for the LLM, usually a few seconds and at most about 20 (two
10-second attempts) before the server falls back to a fixed question or a
random dish. The app's read timeout is 30 seconds; raise it in
`RetrofitInstance.kt` if you raise `METCHU_LLM_TIMEOUT`. The LLM engine proposes
single dishes only, never a group.

## Structure

```
data/model/SessionState.kt          JSON shapes returned by the server, and the answer IDs
data/model/Allergen.kt              the allergens the server accepts (backend/menus/allergens.py)
data/network/ApiService.kt          Retrofit endpoints and request bodies
data/network/RetrofitInstance.kt    server address and HTTP client
data/telemetry/                     crash, ANR, feature and response-time telemetry: Firebase when configured, else nothing (see "Telemetry")
data/model/RoomState.kt             a group room as one member sees it
data/network/RoomApi.kt             Retrofit endpoints of the group rooms
data/repository/RecommendRepository.kt   the session requests; with RoomRepository the only classes that call Retrofit
data/repository/RoomRepository.kt   the room requests, with the member token
data/repository/AllergyStore.kt     the user's allergies, on this device
data/repository/SettingsStore.kt    the engine, areas, price ranges and round time choices and the first launch's progress, on this device
data/location/LocationPermission.kt the location permissions and how a request for them ended (local only)
ui/main/MainActivity.kt             hosts the Compose app
ui/main/MetchuApp.kt                picks the screen for the session's step; the problem screens over it
ui/main/Problems.kt                 which button each failure's screen gets, and why nothing can be recommended
ui/main/RecommendViewModel.kt       session state, question history, loading and error LiveData
ui/start/                           home, the filter and the meal choice; Entry picks among the screens before a session
ui/setup/                           the first launch's steps
ui/settings/                        settings pages for allergies, recommendation style, language and developer tools
ui/account/                         log in, the account, bookmarks and history, AccountViewModel
ui/question/                        the question screen and its reveal (SessionStage), the answer slider, progress
ui/result/                          the map-and-sheet screens (a result, a saved restaurant), their markers, framing and my-location button, directions and map links
ui/group/                           group mode: name, new room, join, lobby, shared question, restaurants, the decision and leaving; GroupViewModel polls the room
ui/common/                          shared buttons, pills, sheets; Kit.kt and ChuriScreen.kt hold the metchu-new kit
ui/theme/Theme.kt                   colors, font and text sizes of the design foundation board
```

The font is Pretendard (SIL Open Font License), subset to the 2,350 KS X 1001
Hangul syllables plus Latin and renamed MetchuSans, as the license's reserved
font name requires. Rarer syllables fall back to the system font. The license
is in `app/src/main/assets/licenses/pretendard-OFL.txt`.

The launcher icon is the adaptive icon of the Figma file's icon page (frame
"Android-final"): round-eyed Churi inside the safe zone,
as a vector foreground (`res/drawable/ic_launcher_foreground.xml`) on white.

## REST contract (`backend/recommend`)

| Request | Body | Effect |
| --- | --- | --- |
| `POST /api/sessions/` | `{"date"?, "meal"?, "engine"?, "allergies"?, "language"?, "areas"?, "price_levels"?, "app_events"?}` | Android sends the engine selected in Settings (`decision_tree` or `rl`), the meal (`BR`, `LU`, `DN` or the whole day), the app language (`en` or `ko`) and the picked `areas`, always and at least one: `campus` (the cafeterias), `snu_station` and `nakseongdae` (the restaurants around that station). No location is sent. `price_levels` (one or more of 1 to 3, always sent) keeps only dishes in one of those bands; all three is any price (backend/README.md, "Price range"). Apps from before i5-A7 send one `area` and `price_level`, which the server still reads. Any area besides `campus` rejects the LLM engine (400 `area_llm_unsupported`). With `allergies`, dishes whose tags are missing or contain an excluded allergen are withheld. `app_events: true` (always sent since i5-A13) tells the server's log that this app sends app events (`event` below). |
| `POST /api/sessions/prewarm/` | `{"meal"?, "areas"?, "allergies"?}` | 204. The filter sends it when it opens and when the meal, areas or allergies change, while an area is picked, so the server has built the restaurant catalogue before Start. It creates no session |
| `GET /api/sessions/<id>/` | | Current state |
| `POST /api/sessions/<id>/answer/` | `{"question_id", "answer_id"}` | Answer the current question |
| `POST /api/sessions/<id>/feedback/` | `{"guess_id", "accepted"}` | Accept or reject the current guess |
| `POST /api/sessions/<id>/recommend-now/` | | Ask for a guess immediately |
| `POST /api/sessions/<id>/undo/` | | Go back one step |
| `POST /api/sessions/<id>/ban/` | `{"food_id" or "food_group", "banned"}` | Keep one dish, or every dish of a `food_group`, out of the rest of the session (`banned: false` lets it back). The step on screen stays; the next action that would show the dish turns it down, and an undo that would goes back further. Bans end with the session. The phone no longer calls it (i4-A10, i4-A22) |
| `GET /api/sessions/<id>/reason/` | | `{"food_id", "reason", "source"}`: why the dish on screen suits the user, in the session's language. `source` is `llm`, or `template` when the server has no key or the LLM failed. With no dish on screen, a 409 `stale_step` |
| `GET /api/sessions/<id>/menu/?restaurant=<name>` | | `{"restaurant", "dishes"}`: the session's dishes that restaurant serves, each `{"food_id", "display_name", "meal", "price"}`, breakfast first and by name within a meal. Dishes withheld for an allergy, outside the areas or by price are not listed. An unknown restaurant has no dishes |
| `POST /api/sessions/<id>/event/` | `{"event", "restaurant"?}` | 204. Tells the server's interaction log what the user did in the app on the step on screen: `home`, `resume`, `directions` or `bookmark` (with the `restaurant`), `background`. It changes nothing in the session; an unknown event, or a restaurant the session does not serve from, is a 400. Sent by `RecommendViewModel.track` (i5-A13); an older server's 404 is ignored |

The group room requests (backend/README.md "Group rooms") go through `RoomApi` and
`RoomRepository`, on a client that hides `Authorization` and `X-Member-Token` in the debug log.
Creating or joining sends the account token when signed in and a name otherwise; creating also
sends the host's `areas`, `price_levels` and `round_seconds` (`RoomApi.ROUND_SECONDS`, matching the server's choices). Every later
request sends the member token the reply returned. `GroupViewModel` polls `GET /api/rooms/<code>/`
every second until the host has decided, and counts the seconds left down between replies. A
409 `stale_step` (the round moved on) waits for the next poll; `room_not_found` or `not_member`
on a poll takes the phone back home. No poll is sent while this phone's own
request is out, and a poll reply is dropped once a newer request has gone out, since it may
hold the room from before; of the requests, only the latest one's reply is shown (i4-A13).
A vote does not block the other taps, so "Go here" right after one still goes out.
When a poll shows that this phone's member has taken over as host, a note under the top bar says
"You're the host now" until the next request, and the host's controls appear (i5-P8).

The account requests (`backend/accounts`, see backend/README.md "Accounts") go through
`AuthApi` and `AuthRepository`, on a separate HTTP client that logs headers only, with the
token hidden, so no password reaches the debug log:

| Request | Body | Effect |
| --- | --- | --- |
| `POST /api/auth/signup/`, `POST /api/auth/login/` | `{"username", "password"}` | `{"token", "user"}`; the app keeps both |
| `POST /api/auth/google/` | `{"id_token"}` from Google's picker | `{"token", "user", "created"}` |
| `POST /api/auth/google/link/` | `{"id_token"}`, with `Authorization: Token <token>` | `{"user"}` with `google_email` |
| `GET /api/auth/me/` | `Authorization: Token <token>` | `{"user"}`; asked once at launch for a saved account |
| `POST /api/auth/logout/` | `Authorization: Token <token>` | 204; the app forgets the account even if this fails |
| `GET /api/auth/bookmarks/` | `Authorization: Token <token>` | `{"bookmarks"}`, each `{"id", "restaurant", "address", "lat", "lng", "created_at"}`; read when a result or the Bookmarks list opens. The result shows a restaurant as saved by its name; `lat` and `lng` (i5-A16) place it on its own map |
| `POST /api/auth/bookmarks/` | `{"restaurant"}`, with the token | `{"bookmark"}`, 201 or 200 if saved already |
| `DELETE /api/auth/bookmarks/<id>/` | `Authorization: Token <token>` | 204 |
| `DELETE /api/auth/bookmarks/` | `Authorization: Token <token>` | 204; every bookmark of the account, from the Developer menu |
| `GET /api/auth/history/` | `Authorization: Token <token>` | `{"history"}`, each `{"date", "meal", "food_id", "display_name", "restaurant", "created_at", "address", "lat", "lng"}`; read when the History list opens. The last three (i5-A16) give an entry's own map its address and place |
| `DELETE /api/auth/history/` | `Authorization: Token <token>` | 204; the account's whole history, from the Developer menu |

A 401 `not_authenticated`, at launch or on any account request, signs the app out. The launch
check also takes the server's view of the account, such as a Google link made on another device.
An unreachable server or any other error at launch keeps the account signed in. A signed-in
phone sends the token when it creates a solo session (`POST /api/sessions/`), so the server adds
each dish the session proposes to the account's history; the later session requests do not send it.

Every success returns the same session state:

```json
{
  "session_id": "b3e73addc47a4a54b6cb08e1d575f770",
  "engine": "decision_tree",
  "date": "2026-11-02",
  "meal": "LU",
  "language": "en",
  "candidate_count": 107,
  "max_questions": null,
  "can_undo": false,
  "step": {"type": "question", "question_count": 0, "question_id": "q:chicken",
           "text": "Do you feel like chicken?", "options": [{"id": "yes", "label": "Yes, sounds good"}]}
}
```

`engine` is the engine this session runs. `step` is the engine's step as
documented in the
[P10 engine guide](../backend/question_engines/decision_tree/README.md), with one
change: a group's `food_ids` is replaced by `members`, a list of
`{"food_id", "display_name"}`. The
[LLM engine](../backend/question_engines/llm/README.md) returns the same step
shapes; its `question_id` is `q:llm-<n>` and it never sends a `group`.
Each of a food's `offers` is `{"restaurant", "meal", "price", "lat", "lng", "address"}`;
`price` is null when the menu lists none, and `lat` or `lng` is null when the cafeteria's
location is not known (the app then leaves it off the map). `address` (i5-A16) is a restaurant's
near a station and null for a cafeteria; a group room's picks carry it too. The result sheets show it
under the restaurant's name. Every field added since keeps a default in the data models, so replies from
older servers, which lack it, still parse.

Errors are `{"error": {"code", "message"}}`:

| Status | `code` | Meaning |
| --- | --- | --- |
| 400 | `invalid_request` | Invalid request fields. A rejected start request stays on the filter so the user can change settings, including when an older server does not recognize RL. |
| 400 | `area_llm_unsupported` | For compatibility, this response to a legacy LLM request prompts the user to select Campus only. Both current styles support every area. |
| 404 | `session_not_found` | Unknown session; the app returns to the filter |
| 409 | `stale_step` | The question or guess is no longer current. The body also carries `state`, and the app redraws from it |
| 503 | `engine_unavailable` | The selected engine is unavailable (for example missing LLM configuration or invalid stored features for RL). The app stays on the filter and offers no retry |

Server behavior to know about:

- Sessions are kept in server memory. Restarting `runserver` ends them.
- There is no question limit by default: `max_questions` is `null`, the engine
  asks until it is ready to guess, and the user can tap "Just recommend
  something" at any time. `METCHU_MAX_QUESTIONS=N` makes the selected engine guess
  after N answers.
- Station areas keep only the restaurants inside those stations' circles before the
  engine starts; `candidate_count` counts what is left. If nothing is left, the
  session is `unavailable` with `empty_candidates`.
- Requests for one session run one at a time. A request repeated while an LLM
  step is still running waits for it and then gets `stale_step` with the
  current state, so a retry after a timeout never answers twice.
- `undo` has no such check: sent twice, it goes back two steps. After a failed
  Back the app's Try again therefore reads the state first, and sends `undo`
  again only if the server is still on the step the screen shows.
- `recommend-now` on a guess, or after the session has ended, changes nothing
  and returns the current state.

## Tests

| What | Command | Needs |
| --- | --- | --- |
| REST API and `serve_public` (`backend/recommend/tests`) | `python -m pytest backend/recommend` | Python only |
| Account API (`backend/accounts/tests`) | `python -m pytest backend/accounts` | Python only |
| JSON contract, repository, ViewModels (also the group room's), progress, meal and cafeteria list (`app/src/test`) | `./gradlew testDebugUnitTest` | JDK only |
| The Compose screens against a fake server (`app/src/androidTest`) | `./gradlew connectedDebugAndroidTest` | a running emulator or phone |

`app/src/sharedTest` holds what the two client suites share: a fake `ApiService`
and `resources/contract/*.json`, replies captured from the real server on the
2026-09-29 snapshot, since replaced by 2026-11-02 (the reply shape has not changed),
with `METCHU_MAX_QUESTIONS=10` (`question_llm.json` with a
scripted LLM in place of Gemini). `menu.json` was captured on 2026-11-02 (301동식당, lunch), so
it includes a set listed once at its whole price. `question.json` and `question_rl.json` were recaptured on 2026-11-18 from the `menus_v3_contract`
fixture; `recommendation.json` from a general session with two mapped sales menus of one restaurant.
The `auth_*.json` and account `error_*.json` replies were captured on 2026-11-10 from a local
server on its own SQLite database (the token is that throwaway database's); `FakeAuthApi` stands
in for the account server. `history.json` was captured
on 2026-11-25 the same way after a signed-in cafeteria lunch session on the `menus_v3_contract`
fixture that showed two dishes. `bookmark_saved.json` and `bookmarks.json` were recaptured on
2026-11-28 (i5-A4) from a local server on its own SQLite database with the `menus_v3_contract`
fixture and `import_stores --no-llm` of `backend/menus/tests/fixtures/stores_sample.json`, after
버거운버거 (a cafeteria, no address) and then 홍콩반점 낙성대점 (with its address) were bookmarked.
On 2026-11-28 (i5-A16) those two and `history.json` were recaptured the same way, the history
after a signed-in campus lunch session that rejected one guess (the same two dishes as before),
for the `lat`, `lng` and `address` the lists now carry. `address` was added by hand to every offer
and pick of the session, room and `error_stale_step.json` replies: null for the cafeterias, and
홍콩반점 낙성대점's (as `bookmarks.json` shows it) in `recommendation.json`. A replayed campus session
and decided room gave offers and picks with exactly the keys, in the order, the edited files keep.
The `room_*.json` replies and `error_room_not_found.json` were captured on 2026-11-13 from the
room views on a local SQLite with the 2026-11-02 snapshot (two members, cafeteria lunch, the
host answering three seconds in; the member token replaced by `member-token`). `room_done.json` was
recaptured on 2026-11-17 the same way with votes (the guest agreeing with the second restaurant, the
host with both) and a location on campus. `more` (i4-A13) is false in every capture: the lobby
and the questions have no result yet, and `room_done.json` is after the host's decision.
`batch` (i5-P2) is 0 in `room_done.json`, as the server sends for a room that has not asked for other
places; replaying the capture on the server after i5-P2 gave the same field at the same place. Its
picks and dishes have since changed with the engine, so the rest was kept as captured.
On 2026-11-28 (i5-A1) `distance_m` was removed from every captured offer and pick, as the
server no longer sends it. Replaying a cafeteria and a 서울대입구역 session and a decided room on
the server after i5-A1 gave offers and picks with exactly the keys the edited files keep; the
rest of each file is as captured.
On 2026-11-29 (i5-A25) `"bots": 0` was added by hand after `members` in every `room_*.json`. Replaying
a room (created, lobby, asking, decided) on the server after i5-A25 gave the same keys, with `bots` at
that place; the server sends `more` before `picks`, which the captures keep in the older order.
`FakeRoomApi` stands in for the room server; `hold()` keeps a reply back to deliver replies out
of order.
The client tests decode those files, so they are the client's
side of the REST contract. Recapture them when the server's JSON changes.

The server tests include seeded random sessions on the fixture. A failure prints
its seed; rerun that seed to reproduce it. `test_public_access.py` runs
`serve_public` against scripted stand-ins for the server and cloudflared, so it
needs neither cloudflared nor the network.

## Canonical personal menus (i4-P19)

The personal result can name a canonical type while each offer carries its actual `menu_name` and `restaurant_code`. The result sheet shows that sales name under its restaurant; price and location remain those of the offer. Both solo and group questions now use the server's shared 53-feature English/Korean wording. Group inference remains DT-only. Optional offer fields preserve older response decoding.
