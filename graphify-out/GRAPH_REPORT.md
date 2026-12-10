# Graph Report - MobileAI  (2026-12-10)

## Corpus Check
- Corpus is ~30,718 words - fits in a single context window. You may not need a graph.

## Summary
- 535 nodes · 993 edges · 29 communities (11 shown, 18 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 10 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- LiteRT Engine Config
- Compose Chat UI
- Ktor API Server
- Compose Settings Screen
- Llama Server Service
- Foreground Inference Service
- Model Loading & Chat State
- AppViewModel & Alerts
- Telegram Poller
- System & Thermal Monitor
- Splash Screen
- Debug Server Screen
- Llama API Client
- Boot Receiver
- Clipboard Receiver
- Shutdown Receiver
- Server Status

## God Nodes (most connected - your core abstractions)
1. `ForegroundInferenceService` - 31 edges
2. `AppViewModel` - 25 edges
3. `ChatState` - 24 edges
4. `LlamaServerService` - 22 edges
5. `MainActivity` - 18 edges
6. `DebugServerScreen()` - 16 edges
7. `StartView()` - 14 edges
8. `ModelState` - 13 edges
9. `ChatView()` - 11 edges
10. `HomeScreen()` - 11 edges

## Surprising Connections (you probably didn't know these)
- `AppViewModel` --calls--> `ThermalGovernor`  [INFERRED]
  MobileAI/app/src/main/java/ai/mlc/mobileai/AppViewModel.kt → MobileAI/app/src/main/java/ai/mlc/mobileai/SystemMonitor.kt
- `MainActivity` --calls--> `MessageData`  [INFERRED]
  MobileAI/app/src/main/java/ai/mlc/mobileai/MainActivity.kt → MobileAI/app/src/main/java/ai/mlc/mobileai/AppViewModel.kt
- `NavView()` --calls--> `ChatView()`  [INFERRED]
  MobileAI/app/src/main/java/ai/mlc/mobileai/NavView.kt → MobileAI/app/src/main/java/ai/mlc/mobileai/ChatView.kt
- `HomeScreen()` --calls--> `AlertDialog()`  [INFERRED]
  MobileAI/app/src/main/java/ai/mlc/mobileai/HomeScreen.kt → MobileAI/app/src/main/java/ai/mlc/mobileai/StartView.kt
- `NavView()` --calls--> `HomeScreen()`  [INFERRED]
  MobileAI/app/src/main/java/ai/mlc/mobileai/NavView.kt → MobileAI/app/src/main/java/ai/mlc/mobileai/HomeScreen.kt

## Import Cycles
- None detected.

## Communities (29 total, 18 thin omitted)

### Community 0 - "LiteRT Engine Config"
Cohesion: 0.06
Nodes (13): ChatState, FakeModelConfig, MessageData, MessageRole, Assistant, User, ChatView(), MessageView() (+5 more)

### Community 1 - "Compose Chat UI"
Cohesion: 0.06
Nodes (5): HomeScreen(), InferenceHistoryCard(), StatusCard(), StatusCardWithSubtitle(), SettingsScreen()

### Community 2 - "Ktor API Server"
Cohesion: 0.07
Nodes (16): ApiServer, ChatRequest, ChatResponse, ErrorResponse, HealthResponse, LoadModelRequest, ModelInfo, OaiChatRequest (+8 more)

### Community 3 - "Compose Settings Screen"
Cohesion: 0.06
Nodes (4): MainActivity, MobileAITheme(), MainActivity, MobileAITheme()

### Community 4 - "Llama Server Service"
Cohesion: 0.09
Nodes (8): LlamaServerService, ServerConfig, ServerStateHolder, ServerStatus, ERROR, RUNNING, STARTING, STOPPED

### Community 7 - "Model Loading & Chat State"
Cohesion: 0.06
Nodes (17): DownloadTask, ModelChatState, Failed, Generating, Ready, Reloading, Resetting, Terminating (+9 more)

### Community 8 - "AppViewModel & Alerts"
Cohesion: 0.11
Nodes (8): AppViewModel, ModelState, NavView(), AlertDialog(), familyOf(), ModelBadge(), ModelView(), StartView()

### Community 9 - "Telegram Poller"
Cohesion: 0.13
Nodes (9): TelegramPoller, TgChat, TgEditMessage, TgGetUpdatesResponse, TgMessage, TgSendMessage, TgSendMessageResponse, TgSentMessage (+1 more)

### Community 10 - "System & Thermal Monitor"
Cohesion: 0.14
Nodes (7): ThermalGovernor, ThermalInfo, ThermalState, COOL, CRITICAL, HOT, WARM

### Community 12 - "Debug Server Screen"
Cohesion: 0.27
Nodes (7): copyUriToModelsDir(), DebugServerScreen(), formatSize(), pickInitialModelPath(), resolveDisplayName(), scanInstalledModels(), StatusBadge()

### Community 19 - "Server Status"
Cohesion: 0.40
Nodes (5): ApiCardState, RUNNING_NO_MODEL, RUNNING_READY, STARTING, STOPPED

## Knowledge Gaps
- **28 isolated node(s):** `STOPPED`, `STARTING`, `RUNNING`, `ERROR`, `Initializing` (+23 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 170 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **18 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AppViewModel` connect `AppViewModel & Alerts` to `LiteRT Engine Config`, `Compose Chat UI`, `Ktor API Server`, `Compose Settings Screen`, `Foreground Inference Service`, `Model Loading & Chat State`, `System & Thermal Monitor`?**
  _High betweenness centrality (0.148) - this node is a cross-community bridge._
- **What connects `STOPPED`, `STARTING`, `RUNNING` to the rest of the system?**
  _28 weakly-connected nodes found - possible missing edges._
- **Should `LiteRT Engine Config` be split into smaller, more focused modules?**
  _Cohesion score 0.06284153005464481 - nodes in this community are weakly interconnected._
- **Why does `ForegroundInferenceService` connect `Ktor API Server` to `LiteRT Engine Config`, `Compose Settings Screen`, `Foreground Inference Service`, `AppViewModel & Alerts`, `Telegram Poller`?**
  _High betweenness centrality (0.120) - this node is a cross-community bridge._
- **Should `Compose Chat UI` be split into smaller, more focused modules?**
  _Cohesion score 0.05714285714285714 - nodes in this community are weakly interconnected._
- **Why does `LlamaServerService` connect `Llama Server Service` to `Compose Components`, `Foreground Inference Service`?**
  _High betweenness centrality (0.063) - this node is a cross-community bridge._
- **Should `Ktor API Server` be split into smaller, more focused modules?**
  _Cohesion score 0.06748911465892599 - nodes in this community are weakly interconnected._