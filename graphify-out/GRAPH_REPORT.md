# Graph Report - MobileAI  (2026-12-10)

## Corpus Check
- Corpus is ~30,718 words - fits in a single context window. You may not need a graph.

## Summary
- 669 nodes · 1160 edges · 39 communities (18 shown, 21 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 53 edges (avg confidence: 0.88)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Ktor API Server
- LiteRT Engine Config
- Foreground Inference Service
- Llama Server Service
- Compose Settings & Theme
- AppViewModel & Alerts
- Distributed LLM Architecture Plan
- MLC Origins & Native Lib Issues
- Compose Chat UI
- UI Stability Plan
- System & Thermal Monitor
- Chat Image Handling
- Splash Screen
- Clipboard & Telegram Helpers
- Logcat ANR & GPU Starvation
- Model Init States
- Performance Fix Tasks
- Model Chat States
- v2.8 Freeze Analysis
- Debug Server Screen
- Boot Receiver
- Clipboard Receiver
- Shutdown Receiver
- UI Update Throttling
- Community 30
- Community 37

## God Nodes (most connected - your core abstractions)
1. `ForegroundInferenceService` - 31 edges
2. `AppViewModel` - 25 edges
3. `ChatState` - 24 edges
4. `LlamaServerService` - 22 edges
5. `MainActivity` - 18 edges
6. `DebugServerScreen()` - 16 edges
7. `StartView()` - 14 edges
8. `ModelState` - 13 edges
9. `MobileAI Android App (Distributed Edge AI Inference Node)` - 13 edges
10. `ChatView()` - 11 edges

## Surprising Connections (you probably didn't know these)
- `llama.cpp upstream (commit 9aeaa889c)` --semantically_similar_to--> `llama.cpp runtime`  [INFERRED] [semantically similar]
  engine/README.md → distributed_mobile_llm_architecture_plan.md
- `MobileAI-App (bundles llama-server)` --conceptually_related_to--> `MobileAI Android App (Distributed Edge AI Inference Node)`  [INFERRED]
  engine/README.md → README.md
- `Hexagon NPU engine build recipe` --rationale_for--> `MLC-LLM engine (mlc4j)`  [AMBIGUOUS]
  engine/README.md → README.md
- `GPU Fence Timeouts (Total Freeze)` --semantically_similar_to--> `GPU Saturation & Frame Timeouts`  [INFERRED] [semantically similar]
  MobileAI/ISSUE_ANALYSIS_V2.8.md → MobileAI/ISSUE_ANALYSIS.md
- `GPU Fence Timeouts (Total Freeze)` --semantically_similar_to--> `GPU Starvation (Fence Timeouts)`  [INFERRED] [semantically similar]
  MobileAI/ISSUE_ANALYSIS_V2.8.md → MobileAI/LOGCAT_ANALYSIS_20260613.md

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

## Communities (39 total, 21 thin omitted)

### Community 0 - "Ktor API Server"
Cohesion: 0.05
Nodes (18): ApiServer, ChatRequest, ChatResponse, ErrorResponse, HealthResponse, LoadModelRequest, ModelInfo, OaiChatRequest (+10 more)

### Community 1 - "LiteRT Engine Config"
Cohesion: 0.07
Nodes (12): ChatState, MessageData, MessageRole, Assistant, User, ChatView(), MessageView(), SendMessageView() (+4 more)

### Community 2 - "Foreground Inference Service"
Cohesion: 0.05
Nodes (10): ChatCompletionResult, LlamaApiClient, ClipboardMonitor, TgChat, TgEditMessage, TgGetUpdatesResponse, TgMessage, TgSendMessageResponse (+2 more)

### Community 3 - "Llama Server Service"
Cohesion: 0.09
Nodes (11): LlamaServerService, ServerConfig, ServerStateHolder, ServerStatus, ERROR, RUNNING, STARTING, STOPPED (+3 more)

### Community 4 - "Compose Settings & Theme"
Cohesion: 0.07
Nodes (4): MainActivity, MobileAITheme(), MainActivity, MobileAITheme()

### Community 6 - "AppViewModel & Alerts"
Cohesion: 0.09
Nodes (9): AppViewModel, ModelState, FakeModelConfig, NavView(), SettingsScreen(), AlertDialog(), ModelBadge(), ModelView() (+1 more)

### Community 7 - "Distributed LLM Architecture Plan"
Cohesion: 0.08
Nodes (32): Custom Android app architecture (UI, Model Manager, Inference Engine, API Server, Telegram, Clipboard, Service, Storage), Distributed Mobile LLM Architecture Blueprint, Claude heavy reasoning, Clipboard-based MVP workflow, Quantized GGUF models (qwen3:4b, llama3.2:3b Q4_K_M), llama.cpp runtime, llama-server local HTTP API, MacBook orchestrator (+24 more)

### Community 8 - "MLC Origins & Native Lib Issues"
Cohesion: 0.07
Nodes (35): libtvm4j.so loading failure (fallback to runtime_packed), Netty (Ktor) native transport library failure, TelegramPoller poll timeout, TVM library pathing (libtvm4j.so missing), Apache License 2.0, Files derived from MLCChat, MLC-LLM / MLCChat (upstream, Apache 2.0), MobileAI (distributed edge AI inference app) (+27 more)

### Community 9 - "Compose Chat UI"
Cohesion: 0.09
Nodes (9): ApiCardState, RUNNING_NO_MODEL, RUNNING_READY, STARTING, STOPPED, HomeScreen(), InferenceHistoryCard(), StatusCard() (+1 more)

### Community 10 - "UI Stability Plan"
Cohesion: 0.10
Nodes (25): API Server card 4-state model, getLocalIpAddress() wlan0 preference, Loopback self-test (/health on 127.0.0.1), manual_ip Settings override, Model picker family grouping with badges, ModelBadge placeholder composable, Localis UI Stability Implementation Plan, Fold RAM into Model card, drop Telegram status card (+17 more)

### Community 11 - "System & Thermal Monitor"
Cohesion: 0.12
Nodes (7): ThermalGovernor, ThermalInfo, ThermalState, COOL, CRITICAL, HOT, WARM

### Community 16 - "Logcat ANR & GPU Starvation"
Cohesion: 0.18
Nodes (11): ANR in ai.mlc.mobileai.debug (input dispatch timeout), Choreographer Frame Skipping, Davey! extreme frame latency (21-22s), GPU Starvation (Fence Timeouts), Main Thread Blocked in nSyncAndDrawFrame, RenderInspector QueueBuffer Timeouts (MIUI), SurfaceFlinger Backpressure, Graphics Fallback to Software Canvas (+3 more)

### Community 17 - "Model Init States"
Cohesion: 0.22
Nodes (9): ModelInitState, Clearing, Deleting, Downloading, Finished, Indexing, Initializing, Paused (+1 more)

### Community 18 - "Performance Fix Tasks"
Cohesion: 0.22
Nodes (9): Task: Replace Thread.sleep with delay(), Task: GPU breathing windows delay(50), Task: Offload image processing to Dispatchers.IO, Performance fix task checklist, Task: AppCompat theme and back-invoked callback, Main Thread Blocking (Image Decoding in requestGenerate), Theme Mismatch (Material vs AppCompat for markdown), Thread.sleep blocking in coroutines (+1 more)

### Community 20 - "Model Chat States"
Cohesion: 0.29
Nodes (7): ModelChatState, Failed, Generating, Ready, Reloading, Resetting, Terminating

### Community 21 - "v2.8 Freeze Analysis"
Cohesion: 0.29
Nodes (7): Fix: GPU Breath Windows (delay(50) every 10 tokens), GPU Fence Timeouts (Total Freeze), Localis v2.8 (Xiaomi 14 Ultra, Qwen3-4B), Main Thread Starvation (Input Hang), MobileAI Architecture (phone node + Mac orchestrator), Git LFS for APK, Xiaomi 14 Ultra (16GB test device)

### Community 22 - "Debug Server Screen"
Cohesion: 0.47
Nodes (4): copyUriToModelsDir(), pickInitialModelPath(), resolveDisplayName(), scanInstalledModels()

### Community 26 - "UI Update Throttling"
Cohesion: 0.33
Nodes (6): Task: UI Update Throttling (250ms), ANR (APP_SCOUT_HANG in nSyncAndDrawFrame), GPU Saturation & Frame Timeouts, Main Thread Flooding (per-token UI updates), Fix: Throttled UI Updates (250ms batching), IPC Binder Channel Clogging

## Ambiguous Edges - Review These
- `MLC-LLM engine (mlc4j)` → `Hexagon NPU engine build recipe`  [AMBIGUOUS]
  engine/README.md · relation: rationale_for

## Knowledge Gaps
- **70 isolated node(s):** `STOPPED`, `STARTING`, `RUNNING`, `ERROR`, `Initializing` (+65 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 215 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **21 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AppViewModel` connect `AppViewModel & Alerts` to `Ktor API Server`, `LiteRT Engine Config`, `Compose Settings & Theme`, `Compose Chat UI`, `System & Thermal Monitor`, `Clipboard & Telegram Helpers`?**
  _High betweenness centrality (0.115) - this node is a cross-community bridge._
- **What connects `STOPPED`, `STARTING`, `RUNNING` to the rest of the system?**
  _70 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Ktor API Server` be split into smaller, more focused modules?**
  _Cohesion score 0.052313883299798795 - nodes in this community are weakly interconnected._
- **Why does `ForegroundInferenceService` connect `Ktor API Server` to `Foreground Inference Service`, `Compose Settings & Theme`, `AppViewModel & Alerts`?**
  _High betweenness centrality (0.096) - this node is a cross-community bridge._
- **Should `LiteRT Engine Config` be split into smaller, more focused modules?**
  _Cohesion score 0.06954887218045112 - nodes in this community are weakly interconnected._
- **Why does `LlamaServerService` connect `Llama Server Service` to `Foreground Inference Service`, `System & Thermal Monitor`, `Compose Components`?**
  _High betweenness centrality (0.045) - this node is a cross-community bridge._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `MLC-LLM engine (mlc4j)` and `Hexagon NPU engine build recipe`?**
  _Edge tagged AMBIGUOUS (relation: rationale_for) - confidence is low._