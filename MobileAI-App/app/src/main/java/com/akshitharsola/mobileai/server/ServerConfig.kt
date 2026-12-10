package com.akshitharsola.mobileai.server

import android.content.Intent

data class ServerConfig(
    val modelPath: String,
    val modelsDir: String = "",
    val useRouterMode: Boolean = false,
    val devices: String = "HTP0:0",
    val nGpuLayers: Int = 99,
    val ctxSize: Int = 4096,
    val flashAttn: String = "on",
    val ubatchSize: Int = 1024,
    val threads: Int = 6,
    val host: String = "127.0.0.1",
    val port: Int = 8080,
) {
    fun writeToIntent(intent: Intent): Intent = intent.apply {
        putExtra(EXTRA_MODEL_PATH, modelPath)
        putExtra(EXTRA_MODELS_DIR, modelsDir)
        putExtra(EXTRA_USE_ROUTER_MODE, useRouterMode)
        putExtra(EXTRA_DEVICES, devices)
        putExtra(EXTRA_NGL, nGpuLayers)
        putExtra(EXTRA_CTX_SIZE, ctxSize)
        putExtra(EXTRA_FLASH_ATTN, flashAttn)
        putExtra(EXTRA_UBATCH_SIZE, ubatchSize)
        putExtra(EXTRA_THREADS, threads)
        putExtra(EXTRA_HOST, host)
        putExtra(EXTRA_PORT, port)
    }

    companion object {
        private const val EXTRA_MODEL_PATH = "extra_model_path"
        private const val EXTRA_MODELS_DIR = "extra_models_dir"
        private const val EXTRA_USE_ROUTER_MODE = "extra_use_router_mode"
        private const val EXTRA_DEVICES = "extra_devices"
        private const val EXTRA_NGL = "extra_ngl"
        private const val EXTRA_CTX_SIZE = "extra_ctx_size"
        private const val EXTRA_FLASH_ATTN = "extra_flash_attn"
        private const val EXTRA_UBATCH_SIZE = "extra_ubatch_size"
        private const val EXTRA_THREADS = "extra_threads"
        private const val EXTRA_HOST = "extra_host"
        private const val EXTRA_PORT = "extra_port"

        val NPU_SESSION_PRESETS = listOf(
            "HTP0:0",
            "HTP0:0,HTP0:1",
            "HTP0:0,HTP0:1,HTP0:2",
            "HTP0:0,HTP0:1,HTP0:2,HTP0:3",
        )

        fun fromIntent(intent: Intent): ServerConfig? {
            val useRouterMode = intent.getBooleanExtra(EXTRA_USE_ROUTER_MODE, false)
            val modelPath = intent.getStringExtra(EXTRA_MODEL_PATH)?.trim().orEmpty()
            val modelsDir = intent.getStringExtra(EXTRA_MODELS_DIR)?.trim().orEmpty()
            if (useRouterMode && modelsDir.isEmpty()) return null
            if (!useRouterMode && modelPath.isEmpty()) return null
            return ServerConfig(
                modelPath = modelPath,
                modelsDir = modelsDir,
                useRouterMode = useRouterMode,
                devices = intent.getStringExtra(EXTRA_DEVICES)?.trim().orEmpty().ifEmpty { "HTP0:0" },
                nGpuLayers = intent.getIntExtra(EXTRA_NGL, 99),
                ctxSize = intent.getIntExtra(EXTRA_CTX_SIZE, 4096),
                flashAttn = intent.getStringExtra(EXTRA_FLASH_ATTN)?.trim().orEmpty().ifEmpty { "on" },
                ubatchSize = intent.getIntExtra(EXTRA_UBATCH_SIZE, 1024),
                threads = intent.getIntExtra(EXTRA_THREADS, 6),
                host = intent.getStringExtra(EXTRA_HOST)?.trim().orEmpty().ifEmpty { "127.0.0.1" },
                port = intent.getIntExtra(EXTRA_PORT, 8080),
            )
        }
    }
}
