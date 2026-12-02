<h1 align="center">Matchday Companion</h1>

<p align="center">
  <b>Everything a football fan needs before, during and after the match, in their own language.</b><br>
  AI match previews and recaps, a football explainer, trivia duels, a fan journal and watch parties.
</p>

<p align="center">
  <img alt="Kotlin Multiplatform" src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Compose Multiplatform" src="https://img.shields.io/badge/Compose-Multiplatform-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Platforms" src="https://img.shields.io/badge/Platforms-Android%20%7C%20iOS%20%7C%20Desktop-1F7A4D">
  <img alt="Languages" src="https://img.shields.io/badge/AI%20languages-EN%20%7C%20DE%20%7C%20ES%20%7C%20FR-F2C230">
</p>

> Built for the **KotlinConf 2027 Kotlin Multiplatform Contest**.

---

## Demo


https://github.com/user-attachments/assets/f9dc1d99-d799-4e7a-8cb3-a5d88ab16d89



<!--
HOW TO ADD YOUR VIDEO (then delete this comment and the placeholder block below):

Option A - plays directly on GitHub (recommended):
  1. Open this README on github.com and click the pencil (Edit) icon.
  2. Drag your .mp4 file into the editor where you want it (max 100 MB).
  3. GitHub uploads it and inserts a link that renders as a video player.

Option B - YouTube:
  Replace the placeholder with:  [![Watch the demo](https://img.youtube.com/vi/YOUR_VIDEO_ID/maxresdefault.jpg)](https://youtu.be/YOUR_VIDEO_ID)
-->

> **Demo video goes here.**
> Replace this block with your video (see the comment above in the README source).

### Screenshots

<!-- Put images in docs/screenshots/ and uncomment, e.g.:
| Fixtures | Match + Pocket Pundit | Trivia Duel | Watch Party |
|---|---|---|---|
| <img src="docs/screenshots/matches.png" width="200"> | <img src="docs/screenshots/pundit.png" width="200"> | <img src="docs/screenshots/trivia.png" width="200"> | <img src="docs/screenshots/party.png" width="200"> |
-->

*(Screenshots coming soon.)*

---

## Features

| Feature | What it does |
|---|---|
| **Pocket Pundit** (hero) | An AI preview (before the match) or recap (after) in the voice you pick: hype commentator, tactical analyst, casual friend or kid-friendly. Choose the language, then copy the result. |
| **Football Explainer** | Type or tap a term (offside, xG, VAR...) and get a plain explanation under 120 words, with a "Simpler" button. |
| **Trivia Duel** | The AI writes 10 multiple-choice questions on any team, era or tournament. Two players share one device and take turns, with a 15 second timer, explanations, a score screen and a rematch. |
| **Fan Journal** | Save matches with a rating and a note, stored offline on your device. A season recap (from 3+ entries) is written by the AI. |
| **Watch Party Planner** | Create a party for a match, share a 5-character code, friends join from another device, vote on place or time, follow a live countdown to kickoff and get an AI-written invite. |

The app also shows real fixtures and scores grouped by day, with kickoff times in your own time zone.

**AI output is available in English, German, Spanish and French.** Every AI result carries an "AI-generated" label, and prompts only receive structured match facts with the instruction not to guess missing ones.

## Architecture

```mermaid
flowchart LR
    A[Android / iOS / Desktop<br/>Compose Multiplatform] -->|HTTPS JSON| B[Ktor backend]
    B --> C[football-data.org<br/>fixtures and scores]
    B --> D[Google Gemini<br/>all AI features]
    B --> E[(Parties:<br/>memory or PostgreSQL)]
    A --> F[(On-device journal<br/>Multiplatform Settings)]
```

- **One shared Kotlin codebase** for the UI and logic (`composeApp/commonMain`), with tiny platform-specific parts (HTTP engine, base URL).
- **The apps never see an API key.** They only call the Ktor backend, which holds the keys.
- **Backend:** 60 second fixtures cache, per-device rate limit (30 AI requests per hour), input length caps, trivia JSON validation with one retry, and party cleanup 48 hours after kickoff.
- **Stack:** Compose Multiplatform (Material 3), Ktor client and server, kotlinx.serialization, kotlinx-datetime, Koin, ViewModel + StateFlow, Multiplatform Settings.

```
matchday/
├── composeApp/   shared UI and logic (commonMain, androidMain, desktopMain, iosMain)
├── server/       Ktor backend: /matches, /ai/*, /parties
├── iosApp/       SwiftUI shell for iOS
└── docs/         screenshots
```

---

## Getting started

The app uses the shared hosted backend by default. You do **not** need to create a `.env` file, provide API keys, or start a backend to try it. The hosted service is subject to availability and usage limits.

### Requirements
- **JDK 17 or newer** (a full JDK, not just a JRE). Android Studio bundles one.
- For Android: Android Studio with an emulator or a phone with USB debugging.
- For iOS: a Mac with Xcode.
- The Gradle wrapper is included, so you don't need to install Gradle.

### Run the app with the hosted backend

| Target | Command / steps |
|---|---|
| **Desktop** (easiest) | `./gradlew :composeApp:run` |
| **Android** | Open the folder in Android Studio, choose the `composeApp` configuration, and run it on an emulator or device. |
| **iOS** (Mac only) | Follow [`iosApp/README.md`](iosApp/README.md). |

### Optional: run your own backend locally

For backend development or to use your own API accounts, set `USE_HOSTED = false` in `composeApp/src/commonMain/kotlin/com/matchday/data/Api.kt`.

1. Get a `GEMINI_API_KEY` from [Google AI Studio](https://aistudio.google.com). A `FOOTBALL_DATA_KEY` from [football-data.org](https://www.football-data.org) is optional; without it, the backend uses sample fixtures.
2. Create a `.env` file in the project root with your keys:
   ```env
   GEMINI_API_KEY=your_gemini_key
   GEMINI_MODEL=your_available_model
   FOOTBALL_DATA_KEY=your_football_data_key
   ```
   `.env` is ignored by Git. Never commit or share it. Check Google AI Studio for a currently available model name.
3. Start the backend:
   ```bash
   ./gradlew :server:run          # Windows: gradlew.bat :server:run
   ```
   It loads non-empty values from `.env` and serves on `http://localhost:8080` (open it in a browser to see `Matchday backend OK`).
4. Run the app using the commands above. For Android, the emulator uses `10.0.2.2:8080`; on a real phone, set the backend address to your computer's local IP in `composeApp/src/androidMain/kotlin/com/matchday/Platform.android.kt`. The iOS simulator uses `localhost:8080`.

### 5. Try the key features
1. **Matches** tab: open a match and generate a preview or recap with Pocket Pundit. Try different voices and languages.
2. **Play** tab: ask the Explainer about "offside", then tap Simpler. Switch to Trivia Duel and start a round.
3. **Journal** tab: add three entries (or open a finished match and tap "Add to journal"), then write a season recap.
4. **Parties** tab: create a party, then join it with the code from a second window or device and vote.

### Optional: PostgreSQL for parties
By default, party data lives in the server's memory and is lost on restart. To persist it, set these in `.env`:
```env
DATABASE_URL=jdbc:postgresql://localhost:5432/matchday
DB_USER=your_user
DB_PASSWORD=your_password
```
The tables are created automatically.

## Tests
```bash
./gradlew :composeApp:desktopTest
```
Runs the API client tests with Ktor's MockEngine.

## Troubleshooting
- **"Toolchain ... does not provide the required capabilities: JAVA_COMPILER"** - install a full JDK (on Ubuntu: `sudo apt install openjdk-21-jdk`).
- **The app can't load matches or AI features** - the shared hosted backend may be unavailable or at its usage limit. If running your own backend, make sure it is running and check your `.env` values.
- **Your local backend shows only sample matches** - add a valid `FOOTBALL_DATA_KEY`. The free plan covers a limited set of competitions and only basic data: scores and fixtures, no lineups.

## Known limitations
- Journal photos are not implemented, and the journal stores entries as JSON in Multiplatform Settings rather than SQLDelight.
- Trivia Duel is single-device (no online rooms). Watch Party uses polling every 3 seconds rather than WebSockets.
- There is no Settings screen: voice and language are chosen per request. The interface text is English.
- Team crests are generated placeholders, and the free football data has no lineups or scorers.
- AI answers can be wrong. Results are labelled, trivia explains each answer, and questions can be reported (reports are not stored yet).
- The iOS project needs a one-time Xcode setup on a Mac.

## Acknowledgements
Fixtures and scores from [football-data.org](https://www.football-data.org). AI features powered by Google Gemini.
