package com.akshitharsola.mobileai.storage

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ConversationStoreTest {

    private lateinit var tempDir: File

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("conversation-store-test").toFile()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `create then get returns the same conversation`() {
        val store = ConversationStore(tempDir)
        val created = store.create(title = "Test Chat", activeModel = "model-a")
        val fetched = store.get(created.id)
        assertEquals(created.id, fetched?.id)
        assertEquals("Test Chat", fetched?.title)
        assertEquals(emptyList<ConversationMessage>(), fetched?.messages)
    }

    @Test
    fun `appendMessage persists and returns updated conversation`() {
        val store = ConversationStore(tempDir)
        val created = store.create(title = "Test Chat", activeModel = "model-a")
        val msg = ConversationMessage(role = "user", content = "hello", model = null)
        val updated = store.appendMessage(created.id, msg)
        assertEquals(1, updated?.messages?.size)
        assertEquals("hello", store.get(created.id)?.messages?.get(0)?.content)
    }

    @Test
    fun `list returns all created conversations`() {
        val store = ConversationStore(tempDir)
        store.create(title = "A", activeModel = "model-a")
        store.create(title = "B", activeModel = "model-b")
        assertEquals(2, store.list().size)
    }

    @Test
    fun `delete removes the conversation`() {
        val store = ConversationStore(tempDir)
        val created = store.create(title = "Test", activeModel = "model-a")
        assertTrue(store.delete(created.id))
        assertNull(store.get(created.id))
    }
}
