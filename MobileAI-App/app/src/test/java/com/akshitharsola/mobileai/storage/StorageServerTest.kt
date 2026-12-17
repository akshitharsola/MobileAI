package com.akshitharsola.mobileai.storage

import com.akshitharsola.mobileai.storage.StorageServer.Companion.configureStorageModule
import com.google.gson.Gson
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import java.nio.file.Files

class StorageServerTest {

    private lateinit var tempDir: File
    private lateinit var engine: ApplicationEngine
    private var port: Int = 0
    private val client = OkHttpClient()
    private val gson = Gson()

    private val switchedModels = mutableListOf<String>()

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("storage-server-test").toFile()
        port = ServerSocket(0).use { it.localPort }
        switchedModels.clear()
        val store = ConversationStore(tempDir)
        val available = listOf("model-a", "model-b")
        engine = embeddedServer(Netty, port = port, host = "127.0.0.1") {
            configureStorageModule(
                store = store,
                listAvailableModels = { available },
                switchModel = { name ->
                    if (name in available) {
                        switchedModels.add(name)
                        Result.success(Unit)
                    } else {
                        Result.failure(IllegalArgumentException("model not found: $name"))
                    }
                },
            )
        }.start(wait = false)
    }

    @After
    fun tearDown() {
        engine.stop(200, 500)
        tempDir.deleteRecursively()
    }

    @Test
    fun `conversation CRUD and CORS headers work over HTTP`() {
        val baseUrl = "http://127.0.0.1:$port"

        // POST /conversations without explicit application/json (matches curl -d)
        val createReq = Request.Builder()
            .url("$baseUrl/conversations")
            .header("Origin", "http://192.168.1.116:8080")
            .post("""{"title":"test","activeModel":"model-a"}""".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        val created = client.newCall(createReq).execute().use { resp ->
            assertEquals(200, resp.code)
            assertEquals("*", resp.header("Access-Control-Allow-Origin"))
            gson.fromJson(resp.body!!.string(), Conversation::class.java)
        }
        assertTrue(created.id.isNotBlank())
        assertEquals("test", created.title)

        // POST /conversations/{id}/messages
        val msgReq = Request.Builder()
            .url("$baseUrl/conversations/${created.id}/messages")
            .post("""{"role":"user","content":"hello","model":null}""".toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(msgReq).execute().use { resp ->
            assertEquals(200, resp.code)
            val updated = gson.fromJson(resp.body!!.string(), Conversation::class.java)
            assertEquals(1, updated.messages.size)
            assertEquals("hello", updated.messages[0].content)
        }

        // GET /conversations/{id}
        val getReq = Request.Builder().url("$baseUrl/conversations/${created.id}").get().build()
        client.newCall(getReq).execute().use { resp ->
            assertEquals(200, resp.code)
            val fetched = gson.fromJson(resp.body!!.string(), Conversation::class.java)
            assertNotNull(fetched)
            assertEquals(1, fetched.messages.size)
        }

        // DELETE /conversations/{id}
        val delReq = Request.Builder().url("$baseUrl/conversations/${created.id}").delete().build()
        client.newCall(delReq).execute().use { resp ->
            assertEquals(200, resp.code)
        }

        // GET deleted returns 404
        client.newCall(getReq).execute().use { resp ->
            assertEquals(404, resp.code)
        }
    }

    @Test
    fun `models available and switch endpoints return expected responses`() {
        val baseUrl = "http://127.0.0.1:$port"

        val listReq = Request.Builder().url("$baseUrl/models/available").get().build()
        client.newCall(listReq).execute().use { resp ->
            assertEquals(200, resp.code)
            val body = resp.body!!.string()
            assertTrue(body.contains("model-a"))
            assertTrue(body.contains("model-b"))
        }

        val switchOkReq = Request.Builder()
            .url("$baseUrl/models/switch")
            .post("""{"model":"model-b"}""".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        client.newCall(switchOkReq).execute().use { resp ->
            assertEquals(200, resp.code)
            assertTrue(resp.body!!.string().contains("true"))
        }
        assertEquals(listOf("model-b"), switchedModels)

        val switchBadReq = Request.Builder()
            .url("$baseUrl/models/switch")
            .post("""{"model":"unknown"}""".toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(switchBadReq).execute().use { resp ->
            assertEquals(400, resp.code)
            assertTrue(resp.body!!.string().contains("model not found"))
        }
    }
}
