# Custom Chat UI Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace llama.cpp's stock browser WebUI with a custom chat page that can switch models over HTTP (no phone needed), stores conversations server-side on the phone (same history from Mac and Android), and can summarize/export a conversation.

**Architecture:** `MobileAI-App`'s `LlamaServerService` keeps running `libllama_server.so` in single-model mode (`-m <path>`) — router mode is not available on this build (see Global Constraints). A new embedded Ktor server, running in the same app on its own port, owns conversation storage, summarize/export, and a `/models/switch` endpoint that triggers the existing kill-and-restart flow (`LlamaServerService.start` with a new model path) from an HTTP call instead of a phone tap. The custom static chat page, served by llama-server via `--path`, calls llama-server directly for `/v1/models` and `/v1/chat/completions`, and calls the new Ktor server for everything else (storage, summarize, export, switch).

**Tech Stack:** Kotlin, Ktor (`ktor-server-core`, `ktor-server-netty`, `ktor-server-content-negotiation`, `ktor-serialization-gson`, `ktor-server-cors`, all `2.3.12` — exact versions already proven in the sibling `MobileAI` app's `app/build.gradle:79-83`), Gson (`2.10.1`), plain HTML/CSS/vanilla JS (no frontend framework) for the chat page.

**Spec:** [docs/superpowers/specs/2026-12-17-custom-chat-ui-design.md](../specs/2026-12-17-custom-chat-ui-design.md)

## Global Constraints

- No changes to `libllama_server.so` or any native/C++ code. Everything is Kotlin, HTML/JS, or config.
- **Router mode is not available on this build.** Confirmed by manual runtime test: `libllama_server.so --models-preset <ini> --models-max 1` parses the preset but then fails with `"failed to initialize router models: subprocess is not enabled on this build"` — `LLAMA_SUBPROCESS` is compiled out, matching upstream's default for Android. Do not attempt `--models-dir`/`--models-preset`/`/models/load`/`/models/unload` anywhere in this plan. Single-model `-m <path>` launches (today's existing behavior) are the only supported mode.
- Must work identically from `http://127.0.0.1:8080` (on-device browser) and `http://192.168.1.116:8080`-style LAN addresses — `ServerConfig.host` already supports `0.0.0.0` binding; do not hardcode `127.0.0.1` anywhere new.
- Only one model loaded at a time (unchanged from today). Switching a model means a full process restart (kill the running `llama-server` process, launch a new one with a different `-m` path), exactly like the phone app's existing model-chip behavior — just triggered by an HTTP call instead of a Compose `onClick`.
- Conversation storage must never silently lose data: summarizing always creates a new conversation entry, never overwrites/deletes the original transcript.
- New Ktor server must bind to the same `0.0.0.0`/`127.0.0.1` configurability as `LlamaServerService` — not hardcoded to localhost-only.

## Review Focus

- **A model switch triggered via HTTP races with a switch triggered from the phone's debug screen at the same time**: both ultimately call `LlamaServerService.start(context, newConfig)`, which already handles canceling/restarting cleanly (it calls `terminateProcess()` before launching). Task 3's test must confirm calling `start` twice in quick succession doesn't leave two processes running or corrupt `ServerStateHolder`.
- **Switching models with zero conversations yet** (first-ever message, nothing to resend): auto carry-over (Task 5) must not send an empty/malformed `messages` array to the new model when there's no prior history — this is a real first-use path, not an edge case.
- **The new Ktor server's port colliding with llama-server's port (8080) or with itself across restarts**: Task 2 must pick a distinct, fixed port, and the service lifecycle (Task 2) must handle "Ktor server already running" gracefully on repeated start calls (e.g., from Android recreating the service), not crash.
- **A conversation history long enough to overflow the new model's context window on switch**: Task 5's error-surfacing path must be exercised with a real oversized payload against `/v1/chat/completions`, not assumed from reading llama-server's docs — confirm the actual HTTP status/error body shape before wiring the UI's error message to it.
- **The static chat page being served from `--path` while the Ktor storage server runs on a different port**: Task 4/5 must get CORS right (the design already requires `ktor-server-cors`) since the page's origin (`:8080`) differs from the storage API's origin (its own port) — a same-origin assumption here would silently break every storage call from the browser.
- **`/models/switch` is called for a model that is already the one currently running**: Task 3's test must confirm this is handled (either a no-op success, or a full restart anyway) rather than left undefined — a user re-selecting the same model in the picker is a realistic UI interaction, not a contrived edge case.

---

## Task 1: Confirm restart-based switching is the only viable mechanism (already done — recorded here for traceability)

This task produces no new code. It records the verification work already completed, so the plan's history is accurate for anyone reading it later.

**Files:** none

- [x] **Step 1: Router mode was smoke-tested and found infeasible**

A manual runtime test launched `libllama_server.so --models-preset <ini> --models-max 1 --host 0.0.0.0 --port 8080` via `run-as`. The server logged "starting server in router mode..." and listed the configured models, then exited with `"failed to initialize router models: subprocess is not enabled on this build"` before the HTTP server started. No code was changed on the device; this was a read-only check. See the design doc's "Verification gate" section for the full record.

- [x] **Step 2: Design and plan updated to use restart-based switching instead**

Confirmed this plan and its spec reflect `/models/switch` (new Ktor endpoint, kill-and-restart) as the chosen mechanism, not router mode's `/models/load`/`/models/unload`.

Proceed directly to Task 2.

---

## Task 2: Add Ktor to `MobileAI-App` and stand up the embedded storage server

**Files:**
- Modify: `MobileAI-App/app/build.gradle.kts` (add dependencies)
- Create: `MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/storage/ConversationStore.kt`
- Create: `MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/storage/StorageServer.kt`
- Create: `MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/storage/Conversation.kt`
- Test: `MobileAI-App/app/src/test/java/com/akshitharsola/mobileai/storage/ConversationStoreTest.kt`

**Interfaces:**
- Produces: `Conversation` data class — `data class Conversation(val id: String, val title: String, val createdAt: Long, val messages: MutableList<ConversationMessage>, val activeModel: String)` and `data class ConversationMessage(val role: String, val content: String, val model: String?)`.
- Produces: `ConversationStore` — `fun list(): List<Conversation>`, `fun get(id: String): Conversation?`, `fun create(title: String, activeModel: String): Conversation`, `fun appendMessage(id: String, message: ConversationMessage): Conversation?`, `fun delete(id: String): Boolean`. Backed by one JSON file per conversation in `context.filesDir/conversations/<id>.json` (simplest option per design doc's "left to the builder" — flat JSON files, no SQLite).
- Produces: `StorageServer.start(context: Context, port: Int = 8090)` / `StorageServer.stop()` — companion-object functions mirroring `LlamaServerService.start`/`stop`'s shape, but running Ktor's embedded Netty server in-process (not as a separate Android `Service`) on a fixed port `8090` (distinct from llama-server's `8080`). Later tasks (3) add the `/models/switch` and `/models/available` routes to this same server.

- [ ] **Step 1: Add Ktor dependencies to `MobileAI-App/app/build.gradle.kts`**

Add to the `dependencies` block (exact versions from `MobileAI/app/build.gradle:79-83`):

```kotlin
implementation("io.ktor:ktor-server-core:2.3.12")
implementation("io.ktor:ktor-server-netty:2.3.12")
implementation("io.ktor:ktor-server-content-negotiation:2.3.12")
implementation("io.ktor:ktor-serialization-gson:2.3.12")
implementation("io.ktor:ktor-server-cors:2.3.12")
implementation("com.google.code.gson:gson:2.10.1")
```

- [ ] **Step 2: Write the failing test for `ConversationStore`**

```kotlin
@Test
fun `create then get returns the same conversation`() {
    val store = ConversationStore(tempDir)
    val created = store.create(title = "Test Chat", activeModel = "model-a")
    val fetched = store.get(created.id)
    assertEquals(created.id, fetched?.id)
    assertEquals("Test Chat", fetched?.title)
    assertEquals(emptyList<ConversationMessage>(), fetched?.messages)
}

@Test
fun `appendMessage persists and returns updated conversation`() {
    val store = ConversationStore(tempDir)
    val created = store.create(title = "Test Chat", activeModel = "model-a")
    val msg = ConversationMessage(role = "user", content = "hello", model = null)
    val updated = store.appendMessage(created.id, msg)
    assertEquals(1, updated?.messages?.size)
    assertEquals("hello", store.get(created.id)?.messages?.get(0)?.content)
}

@Test
fun `list returns all created conversations`() {
    val store = ConversationStore(tempDir)
    store.create(title = "A", activeModel = "model-a")
    store.create(title = "B", activeModel = "model-b")
    assertEquals(2, store.list().size)
}

@Test
fun `delete removes the conversation`() {
    val store = ConversationStore(tempDir)
    val created = store.create(title = "Test", activeModel = "model-a")
    assertTrue(store.delete(created.id))
    assertNull(store.get(created.id))
}
```

- [ ] **Step 3: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "*.ConversationStoreTest"`
Expected: FAIL — `ConversationStore`, `Conversation`, `ConversationMessage` not defined.

- [ ] **Step 4: Implement `Conversation.kt` and `ConversationStore.kt`**

`Conversation`/`ConversationMessage` as plain Gson-serializable data classes (per Interfaces above). `ConversationStore` takes a `java.io.File` directory in its constructor, creates it if missing, and reads/writes one `<id>.json` file per conversation using Gson. `id` generated via `java.util.UUID.randomUUID().toString()`.

- [ ] **Step 5: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "*.ConversationStoreTest"`
Expected: PASS

- [ ] **Step 6: Implement `StorageServer.kt` with the conversation routes**

Embedded Ktor/Netty server with routes (JSON in/out via `ktor-serialization-gson`, CORS enabled for all origins since the chat page and this server are on different ports):
- `GET /conversations` → `conversationStore.list()`
- `GET /conversations/{id}` → `conversationStore.get(id)` or 404
- `POST /conversations` (body: `{title, activeModel}`) → `conversationStore.create(...)`
- `POST /conversations/{id}/messages` (body: `ConversationMessage`) → `conversationStore.appendMessage(...)`
- `DELETE /conversations/{id}` → `conversationStore.delete(...)`

`StorageServer.start(context, port = 8090)` builds a `ConversationStore(File(context.filesDir, "conversations"))`, starts Ktor's `embeddedServer(Netty, port = port, host = "0.0.0.0") { ... }`, stores the returned `ApplicationEngine` in a companion-object `var` so `stop()` can call `.stop(...)` on it. Guard `start()` to no-op (log + return) if already running, per Review Focus's "already running" note. (Task 3 adds the `/models/switch` and `/models/available` routes to this same Ktor application.)

- [ ] **Step 7: Manual verification — start the app, confirm the storage server responds**

Run: `adb shell curl -X POST http://127.0.0.1:8090/conversations -d '{"title":"test","activeModel":"model-a"}'`
Expected: 200 with a JSON conversation object including a generated `id`.

- [ ] **Step 8: Commit**

```bash
git add MobileAI-App/app/build.gradle.kts MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/storage/ MobileAI-App/app/src/test/java/com/akshitharsola/mobileai/storage/
git commit -m "feat: add Ktor-based conversation storage server"
```

---

## Task 3: Add `/models/switch` and `/models/available` — restart-based switching over HTTP

**Files:**
- Modify: `MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/storage/StorageServer.kt` (add two routes)
- Create: `MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/storage/ModelSwitcher.kt`
- Test: `MobileAI-App/app/src/test/java/com/akshitharsola/mobileai/storage/ModelSwitcherTest.kt`

**Interfaces:**
- Consumes: `scanInstalledModels(context: Context): List<File>` — this function already exists in `DebugServerScreen.kt:668-675` as a private top-level function; move it to a shared, non-private location (e.g. a small `ModelFiles.kt` in the `server` package, or make it internal and import it) so both `DebugServerScreen.kt` and the new `ModelSwitcher.kt` call the same implementation instead of duplicating the scan logic. `LlamaServerService.start(context: Context, config: ServerConfig)` / `.stop(context: Context)` (existing, unchanged, `LlamaServerService.kt:372-386`).
- Produces: `ModelSwitcher.switchTo(context: Context, modelName: String, host: String, port: Int = 8080): Result<Unit>` — resolves `modelName` to an installed GGUF file (matching on `file.nameWithoutExtension`), computes `devices = if (file.length() > 3_200_000_000L) "HTP0:0,HTP0:1" else "HTP0:0"` (same heuristic as `DebugServerScreen.kt:254-258`), and calls `LlamaServerService.start(context, ServerConfig(modelPath = file.absolutePath, devices = devices, host = host, port = port))`. Returns `Result.failure` if no installed model matches `modelName`.
- Produces: `ModelSwitcher.listAvailable(context: Context): List<String>` — returns the `nameWithoutExtension` of every file `scanInstalledModels` finds, for the new `GET /models/available` route.

- [ ] **Step 1: Make `scanInstalledModels` shared/reusable**

Move `scanInstalledModels(context: Context): List<File>` out of `DebugServerScreen.kt`'s private scope into a small shared file, e.g. `MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/server/ModelFiles.kt`, as a top-level `internal fun`. Update `DebugServerScreen.kt` to import it instead of defining its own copy. No behavior change — same internal-storage + external-storage scan, same `.gguf` filter, same size-descending sort.

- [ ] **Step 2: Write the failing test for `ModelSwitcher.listAvailable`**

```kotlin
@Test
fun `listAvailable returns names without gguf extension`() {
    // place two fake .gguf files in a fake context.filesDir/models
    val names = ModelSwitcher.listAvailable(fakeContext)
    assertTrue(names.contains("model-a"))
    assertTrue(names.contains("model-b"))
    assertFalse(names.any { it.endsWith(".gguf") })
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*.ModelSwitcherTest"`
Expected: FAIL — `ModelSwitcher` not defined.

- [ ] **Step 4: Write the failing test for `ModelSwitcher.switchTo`'s device heuristic and not-found case**

```kotlin
@Test
fun `switchTo picks dual HTP session for large model file`() {
    // fake a >3.2GB file named "big-model.gguf" in the fake models dir
    val config = ModelSwitcher.resolveConfig(fakeContext, "big-model", host = "0.0.0.0", port = 8080)
    assertEquals("HTP0:0,HTP0:1", config?.devices)
}

@Test
fun `switchTo picks single HTP session for small model file`() {
    // fake a <3.2GB file named "small-model.gguf"
    val config = ModelSwitcher.resolveConfig(fakeContext, "small-model", host = "0.0.0.0", port = 8080)
    assertEquals("HTP0:0", config?.devices)
}

@Test
fun `switchTo fails when model name is not installed`() = runBlocking {
    val result = ModelSwitcher.switchTo(fakeContext, "nonexistent-model", host = "0.0.0.0", port = 8080)
    assertTrue(result.isFailure)
}
```

(`resolveConfig` is a small internal helper that builds the `ServerConfig` without actually calling `LlamaServerService.start` — split out so the device-heuristic logic is unit-testable without an Android `Service`/`Context` dependency on the start call itself.)

- [ ] **Step 5: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "*.ModelSwitcherTest"`
Expected: FAIL

- [ ] **Step 6: Implement `ModelSwitcher.kt`**

`listAvailable` and `resolveConfig` as described in Interfaces/Steps above. `switchTo` calls `resolveConfig`; on `null` (no match) returns `Result.failure(IllegalArgumentException("model not found: $modelName"))`; otherwise calls `LlamaServerService.start(context, config)` and returns `Result.success(Unit)` (the restart itself is fire-and-forget from this function's perspective — Task 5's UI polls `/health` separately to know when it's back up, per the design doc).

- [ ] **Step 7: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "*.ModelSwitcherTest"`
Expected: PASS

- [ ] **Step 8: Add `POST /models/switch` and `GET /models/available` routes to `StorageServer.kt`**

- `GET /models/available` → `ModelSwitcher.listAvailable(context)` as a JSON array of strings.
- `POST /models/switch` (body: `{"model": "<name>"}`) → calls `ModelSwitcher.switchTo(context, name, host = <same host StorageServer itself bound to>, port = 8080)`; responds `{"success": true}` on `Result.success`, or a 400 with `{"error": "<message>"}` on `Result.failure` (covers the Review Focus "model not found" and "already running" cases — re-selecting the currently-running model is simply allowed to restart it again, since `LlamaServerService.start` already handles being called while already running by canceling and relaunching).

- [ ] **Step 9: Manual verification**

With the app running and a model loaded, `curl -X POST http://127.0.0.1:8090/models/switch -d '{"model":"<other-installed-model-name>"}'`, then poll `curl http://127.0.0.1:8080/health` until it returns 200 again, confirming the new model is the one that responds (check via a `/v1/chat/completions` test prompt).

- [ ] **Step 10: Commit**

```bash
git add MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/storage/ MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/server/ModelFiles.kt MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/ui/DebugServerScreen.kt MobileAI-App/app/src/test/java/com/akshitharsola/mobileai/storage/
git commit -m "feat: expose model switching over HTTP via restart"
```

---

## Task 4: Start the storage server alongside `LlamaServerService` from the debug screen

**Files:**
- Modify: `MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/ui/DebugServerScreen.kt`

**Interfaces:**
- Consumes: `StorageServer.start(context)` / `StorageServer.stop()` (Task 2).

- [ ] **Step 1: Start `StorageServer` when the llama-server is started**

In the "Start Llama Server" button's `onClick` block (`DebugServerScreen.kt:381-400`), after calling `LlamaServerService.start(context, config)`, also call `StorageServer.start(context)`.

- [ ] **Step 2: Stop `StorageServer` when the llama-server is stopped**

In the same block's `else` branch (`LlamaServerService.stop(context)` call), also call `StorageServer.stop()`.

- [ ] **Step 3: Leave the existing one-tap model-chip restart behavior unchanged**

Per the design doc's Non-goals, the phone app's existing switch behavior (`FilterChip` `onClick`, lines 253-279) is left exactly as-is — it already calls `LlamaServerService.start` directly, same as the new `/models/switch` endpoint does, so no change is needed there.

- [ ] **Step 4: Manual verification**

Build and install the app, tap "Start Llama Server," confirm via `adb logcat` or `curl` that both `http://127.0.0.1:8080/health` (llama-server) and `http://127.0.0.1:8090/conversations` (storage server) respond.

- [ ] **Step 5: Commit**

```bash
git add MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/ui/DebugServerScreen.kt
git commit -m "feat: start the storage server alongside llama-server from the debug screen"
```

---

## Task 5: Build the custom chat page — model list, switch, and auto carry-over

**Files:**
- Create: `MobileAI-App/app/src/main/assets/webui/index.html`
- Create: `MobileAI-App/app/src/main/assets/webui/chat.js`
- Create: `MobileAI-App/app/src/main/assets/webui/style.css`
- Modify: `MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/server/LlamaServerService.kt` (add `--path` flag, extract assets to a real directory first since `--path` needs a filesystem path, not an APK asset path)

**Interfaces:**
- Consumes: `GET /v1/models`, `POST /v1/chat/completions`, `GET /health` (llama-server, port 8080); `GET /models/available`, `POST /models/switch`, `GET/POST /conversations`, `POST /conversations/{id}/messages` (Task 2/3's `StorageServer`, port 8090).
- Produces: a working chat page reachable at `http://<host>:8080/`.

- [ ] **Step 1: Extract `webui/` assets to app-private storage and pass `--path` to the server launch**

In `LlamaServerService.kt`'s `startServer()`, before building `cmd`, copy `assets/webui/*` to `File(filesDir, "webui")` if not already present (one-time copy, or on every start — simplest is copy-if-missing, checking `index.html` exists). Add to the `cmd` list: `add("--path"); add(File(filesDir, "webui").absolutePath)`.

- [ ] **Step 2: Build `index.html` — static shell with a model picker, conversation list, and chat area**

Plain HTML. Key elements (ids referenced by `chat.js`): `#model-picker` (a `<select>` populated from `/models/available`), `#conversation-list` (populated from `/conversations`), `#new-conversation-btn`, `#chat-messages` (message list), `#chat-input` + `#send-btn`, `#summarize-btn`, `#export-btn`.

- [ ] **Step 3: Write `chat.js` — model list + switch logic**

On page load: `fetch('/v1/models')` (same origin as the page, llama-server's own endpoint) to show the currently-loaded model's name; separately, `fetch` the storage server's `/models/available` (absolute URL, see Step 4) to populate `#model-picker` with every installed model, marking the currently-running one as selected.

On model-picker change: `fetch('http://<host>:8090/models/switch', {method:'POST', body: JSON.stringify({model: newName})})`, then poll `fetch('/v1/health')`-equivalent (llama-server's `GET /health`, same origin as the page) every ~1s until it returns 200, showing a loading state during the restart (per spec: "similar amount of time to today's phone-triggered switch").

- [ ] **Step 4: Write `chat.js` — conversation storage integration (cross-origin to port 8090)**

All calls to the storage server use an absolute URL built from `location.hostname` and port `8090` (e.g. `` `http://${location.hostname}:8090/conversations` ``) — **not** a relative path, since the page is served from port 8080 but storage lives on 8090 (Review Focus item on CORS/cross-port).

On `#new-conversation-btn` click: `POST http://<host>:8090/conversations` with `{title, activeModel: currentModel}`, add to `#conversation-list`, clear `#chat-messages`.

On selecting a conversation from `#conversation-list`: `GET http://<host>:8090/conversations/{id}`, render its `messages` into `#chat-messages`.

- [ ] **Step 5: Write `chat.js` — send message with auto carry-over**

On `#send-btn` click (or Enter): append the user's message to the active conversation via `POST http://<host>:8090/conversations/{id}/messages`, then build the full `messages` array for `/v1/chat/completions` from the conversation's **entire stored history** (not just the new message) — this is the auto-carry-over mechanism: every send already resends full history, so switching models mid-conversation needs no special-case code beyond what regular sending already does. Handle the empty-history case explicitly: if the conversation has zero prior messages (Review Focus item), send a `messages` array containing only the new user message, not an empty array.

POST to `http://<host>:8080/v1/chat/completions` (same origin as the page — no absolute URL needed here) with `{model: currentModel, messages: fullHistory, stream: false}`. On success, append the assistant's reply to the conversation via the storage server, tagged with `model: currentModel`.

- [ ] **Step 6: Handle context-window overflow errors from `/v1/chat/completions`**

Wrap the fetch in Step 5 so that a non-200 response is parsed for its error body and shown to the user as: "Conversation too long for this model's context window — try Summarize first" when the error text matches an overflow condition (confirm the exact error substring by manually sending an oversized prompt during Step 8's verification — llama-server errors often mention "context" or "n_ctx" explicitly; otherwise show the raw error message).

- [ ] **Step 7: Style with `style.css` — plain, clean chat layout**

No specific design system mandated by the spec; a simple flexbox layout (sidebar for conversation list + model picker, main area for messages + input) is sufficient.

- [ ] **Step 8: Manual verification**

Install the app, start the server (Task 4), open `http://<phone-ip>:8080/` from the Mac browser: create a conversation, send a message, switch models via the picker (confirm the loading state shows during the restart and clears once `/health` is back), send another message, confirm the second model's reply appears and the conversation history (both messages) is visible. Open the same URL from the Android browser and confirm the same conversation list appears (proves server-side storage, not browser-local). Also send an oversized prompt here to confirm Step 6's error message and capture the real error string.

- [ ] **Step 9: Commit**

```bash
git add MobileAI-App/app/src/main/assets/webui/ MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/server/LlamaServerService.kt
git commit -m "feat: add custom chat UI with HTTP model switching and server-side history"
```

---

## Task 6: Summarize and export buttons

**Files:**
- Modify: `MobileAI-App/app/src/main/assets/webui/chat.js`

**Interfaces:**
- Consumes: `/v1/chat/completions` (llama-server), `POST /conversations` + `POST /conversations/{id}/messages` (storage server, to create the new summary conversation).

- [ ] **Step 1: Implement `#summarize-btn` click handler in `chat.js`**

Build a `messages` array: the full current conversation history plus a final `{role: "user", content: "Summarize this conversation concisely so it can be used as context for a different AI model."}` instruction. POST to `/v1/chat/completions` against the **currently loaded** model (per design: summarization happens before switching, using whichever model is active). On success, create a **new** conversation via `POST http://<host>:8090/conversations` with title `"Summary of <original title>"`, and append a single message containing the summary text (role `assistant`, `model` tagged as the summarizing model) — never overwrite or delete the original conversation (Anti-goal, Review Focus-adjacent).

- [ ] **Step 2: Implement `#export-btn` click handler in `chat.js`**

`GET http://<host>:8090/conversations/{id}` for the active conversation, then client-side build a downloadable file: `const blob = new Blob([JSON.stringify(conversation, null, 2)], {type: 'application/json'})`, create an `<a>` with `URL.createObjectURL(blob)` and `download="<title>.json"`, trigger a click, revoke the URL. No new server route needed.

- [ ] **Step 3: Manual verification**

In the browser chat page: have a short conversation, click Summarize, confirm a new conversation appears in the list containing just the summary. Click Export on any conversation, confirm a `.json` file downloads containing the full message history.

- [ ] **Step 4: Commit**

```bash
git add MobileAI-App/app/src/main/assets/webui/chat.js
git commit -m "feat: add conversation summarize and export"
```

---

## Task 7: End-to-end verification against the Review Focus list

**Files:** none (verification only, using the app and page built in Tasks 1–6)

- [ ] **Step 1: Verify concurrent switch calls don't corrupt server state**

Trigger a model switch from the browser's picker, and immediately tap a different model chip on the phone's debug screen. Confirm `ServerStateHolder` ends up in a consistent state (one model running, matching whichever `start` call landed last) and no crash occurs.

- [ ] **Step 2: Verify first-message-ever carry-over doesn't break**

Create a brand-new conversation, send the very first message with no prior history, confirm it sends successfully (Task 5 Step 5's empty-history handling).

- [ ] **Step 3: Verify the storage server port doesn't collide and survives a restart**

Stop and restart the llama-server from the debug screen twice in a row; confirm the storage server (port 8090) does not throw a "port already in use" crash (Task 2 Step 6's already-running guard), since `LlamaServerService` restarting does not restart `StorageServer`.

- [ ] **Step 4: Verify context-overflow behavior with a real oversized conversation**

Manually send enough back-and-forth messages (or paste a long single message) to exceed the smaller model's context window; confirm the UI shows the overflow message from Task 5 Step 6 rather than hanging or showing a raw stack trace.

- [ ] **Step 5: Verify CORS works end-to-end from a real LAN client**

From the Mac browser at `http://192.168.1.116:8080/`, confirm all storage-server calls (port 8090) succeed without CORS errors in the browser console.

- [ ] **Step 6: Verify re-selecting the already-running model in the picker doesn't error or hang**

Select the model that's already loaded from `#model-picker`. Confirm `/models/switch` either no-ops cleanly or restarts without error (Review Focus item, Task 3 Step 8's handling).

- [ ] **Step 7: Record final verification outcome and commit any fixes found**

If any step in this task surfaces a bug, fix it in the relevant task's files and commit with a `fix:` message describing the specific failure found.
