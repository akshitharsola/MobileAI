package com.akshitharsola.mobileai.server

import android.content.Context
import java.io.File

internal fun scanInstalledModels(context: Context): List<File> {
    val internalModelsDir = File(context.filesDir, "models").apply { mkdirs() }
    val externalModelsDir = context.getExternalFilesDir("models")?.apply { mkdirs() }
    return listOfNotNull(internalModelsDir, externalModelsDir)
        .flatMap { dir -> dir.listFiles()?.toList().orEmpty() }
        .filter { it.isFile && it.name.endsWith(".gguf", ignoreCase = true) }
        .sortedByDescending { it.length() }
}
