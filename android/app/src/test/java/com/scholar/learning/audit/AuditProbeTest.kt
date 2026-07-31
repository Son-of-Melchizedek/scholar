package com.scholar.learning.audit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditProbeTest {

    private lateinit var context: Context
    private lateinit var db: ScholarDatabase
    private lateinit var repo: ScholarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
        repo = ScholarRepository(context, db)
    }

    private fun pumpLooper() {
        val deadline = System.currentTimeMillis() + 3_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun probeA_existingPattern_plainText() {
        val vm = AiHelpViewModel(repo, ai = { "answer" })
        pumpLooper()
        vm.onInputChange("What is entropy?")
        vm.send()
        pumpLooper()
        assertEquals(2, vm.state.value.messages.size)
    }

    @Test
    fun probeB_explicitTextSend() {
        val vm = AiHelpViewModel(repo, ai = { "answer" })
        pumpLooper()
        vm.send("explicit text")
        pumpLooper()
        assertEquals(2, vm.state.value.messages.size)
    }

    @Test
    fun probeC_unicodeViaOnInputChange() {
        val weird = "Привет 世界 🎉\nline2\n\nline4"
        val vm = AiHelpViewModel(repo, ai = { "reply" })
        pumpLooper()
        vm.onInputChange(weird)
        vm.send()
        pumpLooper()
        assertEquals(2, vm.state.value.messages.size)
    }

    @Test
    fun probeD_emojiAiReply() {
        val vm = AiHelpViewModel(repo, ai = { "👍 reply" })
        pumpLooper()
        vm.onInputChange("hello")
        vm.send()
        pumpLooper()
        assertEquals(2, vm.state.value.messages.size)
    }
}
