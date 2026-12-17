# Graph Report - MobileAI  (2026-12-17)

## Corpus Check
- 64 files · ~42,439 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 36 file(s) not represented in the graph (top: .xml 17, (none) 6, .properties 4)
- WARNING: 36 of 107 files seen (34%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 823 nodes · 1507 edges · 43 communities (20 shown, 23 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 100 edges (avg confidence: 0.9)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ba454b9d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ForegroundInferenceService
- ChatState
- LlamaServerService.kt
- LlamaServerService
- mlc/mobileai/MainActivity.kt
- ModelState
- MobileAI Android App (Distributed Edge AI Inference Node)
- ForegroundInferenceService
- Localis UI Stability Implementation Plan
- SystemMonitor.kt
- ChatView.kt
- SplashScreen.kt
- AppViewModel.kt
- StorageServer.kt
- Performance fix task checklist
- ModelInitState
- ModelSwitcherTest.kt
- ModelChatState
- chat.js
- DebugServerScreen
- BootReceiver.kt
- ClipboardActionReceiver.kt
- ShutdownReceiver.kt
- ConversationStore
- Missing Predictive Back Support
- Hidden API Denials (updateDisplayListIfDirty)
- NavView
- HomeScreen
- AppViewModel
- ApiCardState

## God Nodes (most connected - your core abstractions)
1. `ForegroundInferenceService` - 31 edges
2. `LlamaServerService` - 30 edges
3. `AppViewModel` - 25 edges
4. `ChatState` - 24 edges
5. `DebugServerScreen()` - 18 edges
6. `MainActivity` - 18 edges
7. `ConversationStore` - 16 edges
8. `ServerConfig` - 14 edges
9. `StartView()` - 14 edges
10. `MobileAI Android App (Distributed Edge AI Inference Node)` - 14 edges

## Surprising Connections (you probably didn't know these)
- `Global Constraints` --references--> `LlamaServerService`  [INFERRED]
  docs/superpowers/plans/2026-12-17-custom-chat-ui.md → MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/server/LlamaServerService.kt
- `1. Model switching, exposed over HTTP (restart-based)` --references--> `scanInstalledModels()`  [INFERRED]
  docs/superpowers/specs/2026-12-17-custom-chat-ui-design.md → MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/server/ModelFiles.kt
- `Task 3: Add `/models/switch` and `/models/available` — restart-based switching over HTTP` --references--> `ServerConfig`  [INFERRED]
  docs/superpowers/plans/2026-12-17-custom-chat-ui.md → MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/server/ServerConfig.kt
- `llama.cpp upstream (commit 9aeaa889c)` --semantically_similar_to--> `llama.cpp runtime`  [INFERRED] [semantically similar]
  engine/README.md → distributed_mobile_llm_architecture_plan.md
- `2. Server-side conversation storage` --references--> `LlamaApiClient`  [INFERRED]
  docs/superpowers/specs/2026-12-17-custom-chat-ui-design.md → MobileAI-App/app/src/main/java/com/akshitharsola/mobileai/server/LlamaApiClient.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **API card reliability mechanisms** — docs_superpowers_plans_2026_06_20_localis_ui_stability_getlocalipaddress, docs_superpowers_plans_2026_06_20_localis_ui_stability_manual_ip, docs_superpowers_plans_2026_06_20_localis_ui_stability_api_card_states, docs_superpowers_plans_2026_06_20_localis_ui_stability_loopback_selftest [EXTRACTED 1.00]
- **Distributed edge AI roles (Phone, Mac, Telegram, OpenClaw, Claude)** — distributed_mobile_llm_architecture_plan_phone_inference_node, distributed_mobile_llm_architecture_plan_macbook_orchestrator, distributed_mobile_llm_architecture_plan_telegram_transport, distributed_mobile_llm_architecture_plan_openclaw, distributed_mobile_llm_architecture_plan_claude_reasoning [EXTRACTED 1.00]
- **ForegroundInferenceService hosting engine, API server and Telegram poller** — mobileai_project_report_foregroundinferenceservice, mobileai_project_report_mlcengine, mobileai_project_report_apiserver, mobileai_project_report_telegrampoller [EXTRACTED 1.00]
- **GPU starvation to ANR causal chain** — mobileai_logcat_analysis_20260613_gpu_starvation, mobileai_logcat_analysis_20260613_main_thread_rendering_hang, mobileai_logcat_analysis_20260613_anr, mobileai_logcat_analysis_20260613_davey_frame_latency [EXTRACTED 1.00]
- **Hexagon engine build chain** — engine_readme_llama_cpp_upstream, engine_readme_snapdragon_preset, engine_readme_hexagon_v75, engine_readme_jnilibs_so_set [EXTRACTED 1.00]
- **UI stability three sub-projects** — docs_superpowers_specs_2026_06_20_localis_ui_stability_design_api_card_reliability, docs_superpowers_specs_2026_06_20_localis_ui_stability_design_home_declutter, docs_superpowers_specs_2026_06_20_localis_ui_stability_design_model_picker_polish [EXTRACTED 1.00]
- **v2.4 kill switch flow (notification, receiver, service shutdown)** — mobileai_docs_superpowers_plans_2026_06_01_localis_v2_4_kill_switch, mobileai_docs_superpowers_plans_2026_06_01_localis_v2_4_shutdownreceiver, mobileai_docs_superpowers_plans_2026_06_01_localis_v2_4_foregroundinferenceservice, mobileai_docs_superpowers_plans_2026_06_01_localis_v2_4_homescreen_monitoring_ui [EXTRACTED 1.00]
- **Localis v2.9 performance fixes** — mobileai_issue_analysis_v2_8_fix_throttled_ui, mobileai_issue_analysis_v2_8_fix_gpu_breath, mobileai_issue_analysis_v2_8_fix_theme_alignment, mobileai_issue_analysis_v2_8_fix_back_invoked [EXTRACTED 1.00]

## Communities (43 total, 23 thin omitted)

### Community 0 - "ForegroundInferenceService"
Cohesion: 0.06
Nodes (18): ApiServer, ChatRequest, ChatResponse, ErrorResponse, HealthResponse, LoadModelRequest, ModelInfo, OaiChatRequest (+10 more)

### Community 1 - "ChatState"
Cohesion: 0.07
Nodes (10): ChatState, MessageData, MessageRole, Assistant, User, ChatView(), MessageView(), SendMessageView() (+2 more)

### Community 3 - "LlamaServerService"
Cohesion: 0.05
Nodes (32): Custom Chat UI Implementation Plan, Global Constraints, Review Focus, Task 1: Confirm restart-based switching is the only viable mechanism (already done — recorded here for traceability), Task 4: Start the storage server alongside `LlamaServerService` from the debug screen, Task 5: Build the custom chat page — model list, switch, and auto carry-over, Task 6: Summarize and export buttons, Task 7: End-to-end verification against the Review Focus list (+24 more)

### Community 4 - "mlc/mobileai/MainActivity.kt"
Cohesion: 0.06
Nodes (4): MainActivity, MobileAITheme(), MainActivity, MobileAITheme()

### Community 6 - "ModelState"
Cohesion: 0.19
Nodes (5): ModelState, FakeModelConfig, LocalisModelConfig, LocalisModelRecord, ModelView()

### Community 7 - "MobileAI Android App (Distributed Edge AI Inference Node)"
Cohesion: 0.08
Nodes (32): Custom Android app architecture (UI, Model Manager, Inference Engine, API Server, Telegram, Clipboard, Service, Storage), Distributed Mobile LLM Architecture Blueprint, Claude heavy reasoning, Clipboard-based MVP workflow, Quantized GGUF models (qwen3:4b, llama3.2:3b Q4_K_M), llama.cpp runtime, llama-server local HTTP API, MacBook orchestrator (+24 more)

### Community 8 - "ForegroundInferenceService"
Cohesion: 0.07
Nodes (35): libtvm4j.so loading failure (fallback to runtime_packed), Netty (Ktor) native transport library failure, TelegramPoller poll timeout, TVM library pathing (libtvm4j.so missing), Apache License 2.0, Files derived from MLCChat, MLC-LLM / MLCChat (upstream, Apache 2.0), MobileAI (distributed edge AI inference app) (+27 more)

### Community 10 - "Localis UI Stability Implementation Plan"
Cohesion: 0.10
Nodes (25): API Server card 4-state model, getLocalIpAddress() wlan0 preference, Loopback self-test (/health on 127.0.0.1), manual_ip Settings override, Model picker family grouping with badges, ModelBadge placeholder composable, Localis UI Stability Implementation Plan, Fold RAM into Model card, drop Telegram status card (+17 more)

### Community 11 - "SystemMonitor.kt"
Cohesion: 0.12
Nodes (7): ThermalGovernor, ThermalInfo, ThermalState, COOL, CRITICAL, HOT, WARM

### Community 15 - "StorageServer.kt"
Cohesion: 0.05
Nodes (10): CreateConversationRequest, SwitchModelRequest, StorageServerTest, TgChat, TgEditMessage, TgGetUpdatesResponse, TgMessage, TgSendMessageResponse (+2 more)

### Community 16 - "Performance fix task checklist"
Cohesion: 0.06
Nodes (33): Task: Replace Thread.sleep with delay(), Task: GPU breathing windows delay(50), Task: Offload image processing to Dispatchers.IO, Performance fix task checklist, Task: AppCompat theme and back-invoked callback, Task: UI Update Throttling (250ms), ANR (APP_SCOUT_HANG in nSyncAndDrawFrame), GPU Saturation & Frame Timeouts (+25 more)

### Community 17 - "ModelInitState"
Cohesion: 0.22
Nodes (9): ModelInitState, Clearing, Deleting, Downloading, Finished, Indexing, Initializing, Paused (+1 more)

### Community 18 - "ModelSwitcherTest.kt"
Cohesion: 0.10
Nodes (4): Task 3: Add `/models/switch` and `/models/available` — restart-based switching over HTTP, scanInstalledModels(), ModelSwitcher, ModelSwitcherTest

### Community 20 - "ModelChatState"
Cohesion: 0.29
Nodes (7): ModelChatState, Failed, Generating, Ready, Reloading, Resetting, Terminating

### Community 21 - "chat.js"
Cohesion: 0.15
Nodes (30): appendMessageToStorage(), buildMessageElement(), conversations, createConversation(), deleteConversation(), els, escapeHtml(), exportActiveConversation() (+22 more)

### Community 22 - "DebugServerScreen"
Cohesion: 0.21
Nodes (7): ChatCompletionResult, copyUriToModelsDir(), DebugServerScreen(), formatSize(), pickInitialModelPath(), resolveDisplayName(), StatusBadge()

### Community 26 - "ConversationStore"
Cohesion: 0.22
Nodes (5): Task 2: Add Ktor to `MobileAI-App` and stand up the embedded storage server, Conversation, ConversationMessage, ConversationStore, ConversationStoreTest

### Community 40 - "HomeScreen"
Cohesion: 0.27
Nodes (4): HomeScreen(), InferenceHistoryCard(), StatusCard(), StatusCardWithSubtitle()

### Community 41 - "AppViewModel"
Cohesion: 0.38
Nodes (4): AppViewModel, AlertDialog(), ModelBadge(), StartView()

### Community 42 - "ApiCardState"
Cohesion: 0.40
Nodes (5): ApiCardState, RUNNING_NO_MODEL, RUNNING_READY, STARTING, STOPPED

## Ambiguous Edges - Review These
- `MLC-LLM engine (mlc4j)` → `Hexagon NPU engine build recipe`  [AMBIGUOUS]
  engine/README.md · relation: rationale_for

## Knowledge Gaps
- **70 isolated node(s):** `STOPPED`, `STARTING`, `RUNNING`, `ERROR`, `Initializing` (+65 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 254 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **23 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AppViewModel` connect `AppViewModel` to `ForegroundInferenceService`, `ChatState`, `mlc/mobileai/MainActivity.kt`, `ModelState`, `NavView`, `HomeScreen`, `SystemMonitor.kt`, `AppViewModel.kt`, `StorageServer.kt`?**
  _High betweenness centrality (0.092) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `LlamaServerService` (e.g. with `Custom Chat UI Implementation Plan` and `Global Constraints`) actually correct?**
  _`LlamaServerService` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `STOPPED`, `STARTING`, `RUNNING` to the rest of the system?**
  _70 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ForegroundInferenceService` be split into smaller, more focused modules?**
  _Cohesion score 0.061343204653622425 - nodes in this community are weakly interconnected._
- **Why does `ForegroundInferenceService` connect `ForegroundInferenceService` to `AppViewModel`, `LlamaServerService.kt`, `mlc/mobileai/MainActivity.kt`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._
- **Should `ChatState` be split into smaller, more focused modules?**
  _Cohesion score 0.0746606334841629 - nodes in this community are weakly interconnected._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `MLC-LLM engine (mlc4j)` and `Hexagon NPU engine build recipe`?**
  _Edge tagged AMBIGUOUS (relation: rationale_for) - confidence is low._