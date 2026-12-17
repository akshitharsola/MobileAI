package com.akshitharsola.mobileai.storage

import android.content.Context
import com.akshitharsola.mobileai.server.ServerConfig
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files

class ModelSwitcherTest {

    private lateinit var tempDir: File
    private lateinit var modelsDir: File
    private lateinit var fakeContext: Context

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("model-switcher-test").toFile()
        modelsDir = File(tempDir, "models").apply { mkdirs() }
        fakeContext = mock(Context::class.java)
        `when`(fakeContext.filesDir).thenReturn(tempDir)
        `when`(fakeContext.getExternalFilesDir("models")).thenReturn(null)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `listAvailable returns names without gguf extension`() {
        File(modelsDir, "model-a.gguf").writeText("a")
        File(modelsDir, "model-b.gguf").writeText("b")
        File(modelsDir, "notes.txt").writeText("ignored")

        val names = ModelSwitcher.listAvailable(fakeContext)
        assertTrue(names.contains("model-a"))
        assertTrue(names.contains("model-b"))
        assertFalse(names.contains("notes"))
        assertFalse(names.any { it.endsWith(".gguf") })
    }

    @Test
    fun `switchTo picks dual HTP session for large model file`() {
        val bigFile = File(modelsDir, "big-model.gguf")
        RandomAccessFile(bigFile, "rw").use { it.setLength(3_300_000_000L) }

        val config = ModelSwitcher.resolveConfig(fakeContext, "big-model", host = "0.0.0.0", port = 8080)
        assertEquals("HTP0:0,HTP0:1", config?.devices)
        assertEquals(bigFile.absolutePath, config?.modelPath)
        assertEquals("0.0.0.0", config?.host)
        assertEquals(8080, config?.port)
    }

    @Test
    fun `switchTo picks single HTP session for small model file`() {
        val smallFile = File(modelsDir, "small-model.gguf")
        smallFile.writeBytes(ByteArray(1024))

        val config = ModelSwitcher.resolveConfig(fakeContext, "small-model", host = "0.0.0.0", port = 8080)
        assertEquals("HTP0:0", config?.devices)
        assertEquals(smallFile.absolutePath, config?.modelPath)
    }

    @Test
    fun `switchTo fails when model name is not installed`() = runBlocking {
        val result = ModelSwitcher.switchTo(fakeContext, "nonexistent-model", host = "0.0.0.0", port = 8080)
        assertTrue(result.isFailure)
    }

    @Test
    fun `switchTo handles re-selecting the same model and consecutive switches cleanly`() {
        File(modelsDir, "model-a.gguf").writeBytes(ByteArray(1024))
        File(modelsDir, "model-b.gguf").writeBytes(ByteArray(1024))
        val launched = mutableListOf<ServerConfig>()

        val r1 = ModelSwitcher.switchTo(fakeContext, "model-a", host = "0.0.0.0", port = 8080) { _, cfg ->
            launched.add(cfg)
        }
        val r2 = ModelSwitcher.switchTo(fakeContext, "model-a", host = "0.0.0.0", port = 8080) { _, cfg ->
            launched.add(cfg)
        }
        val r3 = ModelSwitcher.switchTo(fakeContext, "model-b", host = "0.0.0.0", port = 8080) { _, cfg ->
            launched.add(cfg)
        }

        assertTrue(r1.isSuccess)
        assertTrue(r2.isSuccess)
        assertTrue(r3.isSuccess)
        assertEquals(3, launched.size)
        assertTrue(launched.last().modelPath.endsWith("model-b.gguf"))
    }
}
