package com.akshitharsola.mobileai.storage

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.gson.gson
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import java.io.File
import java.util.concurrent.Executors

private data class CreateConversationRequest(
    val title: String? = null,
    val activeModel: String? = null,
)

private data class SwitchModelRequest(
    val model: String? = null,
)

class StorageServer {

    companion object {
        private const val TAG = "StorageServer"
        private val gson = Gson()
        private val lifecycleLock = Any()
        private val lifecycleExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "StorageServer-Lifecycle").apply { isDaemon = true }
        }

        @Volatile
        private var isRunning: Boolean = false

        @Volatile
        private var boundHost: String = "0.0.0.0"

        private var engine: ApplicationEngine? = null

        fun start(context: Context, port: Int = 8090, host: String = "0.0.0.0") {
            val appContext = context.applicationContext
            synchronized(lifecycleLock) {
                if (isRunning) {
                    Log.i(TAG, "StorageServer already running on $boundHost:$port — ignoring start()")
                    return
                }
                isRunning = true
                boundHost = host
            }

            lifecycleExecutor.execute {
                try {
                    val store = ConversationStore(File(appContext.filesDir, "conversations"))
                    val newEngine = embeddedServer(Netty, port = port, host = host) {
                        configureStorageModule(
                            store = store,
                            listAvailableModels = { ModelSwitcher.listAvailable(appContext) },
                            switchModel = { modelName ->
                                ModelSwitcher.switchTo(
                                    context = appContext,
                                    modelName = modelName,
                                    host = boundHost,
                                    port = 8080,
                                )
                            },
                        )
                    }
                    newEngine.start(wait = false)
                    synchronized(lifecycleLock) {
                        if (!isRunning) {
                            newEngine.stop(500, 1000)
                        } else {
                            engine = newEngine
                            Log.i(TAG, "StorageServer started on http://$host:$port")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to start StorageServer on $host:$port", e)
                    synchronized(lifecycleLock) {
                        engine = null
                        isRunning = false
                    }
                }
            }
        }

        fun stop() {
            synchronized(lifecycleLock) {
                if (!isRunning && engine == null) {
                    return
                }
                isRunning = false
            }

            lifecycleExecutor.execute {
                val current = synchronized(lifecycleLock) {
                    val ref = engine
                    engine = null
                    ref
                }
                if (current != null) {
                    try {
                        current.stop(500, 1000)
                        Log.i(TAG, "StorageServer stopped")
                    } catch (e: Exception) {
                        Log.w(TAG, "Error stopping StorageServer", e)
                    }
                }
            }
        }

        internal fun Application.configureStorageModule(
            store: ConversationStore,
            listAvailableModels: () -> List<String> = { emptyList() },
            switchModel: (String) -> Result<Unit> = { Result.failure(IllegalStateException("Model switching not configured")) },
        ) {
            install(ContentNegotiation) {
                gson {
                    setPrettyPrinting()
                }
            }

            install(CORS) {
                anyHost()
                allowMethod(HttpMethod.Get)
                allowMethod(HttpMethod.Post)
                allowMethod(HttpMethod.Put)
                allowMethod(HttpMethod.Delete)
                allowMethod(HttpMethod.Options)
                allowHeader(HttpHeaders.ContentType)
                allowHeader(HttpHeaders.Authorization)
                allowNonSimpleContentTypes = true
            }

            routing {
                get("/conversations") {
                    call.respond(store.list())
                }

                get("/conversations/{id}") {
                    val id = call.parameters["id"].orEmpty()
                    val conversation = store.get(id)
                    if (conversation == null) {
                        call.respond(HttpStatusCode.NotFound, mapOf("error" to "conversation not found"))
                    } else {
                        call.respond(conversation)
                    }
                }

                post("/conversations") {
                    val raw = call.receiveText()
                    val req = runCatching {
                        gson.fromJson(raw, CreateConversationRequest::class.java)
                    }.getOrNull()
                    val title = req?.title?.takeIf { it.isNotBlank() } ?: "New Chat"
                    val activeModel = req?.activeModel.orEmpty()
                    val created = store.create(title = title, activeModel = activeModel)
                    call.respond(created)
                }

                post("/conversations/{id}/messages") {
                    val id = call.parameters["id"].orEmpty()
                    val raw = call.receiveText()
                    val msg = runCatching {
                        gson.fromJson(raw, ConversationMessage::class.java)
                    }.getOrNull()
                    if (msg == null || msg.role.isBlank()) {
                        call.respond(HttpStatusCode.BadRequest, mapOf("error" to "invalid message payload"))
                        return@post
                    }
                    val updated = store.appendMessage(id, msg)
                    if (updated == null) {
                        call.respond(HttpStatusCode.NotFound, mapOf("error" to "conversation not found"))
                    } else {
                        call.respond(updated)
                    }
                }

                delete("/conversations/{id}") {
                    val id = call.parameters["id"].orEmpty()
                    val deleted = store.delete(id)
                    if (!deleted) {
                        call.respond(HttpStatusCode.NotFound, mapOf("error" to "conversation not found"))
                    } else {
                        call.respond(mapOf("deleted" to true))
                    }
                }

                get("/models/available") {
                    call.respond(listAvailableModels())
                }

                post("/models/switch") {
                    val raw = call.receiveText()
                    val req = runCatching {
                        gson.fromJson(raw, SwitchModelRequest::class.java)
                    }.getOrNull()
                    val modelName = req?.model?.trim().orEmpty()
                    if (modelName.isEmpty()) {
                        call.respond(HttpStatusCode.BadRequest, mapOf("error" to "model name is required"))
                        return@post
                    }
                    val result = switchModel(modelName)
                    result.fold(
                        onSuccess = {
                            call.respond(HttpStatusCode.OK, mapOf("success" to true))
                        },
                        onFailure = { err ->
                            call.respond(
                                HttpStatusCode.BadRequest,
                                mapOf("error" to (err.message ?: "failed to switch model")),
                            )
                        },
                    )
                }
            }
        }
    }
}
