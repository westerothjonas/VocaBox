package com.example.data.repository

import com.example.data.local.AccountEntity
import com.example.data.local.DeckEntity
import com.example.data.local.DeckWithStats
import com.example.data.local.StudySessionEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.VocabCardEntity
import com.example.data.local.VocabDao
import com.example.domain.ReviewRating
import com.example.domain.SpacedRepetitionEngine
import com.example.domain.StarterDeckSeeder
import com.example.ui.theme.ThemeMode
import com.example.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

sealed interface AuthResult {
    data class Success(val accountId: Long) : AuthResult
    data class Error(val message: String) : AuthResult
}

interface VocabRepository {
    val activeAccountId: Flow<Long?>
    val themeMode: Flow<ThemeMode>
    fun observeAllAccounts(): Flow<List<AccountEntity>>
    fun observeAccount(accountId: Long): Flow<AccountEntity?>
    fun observeDecksWithStats(accountId: Long): Flow<List<DeckWithStats>>
    fun observeDeck(deckId: Long): Flow<DeckEntity?>
    fun observeCardsInDeck(deckId: Long): Flow<List<VocabCardEntity>>
    fun observeAllCardsForAccount(accountId: Long): Flow<List<VocabCardEntity>>
    fun observeRecentSessions(accountId: Long): Flow<List<StudySessionEntity>>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun switchAccount(accountId: Long)
    suspend fun signOutToSwitcher()
    suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int,
        seedStarterDecks: Boolean = true
    ): AuthResult
    suspend fun loginWithEmail(
        email: String,
        password: String
    ): AuthResult
    suspend fun verifyAccountPassword(accountId: Long, password: String): Boolean
    suspend fun updateAccountCredentials(
        accountId: Long,
        email: String,
        currentPassword: String?,
        newPassword: String
    ): AuthResult
    suspend fun createAccount(
        displayName: String,
        handle: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int,
        seedStarterDecks: Boolean = true
    ): Long
    suspend fun updateAccountProfile(
        accountId: Long,
        displayName: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int
    )
    suspend fun deleteAccount(accountId: Long)

    suspend fun createDeck(
        accountId: Long,
        title: String,
        description: String,
        targetLanguage: String,
        accentColorIndex: Int
    ): Long
    suspend fun deleteDeck(deckId: Long)

    suspend fun upsertCard(card: VocabCardEntity): Long
    suspend fun deleteCard(cardId: Long)

    suspend fun getDueCardsForAccount(accountId: Long): List<VocabCardEntity>
    suspend fun getDueCardsForDeck(deckId: Long): List<VocabCardEntity>
    suspend fun getCardsForDeckOnce(deckId: Long): List<VocabCardEntity>
    suspend fun getQuizCards(accountId: Long, deckId: Long?, limit: Int): List<VocabCardEntity>
    suspend fun getDistractorPool(accountId: Long): List<VocabCardEntity>

    suspend fun recordCardReview(card: VocabCardEntity, rating: ReviewRating): Int
    suspend fun completeStudySession(
        accountId: Long,
        deckTitle: String,
        mode: String,
        cardsReviewed: Int,
        correctCount: Int,
        xpEarned: Int
    )
}

class LocalRoomVocabRepository(
    private val dao: VocabDao,
    private val prefs: UserPreferencesDataStore
) : VocabRepository {

    override val activeAccountId: Flow<Long?> = prefs.activeAccountId
    override val themeMode: Flow<ThemeMode> = prefs.themeMode

    override fun observeAllAccounts(): Flow<List<AccountEntity>> = dao.observeAllAccounts()

    override fun observeAccount(accountId: Long): Flow<AccountEntity?> = dao.observeAccount(accountId)

    override fun observeDecksWithStats(accountId: Long): Flow<List<DeckWithStats>> {
        return dao.observeDecksWithStats(accountId, System.currentTimeMillis() + 60_000L)
    }

    override fun observeDeck(deckId: Long): Flow<DeckEntity?> = dao.observeDeck(deckId)

    override fun observeCardsInDeck(deckId: Long): Flow<List<VocabCardEntity>> = dao.observeCardsInDeck(deckId)

    override fun observeAllCardsForAccount(accountId: Long): Flow<List<VocabCardEntity>> =
        dao.observeAllCardsForAccount(accountId)

    override fun observeRecentSessions(accountId: Long): Flow<List<StudySessionEntity>> =
        dao.observeRecentSessions(accountId)

    override suspend fun setThemeMode(mode: ThemeMode) {
        prefs.setThemeMode(mode)
    }

    override suspend fun switchAccount(accountId: Long) {
        prefs.setActiveAccountId(accountId)
    }

    override suspend fun signOutToSwitcher() {
        prefs.setActiveAccountId(null)
    }

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int,
        seedStarterDecks: Boolean
    ): AuthResult {
        val cleanName = displayName.trim()
        val cleanEmail = email.trim().lowercase()
        if (cleanName.isEmpty()) {
            return AuthResult.Error("Bitte gib deinen Namen ein.")
        }
        if (!PasswordHasher.isValidEmail(cleanEmail)) {
            return AuthResult.Error("Bitte gib eine gültige E-Mail-Adresse ein.")
        }
        if (password.length < 6) {
            return AuthResult.Error("Das Passwort muss mindestens 6 Zeichen lang sein.")
        }

        val existing = dao.getAccountByEmail(cleanEmail)
        if (existing != null) {
            return AuthResult.Error("Für diese E-Mail-Adresse existiert bereits ein Konto.")
        }

        val hashed = withContext(Dispatchers.Default) {
            PasswordHasher.hash(password)
        }

        val accountId = dao.insertAccount(
            AccountEntity(
                displayName = cleanName,
                handle = cleanEmail,
                email = cleanEmail,
                passwordHash = hashed.hashBase64,
                passwordSalt = hashed.saltBase64,
                targetLanguage = targetLanguage,
                dailyGoal = dailyGoal.coerceIn(5, 100),
                avatarColorIndex = avatarColorIndex
            )
        )

        if (seedStarterDecks) {
            val seeds = StarterDeckSeeder.getStarterDecks(targetLanguage)
            seeds.forEach { seed ->
                val deckId = dao.insertDeck(
                    StarterDeckSeeder.toDeckEntity(accountId, targetLanguage, seed)
                )
                dao.insertCards(
                    StarterDeckSeeder.toCardEntities(deckId, accountId, seed.cards)
                )
            }
        }

        prefs.setActiveAccountId(accountId)
        return AuthResult.Success(accountId)
    }

    override suspend fun loginWithEmail(
        email: String,
        password: String
    ): AuthResult {
        val cleanEmail = email.trim().lowercase()
        if (!PasswordHasher.isValidEmail(cleanEmail) || password.isEmpty()) {
            return AuthResult.Error("Bitte gib eine gültige E-Mail-Adresse und dein Passwort ein.")
        }

        val account = dao.getAccountByEmail(cleanEmail)
            ?: return AuthResult.Error("E-Mail oder Passwort ist ungültig.")

        val valid = withContext(Dispatchers.Default) {
            PasswordHasher.verify(password, account.passwordHash, account.passwordSalt)
        }
        if (!valid) {
            return AuthResult.Error("E-Mail oder Passwort ist ungültig.")
        }

        prefs.setActiveAccountId(account.id)
        return AuthResult.Success(account.id)
    }

    override suspend fun verifyAccountPassword(accountId: Long, password: String): Boolean {
        val account = dao.getAccountById(accountId) ?: return false
        if (account.passwordHash.isBlank()) return true
        return withContext(Dispatchers.Default) {
            PasswordHasher.verify(password, account.passwordHash, account.passwordSalt)
        }
    }

    override suspend fun updateAccountCredentials(
        accountId: Long,
        email: String,
        currentPassword: String?,
        newPassword: String
    ): AuthResult {
        val account = dao.getAccountById(accountId)
            ?: return AuthResult.Error("Konto wurde nicht gefunden.")
        val cleanEmail = email.trim().lowercase()
        if (!PasswordHasher.isValidEmail(cleanEmail)) {
            return AuthResult.Error("Bitte gib eine gültige E-Mail-Adresse ein.")
        }
        if (newPassword.length < 6) {
            return AuthResult.Error("Das neue Passwort muss mindestens 6 Zeichen lang sein.")
        }
        if (account.passwordHash.isNotBlank()) {
            val currentOk = withContext(Dispatchers.Default) {
                PasswordHasher.verify(currentPassword.orEmpty(), account.passwordHash, account.passwordSalt)
            }
            if (!currentOk) {
                return AuthResult.Error("Das aktuelle Passwort ist nicht korrekt.")
            }
        }
        val otherWithEmail = dao.getAccountByEmail(cleanEmail)
        if (otherWithEmail != null && otherWithEmail.id != accountId) {
            return AuthResult.Error("Diese E-Mail-Adresse wird bereits von einem anderen Konto verwendet.")
        }

        val hashed = withContext(Dispatchers.Default) {
            PasswordHasher.hash(newPassword)
        }
        dao.updateAccount(
            account.copy(
                email = cleanEmail,
                handle = cleanEmail,
                passwordHash = hashed.hashBase64,
                passwordSalt = hashed.saltBase64
            )
        )
        return AuthResult.Success(accountId)
    }

    override suspend fun createAccount(
        displayName: String,
        handle: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int,
        seedStarterDecks: Boolean
    ): Long {
        val normalizedHandle = handle.trim().ifEmpty {
            "@${displayName.trim().lowercase().replace(" ", "_")}"
        }
        val accountId = dao.insertAccount(
            AccountEntity(
                displayName = displayName.trim(),
                handle = normalizedHandle,
                targetLanguage = targetLanguage,
                dailyGoal = dailyGoal.coerceIn(5, 100),
                avatarColorIndex = avatarColorIndex
            )
        )

        if (seedStarterDecks) {
            val seeds = StarterDeckSeeder.getStarterDecks(targetLanguage)
            seeds.forEach { seed ->
                val deckId = dao.insertDeck(
                    StarterDeckSeeder.toDeckEntity(accountId, targetLanguage, seed)
                )
                dao.insertCards(
                    StarterDeckSeeder.toCardEntities(deckId, accountId, seed.cards)
                )
            }
        }

        prefs.setActiveAccountId(accountId)
        return accountId
    }

    override suspend fun updateAccountProfile(
        accountId: Long,
        displayName: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int
    ) {
        val current = dao.getAccountById(accountId) ?: return
        dao.updateAccount(
            current.copy(
                displayName = displayName.trim().ifEmpty { current.displayName },
                targetLanguage = targetLanguage,
                dailyGoal = dailyGoal.coerceIn(5, 100),
                avatarColorIndex = avatarColorIndex
            )
        )
    }

    override suspend fun deleteAccount(accountId: Long) {
        dao.deleteAccountById(accountId)
        prefs.setActiveAccountId(null)
    }

    override suspend fun createDeck(
        accountId: Long,
        title: String,
        description: String,
        targetLanguage: String,
        accentColorIndex: Int
    ): Long {
        return dao.insertDeck(
            DeckEntity(
                accountId = accountId,
                title = title.trim(),
                description = description.trim(),
                sourceLanguage = "Deutsch",
                targetLanguage = targetLanguage,
                accentColorIndex = accentColorIndex
            )
        )
    }

    override suspend fun deleteDeck(deckId: Long) {
        dao.deleteDeckById(deckId)
    }

    override suspend fun upsertCard(card: VocabCardEntity): Long {
        return dao.insertCard(card)
    }

    override suspend fun deleteCard(cardId: Long) {
        dao.deleteCardById(cardId)
    }

    override suspend fun getDueCardsForAccount(accountId: Long): List<VocabCardEntity> {
        return dao.getDueCardsForAccount(accountId, System.currentTimeMillis())
    }

    override suspend fun getDueCardsForDeck(deckId: Long): List<VocabCardEntity> {
        return dao.getDueCardsForDeck(deckId, System.currentTimeMillis())
    }

    override suspend fun getCardsForDeckOnce(deckId: Long): List<VocabCardEntity> {
        return dao.getCardsForDeckOnce(deckId)
    }

    override suspend fun getQuizCards(accountId: Long, deckId: Long?, limit: Int): List<VocabCardEntity> {
        val pool = if (deckId != null) {
            dao.getCardsForDeckOnce(deckId)
        } else {
            dao.getRandomCardsForAccount(accountId, limit.coerceAtLeast(10))
        }
        return pool.shuffled().take(limit)
    }

    override suspend fun getDistractorPool(accountId: Long): List<VocabCardEntity> {
        return dao.getRandomCardsForAccount(accountId, 40)
    }

    override suspend fun recordCardReview(card: VocabCardEntity, rating: ReviewRating): Int {
        val outcome = SpacedRepetitionEngine.evaluate(card, rating)
        dao.updateCard(outcome.updatedCard)
        return outcome.xpAwarded
    }

    override suspend fun completeStudySession(
        accountId: Long,
        deckTitle: String,
        mode: String,
        cardsReviewed: Int,
        correctCount: Int,
        xpEarned: Int
    ) {
        val now = System.currentTimeMillis()
        dao.insertSession(
            StudySessionEntity(
                accountId = accountId,
                deckTitle = deckTitle,
                mode = mode,
                cardsReviewed = cardsReviewed,
                correctCount = correctCount,
                xpEarned = xpEarned,
                completedAt = now
            )
        )

        val account = dao.getAccountById(accountId) ?: return
        val todayEpochDay = TimeUnit.MILLISECONDS.toDays(now)
        val newStreak = when {
            account.lastStudyEpochDay == todayEpochDay -> account.streakDays.coerceAtLeast(1)
            account.lastStudyEpochDay == todayEpochDay - 1L -> account.streakDays + 1
            else -> 1
        }
        val newTodayCount = if (account.lastStudyEpochDay == todayEpochDay) {
            account.todayReviewedCount + cardsReviewed
        } else {
            cardsReviewed
        }

        dao.updateAccount(
            account.copy(
                streakDays = newStreak,
                lastStudyEpochDay = todayEpochDay,
                todayReviewedCount = newTodayCount,
                totalXp = account.totalXp + xpEarned
            )
        )
    }
}
