package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExplanationCacheStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExplanationCacheStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "ai_explanation_cache.json").delete()
    }

    @Test
    fun `put trims text ignores blanks and persists across instances`() {
        val store1 = ExplanationCacheStore(context)
        store1.put("physics_exam_1_q1", "   Newton's second law states F = ma.   ")
        store1.put("physics_exam_1_q2", "   ")
        assertEquals(1, store1.count())
        assertEquals("Newton's second law states F = ma.", store1.get("physics_exam_1_q1"))
        assertNull(store1.get("physics_exam_1_q2"))

        val store2 = ExplanationCacheStore(context)
        assertEquals("Newton's second law states F = ma.", store2.get("physics_exam_1_q1"))
        assertEquals(1, store2.count())
    }

    @Test
    fun `corrupt cache json recovers safely without crashing`() {
        File(context.filesDir, "ai_explanation_cache.json").writeText("{not valid json")
        val store = ExplanationCacheStore(context)
        assertNull(store.get("bio_part_1_q1"))
        assertEquals(0, store.count())

        store.put("bio_part_1_q1", "Recovered explanation.")
        assertEquals("Recovered explanation.", store.get("bio_part_1_q1"))
        assertEquals(1, ExplanationCacheStore(context).count())
    }
}
