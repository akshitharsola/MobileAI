# Custom Chat UI — Design

## Intent and why

Today, chatting with the Hexagon NPU llama-server happens through llama.cpp's
built-in browser WebUI (`http://<phone-ip>:8080/`). It works, but:

1. **Model switching is phone-only.** The only way to switch models is the
   native Android app's debug screen. The browser (Mac or Android) has no
   way to trigger a switch, even though it's the primary place conversations
   actually happen.
2. **No server-side history.** Each browser tab keeps its own conversation
   in local storage. Starting a chat on the Mac and continuing on the phone
   (or vice versa) means two separate, disconnected histories.
3. **No export/summarize.** There's no way to compress or hand off a long
   conversation when switching to a different model, beyond resending the
   full raw transcript (which the new model must fully reprocess).

The user tested all three installed models and confirmed inference itself
works flawlessly on-device. This project does not touch the inference
engine — it replaces the chat UI layer on top of it.

## Goals

- Switch the active model from the browser (Mac or Android), without
  touching the phone.
- Preserve conversation context automatically when switching models
  (auto carry-over: full history resent to the new model).
- Store conversation history server-side (on the phone), so any device
  that opens the chat page sees the same conversation list — not
  per-browser local storage.
- Keep it simple: a plain web chat page good enough to replace daily use
  of llama.cpp's stock WebUI for this project.

## Non-goals

- Rebuilding the native Android app's debug screen (`DebugServerScreen`).
  It stays exactly as-is: starting/stopping the server, picking NPU
  sessions, picking the model file to boot with.
- Multi-model simultaneous residency (`--models-max > 1`). This project
  keeps one model loaded at a time, matching what the user has already
  verified works reliably. Can be revisited later once per-model memory
  use is profiled.
- Authentication / multi-user accounts. This is a single-user LAN tool.
- Editing or deleting messages, branching conversations, or other
  advanced chat-app features beyond what's described below.

## Anti-goals

- Don't require recompiling or patching the native llama.cpp/Hexagon
  engine. All new logic must be addable/iterable without touching the
  C++ build.
- Don't silently lose any existing conversation when a model switch or
  summarize action is taken — the full transcript must remain
  recoverable even after summarizing.

## Constraints

- The engine binary (`libllama_server.so`) and its Hexagon/HTP build are
  out of scope to modify. Anything new must work with the existing
  llama-server HTTP API as-is.
- Must work from both `http://127.0.0.1:8080` (on-device Android browser)
  and `http://192.168.1.116:8080` (Mac over LAN) — i.e., whatever serves
  the UI must bind to `0.0.0.0`, which `ServerConfig.host` already
  supports today.
- Only one model loaded at a time (see Non-goals) — switching means a
  full `llama-server` process restart with a new model path. This is
  slower than an in-process swap (the new process must reload the
  model and reinitialize the Hexagon/HTP session from scratch, same
  cost as today's phone-triggered restart), but it is triggered over
  HTTP from the browser instead of requiring the phone's own screen.
- **Router mode is not available on this build.** llama.cpp's server
  router mode (`--models-dir`/`--models-preset`, live `/models/load`
  switching) requires `LLAMA_SUBPROCESS` at compile time. Upstream sets
  this `OFF` by default on Android (`CMakeLists.txt`: "subprocess
  spawning isn't a supported/sandbox-friendly operation on mobile
  OSes"), and this project's Hexagon build follows that default. This
  was confirmed by a runtime smoke test: router mode parses its model
  preset correctly but then fails with `"failed to initialize router
  models: subprocess is not enabled on this build"` before the HTTP
  server ever starts. Rebuilding with `LLAMA_SUBPROCESS=ON` would mean
  fighting upstream's own stated platform guidance on a sandboxed OS,
  so this project does not pursue that — see Anti-goals.

## Approaches considered

- **A — Static UI + Android-hosted API, restart-based switch (chosen).**
  Custom HTML/JS/CSS chat page served via llama-server's existing
  `--path` flag. It calls llama-server directly for chat/completions,
  and calls a small new HTTP endpoint added to `MobileAI-App` itself
  (the active app this project builds on) for conversation storage,
  summarization, and model switching. Switching is implemented as the
  new endpoint calling the same `LlamaServerService.start(context,
  newConfig)` kill-and-restart flow the phone's own debug screen
  already uses — just triggered over HTTP instead of a phone tap. No
  llama.cpp source changes; all new logic lives in Kotlin, in
  `MobileAI-App`.
- **A' — Router mode live switching (rejected, infeasible).** The
  original intent: expose llama-server's native `/models/load` /
  `/models/unload` router-mode endpoints for a live, in-process model
  swap instead of a full restart. Ruled out — not a design tradeoff but
  a hard platform constraint: router mode requires `LLAMA_SUBPROCESS`,
  which upstream disables by default on Android, and this build follows
  that default (see Constraints). Revisit only if the engine is ever
  rebuilt with that flag forced on — not planned.
- **B — Logic inside llama-server's router (rejected).** Would require
  patching and recompiling the native Hexagon build for every iteration
  on storage/summarize features — by far the slowest loop, and risks
  the engine stability just confirmed working on three models.
- **C — Separate standalone server process (rejected).** A second
  server/process/port purely for storage adds operational complexity
  with no benefit over extending the app's existing in-process HTTP
  server pattern (the same kind of embedded server the older, separate
  `MobileAI` app used for its own API server — not shared code, just
  the same proven pattern, reimplemented inside `MobileAI-App`).

**Storage server implementation**: Ktor, embedded inside `MobileAI-App`.
`MobileAI-App` currently has no embedded HTTP framework of its own (only
the old, separate `MobileAI` app used Ktor). This project adds the Ktor
dependency to `MobileAI-App` fresh — chosen over a lighter-weight option
(e.g. NanoHTTPD) because Ktor is mature, well-documented, and already
proven in this codebase's history for exactly this kind of job.

## Verification gate (completed — router mode ruled out)

A manual runtime smoke test was run before building the browser UI:
launch `libllama_server.so` with `--models-preset <ini> --models-max 1`
(router mode) instead of `-m <path>`. Result: the server parsed the
preset and listed both models, then exited with `"failed to initialize
router models: subprocess is not enabled on this build"` before the
HTTP server ever started — confirming `LLAMA_SUBPROCESS` is compiled
out (see Constraints). No code was changed on the device; this was a
read-only check of the existing binary.

This ruled out approach A' and confirmed approach A (restart-based
switch, chosen above) as the actual path forward.

## How it works (chosen design)

### 1. Model switching, exposed over HTTP (restart-based)

- A new endpoint on the Ktor storage server (section 2),
  `POST /models/switch` with body `{"model": "<name>"}`, resolves
  `<name>` to one of the installed GGUF files (same file-scan logic
  `DebugServerScreen.kt` already uses: `scanInstalledModels`), computes
  the same size-based device heuristic already in place (single HTP
  session vs. dual, based on file size), and calls
  `LlamaServerService.start(context, ServerConfig(modelPath = ...,
  devices = ..., host = ..., port = 8080))` — the exact kill-and-restart
  flow the phone's debug screen's model chips already trigger
  (`DebugServerScreen.kt:259-279`), just invoked from Kotlin code that
  an HTTP request reaches instead of a Compose `onClick`.
- The custom UI calls:
  - `GET /v1/models` (llama-server's existing single-model endpoint,
    already wired in `LlamaApiClient.listModels`) to show the currently
    loaded model's name once the server is up.
  - A new `GET /models/available` on the storage server (not
    llama-server) to list the installed GGUF files the UI can switch
    to — needed because single-model llama-server only ever knows about
    the one model it was launched with, not the full installed set.
  - `POST /models/switch` (storage server) to trigger the restart.
    The UI polls `GET /health` against llama-server (same endpoint
    `LlamaApiClient.checkHealth` already calls) until it returns 200
    again, showing a loading state in the meantime — restart takes a
    similar amount of time to today's phone-triggered switch (model
    load + Hexagon/HTP session init from scratch).
- The native app's existing one-tap switch (the debug screen's model
  chips) is left exactly as-is (Non-goals) — both it and the new
  `/models/switch` endpoint end up calling the same
  `LlamaServerService.start`, so they can't meaningfully race in a way
  that corrupts state (whichever call lands last wins, same as two taps
  on the phone itself would behave). No new coordination logic needed.

### 2. Server-side conversation storage

- A new small set of endpoints added to `MobileAI-App` (alongside the
  existing `LlamaServerService`/`LlamaApiClient` code), hosted via an
  embedded Ktor server running in-process in the same app.
- Stores conversations as simple JSON files (or a tiny SQLite table) in
  app-private storage: `{ id, title, created_at, messages: [...],
  active_model }`.
- Endpoints: list conversations, get one, append a message, create new,
  delete. The custom chat UI calls these instead of browser
  localStorage, so Mac and Android browsers both see the same list.

### 3. Auto carry-over on model switch

- When the user picks a different model mid-conversation, the UI:
  1. Calls `POST /models/switch` for the new model and waits for
     `/health` to report the server back up (section 1).
  2. Resends the full stored message history as the first
     `/v1/chat/completions` call to the new model (standard
     OpenAI-style multi-turn request) — no special handling needed
     beyond what any multi-turn client already does.
  3. Appends the new model's reply to the same stored conversation,
     tagging which messages came from which model (for display only).
- **Context-window overflow**: if the resent history is too large for
  the new model's context window, `/v1/chat/completions` will return an
  error (llama-server already reports this rather than silently
  truncating). The UI surfaces that error plainly — e.g. "Conversation
  too long for this model's context window — try Summarize first" —
  and offers the Summarize button (section 4) as the recovery path, not
  as an automatic fallback. Builder's call whether to also show the
  new model's context size next to it in the model picker, so this is
  visible before the user even tries to switch.

### 4. Export / summarize button

- "Summarize" button: sends the current transcript to the *currently
  loaded* model with an instruction to produce a compact summary;
  stores that summary as a new, separate conversation entry the user
  can hand to a different model instead of the full transcript (saves
  context-window tokens on long chats).
- "Export" button: downloads the raw conversation as a `.json` or
  `.md` file from the browser — plain client-side export of what the
  storage endpoint returns, no new server logic needed beyond the
  existing "get one conversation" endpoint.

## What's left to the builder

- Exact storage format (flat JSON files vs. SQLite) — either is fine;
  pick whichever is less code given existing app dependencies.
- Visual design of the chat page (not specified here) — should look
  like a normal, clean chat UI; no specific theme mandated.
- Exact wording/UX of the summarize flow (e.g., confirm before
  replacing active conversation, or always create a new one — the
  design above assumes always-new, to satisfy the anti-goal of never
  silently losing the original transcript).
- Whether `/models/switch`'s restart needs any additional
  `ServerConfig` default tuning (e.g., per-model `ctxSize`) beyond the
  existing size-based `devices` heuristic already wired for the
  single-model path today.
- Exact polling interval/timeout for waiting on `/health` after a
  restart — reuse `LlamaServerService`'s existing
  `HEALTH_POLL_INTERVAL_MS`/`HEALTH_TIMEOUT_MS` constants as a
  reasonable default.
