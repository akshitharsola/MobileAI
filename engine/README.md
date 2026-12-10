# Hexagon NPU engine build (llama.cpp)

`MobileAI-App` bundles `llama-server` and its backends as `jniLibs/arm64-v8a/*.so`.
Those binaries are not tracked in git. This folder records how they were built.

- Upstream: https://github.com/ggml-org/llama.cpp, commit `9aeaa889c` (vulkan : fix scalar flash attention for narrow KV tiles, #33779)
- Clone it to `Mobile-AIEngine/llama.cpp` (that folder is gitignored).
- Copy `CMakeUserPresets.json` from this folder into the clone root.
- Preset: `arm64-android-snapdragon` (arm64-v8a, android-34, GGML_HEXAGON=ON, GGML_OPENCL=ON).
- Needs env vars: `ANDROID_NDK_ROOT`, `OPENCL_SDK_ROOT`, `HEXAGON_SDK_ROOT`, `HEXAGON_TOOLS_ROOT`.
- Target NPU: Hexagon v75 (`libggml-htp-v75.so`).

Then copy the built `.so` files into `MobileAI-App/app/src/main/jniLibs/arm64-v8a/`.
The `.so` set is: libggml, libggml-base, libggml-cpu, libggml-hexagon, libggml-htp-v75, libggml-opencl, libllama, libllama-common, libllama-server-impl, libllama_server, libmtmd.
