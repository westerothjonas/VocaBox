package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.UserProfile
import com.example.data.model.VocabCard
import com.example.data.model.VocabDeck
import com.example.domain.ReviewRating
import com.example.domain.SpacedRepetitionEngine
import com.example.domain.StarterDeckSeeder
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    private val firebaseInitRule = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val context = ApplicationProvider.getApplicationContext<Context>()
                if (FirebaseApp.getApps(context).isEmpty()) {
                    val options = FirebaseOptions.fromResource(context)
                        ?: FirebaseOptions.Builder()
                            .setApplicationId("1:510453303974:android:62fc384016f351e0768267")
                            .setApiKey("test-api-key")
                            .setProjectId("vocabox-8af93")
                            .build()
                    FirebaseApp.initializeApp(context, options)
                }
                base.evaluate()
            }
        }
    }

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(firebaseInitRule).around(composeRule)

    @Test
    fun `read string and firestore database id from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("VocaBox", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `starter decks strictly target english and match firestore rules schema`() {
        val decks = StarterDeckSeeder.getStarterDecks()
        assertTrue(decks.isNotEmpty())
        decks.forEach { seed ->
            val deckPayload = StarterDeckSeeder.toDeckPayload("user-123", seed)
            assertEquals("Englisch", deckPayload["targetLanguage"])
            assertEquals("Deutsch", deckPayload["sourceLanguage"])
            assertFalse(deckPayload.containsKey("id"))
            seed.cards.forEach { card ->
                val cardPayload = StarterDeckSeeder.toCardPayload("user-123", "deck-1", card)
                assertEquals("user-123", cardPayload["userId"])
                assertEquals("deck-1", cardPayload["deckId"])
                assertFalse(cardPayload.containsKey("id"))
                assertFalse(cardPayload.containsKey("mastered"))
                assertFalse(cardPayload.containsKey("isMastered"))
            }
        }
    }

    @Test
    fun `spaced repetition updates VocabCard mastery and defaults`() {
        val profile = UserProfile()
        val deck = VocabDeck()
        assertEquals("Englisch", profile.targetLanguage)
        assertEquals("Englisch", deck.targetLanguage)

        var card = VocabCard(id = "c1", userId = "u1", deckId = "d1", word = "feasible", translation = "machbar")
        assertFalse(card.isMastered())

        card = SpacedRepetitionEngine.evaluate(card, ReviewRating.GOOD, nowMillis = 1_000L).updatedCard
        assertEquals(1L, card.repetitions)
        assertEquals(1L, card.intervalDays)
        assertFalse(card.isMastered())

        card = SpacedRepetitionEngine.evaluate(card, ReviewRating.GOOD, nowMillis = 2_000L).updatedCard
        assertEquals(2L, card.repetitions)
        assertEquals(6L, card.intervalDays)
        assertFalse(card.isMastered())

        card = SpacedRepetitionEngine.evaluate(card, ReviewRating.GOOD, nowMillis = 3_000L).updatedCard
        assertEquals(3L, card.repetitions)
        assertTrue(card.intervalDays >= 6L)
        assertTrue(card.isMastered())
    }

    @Test
    fun `launch MainActivity renders Google Sign-In screen`() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeRule.onNodeWithTag("google_sign_in_button").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Englisch lernen & sichern").assertExists()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertExists()
    }
}
