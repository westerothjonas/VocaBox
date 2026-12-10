package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.VocabDatabase
import com.example.data.repository.AuthResult
import com.example.data.repository.LocalRoomVocabRepository
import com.example.util.PasswordHasher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("VocaBox", appName)
    }

    @Test
    fun `password hasher uses unique salts and verifies correctly`() {
        val first = PasswordHasher.hash("Geheim123")
        val second = PasswordHasher.hash("Geheim123")
        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
        assertTrue(PasswordHasher.verify("Geheim123", first.hashBase64, first.saltBase64))
        assertFalse(PasswordHasher.verify("Falsch123", first.hashBase64, first.saltBase64))
        assertTrue(PasswordHasher.isValidEmail("jonas@example.de"))
        assertFalse(PasswordHasher.isValidEmail("keine-email"))
    }

    @Test
    fun `repository register and login with email and password`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VocabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = LocalRoomVocabRepository(db.vocabDao(), UserPreferencesDataStore(context))

        val regResult = repo.registerWithEmail(
            displayName = "Jonas",
            email = "Jonas@Example.de",
            password = "secret123",
            targetLanguage = "Englisch",
            dailyGoal = 15,
            avatarColorIndex = 0,
            seedStarterDecks = false
        )
        assertTrue(regResult is AuthResult.Success)

        val duplicateResult = repo.registerWithEmail(
            displayName = "Jonas 2",
            email = "jonas@example.de",
            password = "secret123",
            targetLanguage = "Englisch",
            dailyGoal = 15,
            avatarColorIndex = 0,
            seedStarterDecks = false
        )
        assertTrue(duplicateResult is AuthResult.Error)

        val wrongPwResult = repo.loginWithEmail("jonas@example.de", "wrongpass")
        assertTrue(wrongPwResult is AuthResult.Error)

        val loginResult = repo.loginWithEmail("jonas@example.de", "secret123")
        assertTrue(loginResult is AuthResult.Success)
        db.close()
    }

    @Test
    fun `launch MainActivity renders email registration and login tabs`() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeRule.onNodeWithTag("auth_tab_register").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("register_email_input").assertExists()
        composeRule.onNodeWithTag("register_password_input").assertExists()
        composeRule.onNodeWithTag("auth_tab_login").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("login_email_input").performTextInput("test@example.de")
        composeRule.onNodeWithTag("login_password_input").assertExists()
        composeRule.onNodeWithTag("login_submit_button").assertExists()
    }
}
