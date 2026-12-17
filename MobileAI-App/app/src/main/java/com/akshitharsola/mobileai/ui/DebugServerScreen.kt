package com.akshitharsola.mobileai.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshitharsola.mobileai.server.ChatCompletionResult
import com.akshitharsola.mobileai.server.LlamaApiClient
import com.akshitharsola.mobileai.server.LlamaServerService
import com.akshitharsola.mobileai.server.ServerConfig
import com.akshitharsola.mobileai.server.ServerStateHolder
import com.akshitharsola.mobileai.server.ServerStatus
import com.akshitharsola.mobileai.server.scanInstalledModels
import com.akshitharsola.mobileai.storage.StorageServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebugServerScreen() {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val status by ServerStateHolder.status.collectAsState()
    val logs by ServerStateHolder.logs.collectAsState()
    val errorMessage by ServerStateHolder.errorMessage.collectAsState()
    val activeConfig by ServerStateHolder.activeConfig.collectAsState()

    val modelsDir = remember { File(context.filesDir, "models").apply { mkdirs() } }
    var installedModels by remember { mutableStateOf(scanInstalledModels(context)) }
    var modelPath by remember { mutableStateOf(pickInitialModelPath(context, installedModels)) }
    var selectedDevices by remember {
        val initialFile = File(modelPath)
        mutableStateOf(if (initialFile.length() > 3_200_000_000L) "HTP0:0,HTP0:1" else "HTP0:0")
    }
    var selectedHost by remember { mutableStateOf("0.0.0.0") }

    LaunchedEffect(activeConfig) {
        val cfg = activeConfig ?: return@LaunchedEffect
        if (cfg.modelPath.isNotBlank()) {
            modelPath = cfg.modelPath
        }
        if (cfg.devices.isNotBlank()) {
            selectedDevices = cfg.devices
        }
        if (cfg.host.isNotBlank()) {
            selectedHost = cfg.host
        }
    }
    var isCopyingModel by remember { mutableStateOf(false) }
    var copyStatusMessage by remember { mutableStateOf<String?>(null) }

    var promptText by remember { mutableStateOf("Explain the difference between GPU, TPU, and NPU concisely.") }
    var isPromptRunning by remember { mutableStateOf(false) }
    var promptResult by remember { mutableStateOf<ChatCompletionResult?>(null) }
    var promptError by remember { mutableStateOf<String?>(null) }

    val logListState = rememberLazyListState()
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            logListState.animateScrollToItem(logs.lastIndex)
        }
    }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isCopyingModel = true
                copyStatusMessage = "Copying model into app storage..."
                val copied = copyUriToModelsDir(context, uri)
                isCopyingModel = false
                if (copied != null) {
                    installedModels = scanInstalledModels(context)
                    modelPath = copied.absolutePath
                    copyStatusMessage = "Copied: ${copied.name} (${formatSize(copied.length())})"
                    ServerStateHolder.appendLog("[MobileAI] Imported model to ${copied.absolutePath}")
                } else {
                    copyStatusMessage = "Failed to copy selected file."
                }
            }
        }
    }

    val isServerActive = status == ServerStatus.STARTING || status == ServerStatus.RUNNING

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header + Live Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MobileAI Engine",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Hexagon NPU v75 • http://$selectedHost:8080",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(status = status)
            }

            if (errorMessage != null && status == ServerStatus.ERROR) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Model Configuration Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "GGUF Models (${installedModels.size} found)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { installedModels = scanInstalledModels(context) },
                                enabled = !isCopyingModel,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh models",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            OutlinedButton(
                                onClick = { modelPickerLauncher.launch(arrayOf("*/*")) },
                                enabled = !isCopyingModel && !isServerActive,
                            ) {
                                if (isCopyingModel) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pick GGUF")
                            }
                        }
                    }

                    // 1-Tap Installed Model Chips (auto-switches & restarts if already running)
                    if (installedModels.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            installedModels.forEach { file ->
                                val isSelected = modelPath == file.absolutePath
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        val nextDevices = if (file.length() > 3_200_000_000L) {
                                            "HTP0:0,HTP0:1"
                                        } else {
                                            "HTP0:0"
                                        }
                                        val changed = modelPath != file.absolutePath
                                        modelPath = file.absolutePath
                                        selectedDevices = nextDevices
                                        if (changed && isServerActive) {
                                            promptResult = null
                                            promptError = null
                                            LlamaServerService.start(
                                                context,
                                                ServerConfig(
                                                    modelPath = file.absolutePath,
                                                    modelsDir = modelsDir.absolutePath,
                                                    useRouterMode = false,
                                                    devices = nextDevices,
                                                    nGpuLayers = 99,
                                                    ctxSize = 4096,
                                                    flashAttn = "on",
                                                    host = selectedHost,
                                                    port = 8080,
                                                ),
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = "${file.name.removeSuffix(".gguf")} (${formatSize(file.length())})",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                        )
                                    },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = modelPath,
                        onValueChange = { modelPath = it },
                        label = { Text("Active Model Path") },
                        singleLine = true,
                        enabled = !isServerActive,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    )

                    if (copyStatusMessage != null) {
                        Text(
                            text = copyStatusMessage ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // NPU Session & Host Controls Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Hexagon NPU Sessions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ServerConfig.NPU_SESSION_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = selectedDevices == preset,
                                onClick = { if (!isServerActive) selectedDevices = preset },
                                enabled = !isServerActive,
                                label = {
                                    Text(
                                        text = preset,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                    )
                                },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Host:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        listOf("127.0.0.1", "0.0.0.0").forEach { hostOption ->
                            FilterChip(
                                selected = selectedHost == hostOption,
                                onClick = { if (!isServerActive) selectedHost = hostOption },
                                enabled = !isServerActive,
                                label = {
                                    Text(
                                        text = hostOption,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                    )
                                },
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "ctx 4096 • ngl 99 • fa on",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Button(
                        onClick = {
                            if (isServerActive) {
                                LlamaServerService.stop(context)
                                StorageServer.stop()
                            } else {
                                promptResult = null
                                promptError = null
                                val config = ServerConfig(
                                    modelPath = modelPath.trim(),
                                    modelsDir = modelsDir.absolutePath,
                                    useRouterMode = false,
                                    devices = selectedDevices,
                                    nGpuLayers = 99,
                                    ctxSize = 4096,
                                    flashAttn = "on",
                                    host = selectedHost,
                                    port = 8080,
                                )
                                LlamaServerService.start(context, config)
                                StorageServer.start(context, host = selectedHost)
                            }
                        },
                        enabled = !isCopyingModel && modelPath.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isServerActive) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = if (isServerActive) {
                                MaterialTheme.colorScheme.onError
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            },
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = if (isServerActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (status) {
                                ServerStatus.STARTING -> "Stop Server (Starting...)"
                                ServerStatus.RUNNING -> "Stop Server"
                                else -> "Start Llama Server"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Quick Test Prompt Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Quick Inference Test (/v1/chat/completions)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )

                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        label = { Text("Prompt") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = {
                            scope.launch {
                                isPromptRunning = true
                                promptError = null
                                val result = LlamaApiClient.sendTestPrompt(
                                    port = 8080,
                                    prompt = promptText.trim(),
                                    maxTokens = 256,
                                )
                                isPromptRunning = false
                                result.onSuccess { promptResult = it }
                                    .onFailure { promptError = it.message ?: "Request failed" }
                            }
                        },
                        enabled = status == ServerStatus.RUNNING && !isPromptRunning && promptText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isPromptRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isPromptRunning) "Generating..." else "Test Prompt")
                    }

                    if (promptError != null) {
                        Text(
                            text = "Error: $promptError",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    promptResult?.let { res ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = res.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Prefill: %.1f t/s (%d tok)  •  Decode: %.1f t/s (%d tok)",
                                        res.promptPerSecond,
                                        res.promptTokens,
                                        res.predictedPerSecond,
                                        res.predictedTokens,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Live Log Console Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Live Server Console (${logs.size} lines)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(logs.joinToString("\n")))
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy logs",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { ServerStateHolder.clearLogs() },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Clear logs",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF070A0F))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        if (logs.isEmpty()) {
                            Text(
                                text = "Server stdout/stderr will appear here...",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            LazyColumn(
                                state = logListState,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                items(logs) { line ->
                                    Text(
                                        text = line,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = when {
                                            line.contains("[ERROR]") || line.contains("error", ignoreCase = true) ->
                                                Color(0xFFFF7B72)
                                            line.contains("ggml-hex") || line.contains("HTP0") ->
                                                Color(0xFF56D364)
                                            line.contains("[MobileAI]") ->
                                                Color(0xFF79C0FF)
                                            else ->
                                                Color(0xFFC9D1D9)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(status: ServerStatus) {
    val (dotColor, bgColor, label) = when (status) {
        ServerStatus.STOPPED -> Triple(Color(0xFF8B949E), Color(0xFF21262D), "STOPPED")
        ServerStatus.STARTING -> Triple(Color(0xFFD29922), Color(0xFF342810), "STARTING")
        ServerStatus.RUNNING -> Triple(Color(0xFF3FB950), Color(0xFF103119), "RUNNING")
        ServerStatus.ERROR -> Triple(Color(0xFFF85149), Color(0xFF3B1214), "ERROR")
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                color = dotColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

private fun pickInitialModelPath(context: Context, models: List<File>): String {
    val preferred = models.firstOrNull { it.name.contains("gemma", ignoreCase = true) }
        ?: models.firstOrNull()
    return preferred?.absolutePath
        ?: File(File(context.filesDir, "models"), "gemma-3-4b-it-qat-Q4_0.gguf").absolutePath
}

private fun formatSize(bytes: Long): String {
    val gib = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gib >= 1.0) {
        String.format(Locale.US, "%.1f GB", gib)
    } else {
        String.format(Locale.US, "%d MB", bytes / (1024 * 1024))
    }
}

private suspend fun copyUriToModelsDir(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
    try {
        val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
        val fileName = resolveDisplayName(context, uri)
            ?.takeIf { it.isNotBlank() }
            ?: "model_${System.currentTimeMillis()}.gguf"
        val destFile = File(modelsDir, fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: return@withContext null
        destFile
    } catch (_: Exception) {
        null
    }
}

private fun resolveDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
}
