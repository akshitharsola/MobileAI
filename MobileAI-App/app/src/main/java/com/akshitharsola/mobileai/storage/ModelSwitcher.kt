package com.akshitharsola.mobileai.storage

import android.content.Context
import com.akshitharsola.mobileai.server.LlamaServerService
import com.akshitharsola.mobileai.server.ServerConfig
import com.akshitharsola.mobileai.server.scanInstalledModels
import java.io.File

object ModelSwitcher {

    private const val DUAL_HTP_SIZE_THRESHOLD_BYTES = 3_200_000_000L

    fun listAvailable(context: Context): List<String> {
        return scanInstalledModels(context).map { it.nameWithoutExtension }
    }

    internal fun resolveConfig(
        context: Context,
        modelName: String,
        host: String,
        port: Int = 8080,
    ): ServerConfig? {
        val normalizedTarget = modelName.trim().removeSuffix(".gguf")
        if (normalizedTarget.isEmpty()) return null

        val match = scanInstalledModels(context).firstOrNull { file ->
            file.nameWithoutExtension == normalizedTarget
        } ?: return null

        val devices = if (match.length() > DUAL_HTP_SIZE_THRESHOLD_BYTES) {
            "HTP0:0,HTP0:1"
        } else {
            "HTP0:0"
        }

        val modelsDir = File(context.filesDir, "models").absolutePath
        return ServerConfig(
            modelPath = match.absolutePath,
            modelsDir = modelsDir,
            useRouterMode = false,
            devices = devices,
            nGpuLayers = 99,
            ctxSize = 4096,
            flashAttn = "on",
            host = host,
            port = port,
        )
    }

    fun switchTo(
        context: Context,
        modelName: String,
        host: String,
        port: Int = 8080,
        launcher: (Context, ServerConfig) -> Unit = LlamaServerService::start,
    ): Result<Unit> {
        val config = resolveConfig(context, modelName, host, port)
            ?: return Result.failure(IllegalArgumentException("model not found: $modelName"))
        return runCatching {
            launcher(context, config)
        }
    }
}
