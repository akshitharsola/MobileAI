# MobileAI — Distributed Edge AI Inference Node

**Turn your Android phone into a portable local AI server**

> Localis app (MLC/LiteRT): [`MobileAI/`](MobileAI/) | Hexagon NPU app: [`MobileAI-App/`](MobileAI-App/) | Engine build: [`engine/`](engine/) | Architecture plan: [`distributed_mobile_llm_architecture_plan.md`](distributed_mobile_llm_architecture_plan.md)

---

Turn your Xiaomi 14 Ultra (or any high-RAM Android device) into a portable AI inference server.

## Repository Layout

| Path | What it is |
|---|---|
| [`MobileAI/`](MobileAI/) | Localis app: MLC-LLM / LiteRT-LM inference, Telegram bot, embedded HTTP API (releases `v1.0`–`v4.3`) |
| [`MobileAI-App/`](MobileAI-App/) | Phase 2 Milestone 1: Kotlin wrapper that runs llama.cpp `llama-server` on the Qualcomm Hexagon NPU |
| [`engine/`](engine/) | Build recipe for the llama.cpp Hexagon/OpenCL engine bundled in `MobileAI-App` |
| [`graphify-out/`](graphify-out/) | Knowledge graph of the code and docs (`graph.html`, `graph.json`, `GRAPH_REPORT.md`) |
| `Mobile-AIEngine/` | Local llama.cpp clone used to build the engine (gitignored, not in the repo) |

## Hexagon NPU App (`MobileAI-App`)

- Foreground service launches `llama-server` and serves an OpenAI-compatible API on `127.0.0.1:8080`.
- Defaults: Hexagon session `HTP0:0`, 99 GPU layers, context 4096, flash attention on.
- Targets Hexagon v75, arm64-v8a, Android 10+ (minSdk 29).
- Native libraries (`jniLibs/*.so`, about 217 MB) are not tracked. Rebuild them with [`engine/README.md`](engine/README.md).
- Prebuilt debug APK: [release `hexagon-v0.1.0`](https://github.com/akshitharsola/MobileAI/releases/tag/hexagon-v0.1.0) (pre-release, not yet verified on-device).

```bash
cd MobileAI-App
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

## Knowledge Graph

Open `graphify-out/graph.html` in a browser, or read `graphify-out/GRAPH_REPORT.md`.
Refresh it after code changes with `graphify update .` (code only, no API cost).

## Architecture

```
MacBook / OpenClaw
       ↓
  Telegram Bot API
       ↓
  Xiaomi 14 Ultra (MobileAI)
       ↓
  Local LLM (MLC-LLM / llama.cpp)
       ↓
  Response back to Mac
```

## Features

- **Local LLM inference** via MLC-LLM engine (Qwen3-4B, Llama3.2-3B, etc.)
- **Telegram Bot** — receive prompts, run inference, reply automatically
- **Embedded HTTP API** — `POST /chat`, `GET /health`, `GET /models` on port 8080
- **Clipboard workflow** — monitors clipboard, sends to AI, copies response back
- **Background Service** — persistent foreground service keeps inference alive
- **Model Manager** — download, switch, and manage GGUF models
- **Battery & RAM aware** — designed for Xiaomi 14 Ultra (16GB RAM)

## Build Prerequisites

### 1. Build the MLC-LLM Native Library

The app depends on `mlc4j` — the MLC-LLM Android JNI library. You must build it first:

```bash
# From the mlc-llm repo root (../mlc-llm relative to this directory)
export ANDROID_NDK=/Users/akshitharsola/Library/Android/sdk/ndk/26.3.11579264

cd ../mlc-llm
pip install -e ".[dev]"

# Build the mlc4j library (this compiles TVM + MLC for Android arm64)
cd android/mlc4j
python prepare_libs.py

# Output will be at: android/mlc4j/output/
# Then create the dist directory MLCChat expects:
mkdir -p ../MLCChat/dist/lib/mlc4j
cp -r output ../MLCChat/dist/lib/mlc4j/
```

This takes 20–60 minutes depending on your machine.

### 2. Build MobileAI APK

```bash
cd MobileAI   # the Localis app folder in this repo
./gradlew assembleDebug

# APK will be at:
# app/build/outputs/apk/debug/app-debug.apk
```

### 3. Install on device

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Quick Start (after install)

1. Open MobileAI on your phone
2. Go to **Models** → tap download icon next to your chosen model
3. Wait for download to complete, tap chat icon
4. Go to **Settings** → enter your Telegram bot token from [@BotFather](https://t.me/BotFather)
5. On **Home** screen → tap **Start API** and **Start Bot**
6. Send a message to your Telegram bot — the phone processes it locally!

## API Usage (from Mac)

```bash
# Health check
curl http://<phone-ip>:8080/health

# Run inference
curl -X POST http://<phone-ip>:8080/chat \
  -H "Content-Type: application/json" \
  -d '{"prompt": "Explain distributed AI systems", "max_tokens": 256}'
```

## Recommended Models

| Model | VRAM | Performance |
|---|---|---|
| Qwen3-4B-Instruct-q4f16_1 | ~3 GB | Excellent |
| Llama-3.2-3B-Instruct-q4f16_1 | ~2 GB | Very Good |

## Attribution

Based on **MLCChat** from the [MLC-LLM](https://github.com/mlc-ai/mlc-llm) project.  
Copyright (c) 2023 MLC LLM Team — Apache License 2.0.

Extensions Copyright (c) 2026 Akshit Harsola.  
See [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md) for full attribution.
