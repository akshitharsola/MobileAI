package com.akshitharsola.mobileai.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.akshitharsola.mobileai.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class LlamaServerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverProcess: Process? = null
    private var launchJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val stoppingIntentionally = AtomicBoolean(false)
    private val launchGeneration = AtomicLong(0L)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServerAndSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                val config = ServerConfig.fromIntent(intent)
                if (config == null) {
                    val msg = "Invalid server configuration: model path is empty."
                    ServerStateHolder.appendLog("[ERROR] $msg")
                    ServerStateHolder.setStatus(ServerStatus.ERROR, msg)
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundWithNotification("Starting llama-server (${config.devices})...")
                startServer(config)
                return START_NOT_STICKY
            }

            else -> {
                return START_NOT_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stoppingIntentionally.set(true)
        terminateProcess()
        releaseWakeLock()
        serviceScope.cancel()
        if (ServerStateHolder.status.value != ServerStatus.ERROR) {
            ServerStateHolder.setStatus(ServerStatus.STOPPED)
        }
        super.onDestroy()
    }

    private fun startServer(config: ServerConfig) {
        val generation = launchGeneration.incrementAndGet()
        launchJob?.cancel()
        terminateProcess()

        stoppingIntentionally.set(false)
        ServerStateHolder.setActiveConfig(config)
        ServerStateHolder.setStatus(ServerStatus.STARTING)

        acquireWakeLock()

        launchJob = serviceScope.launch {
            fun isCurrentGeneration(): Boolean =
                generation == launchGeneration.get() && !stoppingIntentionally.get()

            val nativeLibDir = applicationInfo.nativeLibraryDir
            val serverBinary = File(nativeLibDir, "libllama_server.so")

            if (!serverBinary.exists()) {
                if (isCurrentGeneration()) failWithError("Native server binary missing at ${serverBinary.absolutePath}")
                return@launch
            }
            if (!serverBinary.canExecute()) {
                serverBinary.setExecutable(true)
            }
            if (config.useRouterMode) {
                val dir = File(config.modelsDir)
                if (!dir.exists() || !dir.isDirectory) {
                    if (isCurrentGeneration()) failWithError("Models directory not found: ${dir.absolutePath}")
                    return@launch
                }
            } else {
                val modelFile = File(config.modelPath)
                if (!modelFile.exists() || !modelFile.canRead()) {
                    if (isCurrentGeneration()) failWithError("Model file not found or unreadable: ${modelFile.absolutePath}")
                    return@launch
                }
            }

            if (!isCurrentGeneration()) return@launch

            val webuiDir = extractWebUiAssets()

            val cmd = buildList {
                add(serverBinary.absolutePath)
                if (config.useRouterMode) {
                    add("--models-dir")
                    add(config.modelsDir)
                    add("--models-max")
                    add("1")
                } else {
                    add("-m")
                    add(config.modelPath)
                }
                if (webuiDir != null) {
                    add("--path")
                    add(webuiDir.absolutePath)
                }
                if (config.devices.isNotBlank()) {
                    add("--device")
                    add(config.devices)
                }
                add("-ngl")
                add(config.nGpuLayers.toString())
                add("--ctx-size")
                add(config.ctxSize.toString())
                add("-fa")
                add(config.flashAttn)
                add("--ubatch-size")
                add(config.ubatchSize.toString())
                add("-t")
                add(config.threads.toString())
                add("--host")
                add(config.host)
                add("--port")
                add(config.port.toString())
            }

            logInfo("Native lib dir: $nativeLibDir")
            logInfo("Launching: ${cmd.joinToString(" ")}")

            try {
                val pb = ProcessBuilder(cmd).apply {
                    directory(filesDir)
                    redirectErrorStream(true)
                    environment()["LD_LIBRARY_PATH"] = "$nativeLibDir:/vendor/lib64:/system/vendor/lib64"
                    environment()["ADSP_LIBRARY_PATH"] = "$nativeLibDir;/vendor/lib/rfsa/adsp;/vendor/dsp/cdsp;/system/lib/rfsa/adsp"
                    environment()["CDSP_LIBRARY_PATH"] = "$nativeLibDir;/vendor/lib/rfsa/adsp;/vendor/dsp/cdsp;/system/lib/rfsa/adsp"
                    environment()["GGML_HEXAGON_LIBHTP_DIR"] = nativeLibDir
                    if (config.devices.contains("HTP", ignoreCase = true)) {
                        environment()["GGML_HEXAGON_DEVICES"] = config.devices
                    }
                }

                val process = pb.start()
                if (!isCurrentGeneration()) {
                    process.destroyForcibly()
                    return@launch
                }
                serverProcess = process

                // Stream combined stdout/stderr into ring-buffer StateFlow
                val logReaderJob = launch(Dispatchers.IO) {
                    try {
                        BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                            var line: String?
                            while (reader.readLine().also { line = it } != null) {
                                val text = line ?: continue
                                Log.d(TAG, text)
                                ServerStateHolder.appendLog(text)
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isCurrentGeneration()) {
                            logInfo("Log stream closed: ${e.message}")
                        }
                    }
                }

                // Poll GET http://127.0.0.1:<port>/health until 200 OK
                val pollDeadlineMs = System.currentTimeMillis() + HEALTH_TIMEOUT_MS
                var isHealthy = false
                while (isActive && isCurrentGeneration() && System.currentTimeMillis() < pollDeadlineMs) {
                    if (!process.isAlive) {
                        break
                    }
                    val code = LlamaApiClient.checkHealth(config.port)
                    if (code == 200) {
                        isHealthy = true
                        break
                    }
                    delay(HEALTH_POLL_INTERVAL_MS)
                }

                if (!isCurrentGeneration()) {
                    if (process.isAlive) process.destroyForcibly()
                    return@launch
                }

                if (!isHealthy) {
                    val exitCode = if (!process.isAlive) process.exitValue() else -1
                    logReaderJob.join()
                    if (isCurrentGeneration()) {
                        val reason = if (exitCode >= 0) {
                            "llama-server exited early with code $exitCode"
                        } else {
                            "Timed out waiting for /health on port ${config.port}"
                        }
                        terminateProcess()
                        failWithError(reason)
                    }
                    return@launch
                }

                logInfo("Health check passed (200 OK) at http://${config.host}:${config.port}")
                ServerStateHolder.setStatus(ServerStatus.RUNNING)
                updateNotification("Running on ${config.host}:${config.port} (${config.devices})")

                // Wait for process exit
                val exitCode = process.waitFor()
                logReaderJob.join()

                if (isCurrentGeneration()) {
                    failWithError("llama-server stopped unexpectedly (exit code $exitCode)")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isCurrentGeneration()) {
                    failWithError("Failed to start llama-server: ${e.message}")
                }
            }
        }
    }

    private fun failWithError(message: String) {
        Log.e(TAG, message)
        ServerStateHolder.appendLog("[ERROR] $message")
        ServerStateHolder.setStatus(ServerStatus.ERROR, message)
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopServerAndSelf() {
        launchGeneration.incrementAndGet()
        stoppingIntentionally.set(true)
        logInfo("Stopping llama-server...")
        launchJob?.cancel()
        terminateProcess()
        releaseWakeLock()
        ServerStateHolder.setStatus(ServerStatus.STOPPED)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun terminateProcess() {
        val proc = serverProcess ?: return
        serverProcess = null
        try {
            if (proc.isAlive) {
                proc.destroy()
                if (!proc.waitFor(1500, TimeUnit.MILLISECONDS)) {
                    proc.destroyForcibly()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error terminating llama-server process", e)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "MobileAI:LlamaServerWakeLock",
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing WakeLock", e)
        } finally {
            wakeLock = null
        }
    }

    private fun extractWebUiAssets(): File? {
        return try {
            val destDir = File(filesDir, "webui").apply { mkdirs() }
            val assetFiles = assets.list("webui") ?: return null
            if (assetFiles.isEmpty()) return null
            for (name in assetFiles) {
                assets.open("webui/$name").use { input ->
                    File(destDir, name).outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            destDir
        } catch (e: Exception) {
            Log.w(TAG, "Failed to extract webui assets", e)
            null
        }
    }

    private fun logInfo(message: String) {
        Log.i(TAG, message)
        ServerStateHolder.appendLog("[MobileAI] $message")
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "MobileAI Inference Server",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps the local Hexagon NPU llama-server running in the background"
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, LlamaServerService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("MobileAI Hexagon Server")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .build()
    }

    private fun startForegroundWithNotification(text: String) {
        val notification = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }

    companion object {
        private const val TAG = "LlamaServerService"
        private const val CHANNEL_ID = "mobileai_llama_server"
        private const val NOTIFICATION_ID = 1001
        private const val HEALTH_POLL_INTERVAL_MS = 500L
        private const val HEALTH_TIMEOUT_MS = 120_000L

        const val ACTION_START = "com.akshitharsola.mobileai.action.START_SERVER"
        const val ACTION_STOP = "com.akshitharsola.mobileai.action.STOP_SERVER"

        fun start(context: Context, config: ServerConfig) {
            val intent = config.writeToIntent(
                Intent(context, LlamaServerService::class.java).apply {
                    action = ACTION_START
                },
            )
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LlamaServerService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
