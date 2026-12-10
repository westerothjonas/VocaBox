package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountEntity
import com.example.data.local.DeckEntity
import com.example.data.local.DeckWithStats
import com.example.data.local.StudySessionEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.VocabCardEntity
import com.example.data.local.VocabDatabase
import com.example.data.repository.AuthResult
import com.example.data.repository.LocalRoomVocabRepository
import com.example.data.repository.VocabRepository
import com.example.domain.ReviewRating
import com.example.ui.theme.ThemeMode
import com.example.util.PronunciationHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AppStartupState {
    data object Loading : AppStartupState
    data object NeedsAccount : AppStartupState
    data class Ready(val account: AccountEntity) : AppStartupState
}

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

enum class QuizMode(val label: String, val subtitle: String) {
    MULTIPLE_CHOICE("Multiple Choice", "Wähle aus 4 Übersetzungen"),
    WRITING("Schreib-Training", "Tippe die passende Übersetzung")
}

data class QuizQuestion(
    val card: VocabCardEntity,
    val options: List<String>
)

data class QuizUiState(
    val isActive: Boolean = false,
    val mode: QuizMode = QuizMode.MULTIPLE_CHOICE,
    val deckTitle: String = "",
    val targetLanguage: String = "Englisch",
    val questions: List<QuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOption: String? = null,
    val writtenAnswer: String = "",
    val isAnswered: Boolean = false,
    val isLastCorrect: Boolean = false,
    val correctCount: Int = 0,
    val comboStreak: Int = 0,
    val bestCombo: Int = 0,
    val xpEarned: Int = 0,
    val isFinished: Boolean = false,
    val emptyMessage: String? = null
)

data class StudySessionUiState(
    val isActive: Boolean = false,
    val deckTitle: String = "",
    val targetLanguage: String = "Englisch",
    val queue: List<VocabCardEntity> = emptyList(),
    val currentIndex: Int = 0,
    val isFlipped: Boolean = false,
    val reviewedCount: Int = 0,
    val correctCount: Int = 0,
    val xpEarned: Int = 0,
    val isFinished: Boolean = false,
    val requeuedIds: Set<Long> = emptySet(),
    val isEmpty: Boolean = false
) {
    val currentCard: VocabCardEntity?
        get() = queue.getOrNull(currentIndex)
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VocabDatabase.getInstance(application)
    private val prefs = UserPreferencesDataStore(application)
    private val repository: VocabRepository = LocalRoomVocabRepository(database.vocabDao(), prefs)
    private val tts = PronunciationHelper(application)

    val activeAccountId: StateFlow<Long?> = repository.activeAccountId
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val themeMode: StateFlow<ThemeMode> = repository.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val allAccounts: StateFlow<List<AccountEntity>> = repository.observeAllAccounts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val startupState: StateFlow<AppStartupState> = combine(
        repository.activeAccountId,
        repository.observeAllAccounts()
    ) { id, accounts ->
        val matched = if (id == null) null else accounts.firstOrNull { it.id == id }
        if (matched != null) {
            AppStartupState.Ready(matched)
        } else {
            AppStartupState.NeedsAccount
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppStartupState.Loading)

    val activeAccount: StateFlow<AccountEntity?> = combine(
        activeAccountId,
        allAccounts
    ) { id, accounts ->
        if (id == null) null else accounts.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val decks: StateFlow<List<DeckWithStats>> = activeAccountId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeDecksWithStats(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCards: StateFlow<List<VocabCardEntity>> = activeAccountId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeAllCardsForAccount(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSessions: StateFlow<List<StudySessionEntity>> = activeAccountId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeRecentSessions(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _studyState = MutableStateFlow(StudySessionUiState())
    val studyState: StateFlow<StudySessionUiState> = _studyState.asStateFlow()

    private val _quizState = MutableStateFlow(QuizUiState())
    val quizState: StateFlow<QuizUiState> = _quizState.asStateFlow()

    fun observeDeck(deckId: Long): Flow<DeckEntity?> = repository.observeDeck(deckId)

    fun observeCardsInDeck(deckId: Long): Flow<List<VocabCardEntity>> = repository.observeCardsInDeck(deckId)

    fun speakWord(word: String, language: String) {
        tts.speak(word, language)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun clearAuthError() {
        _authState.update { it.copy(errorMessage = null) }
    }

    fun loginWithEmail(email: String, password: String) {
        if (_authState.value.isLoading) return
        viewModelScope.launch {
            _authState.value = AuthUiState(isLoading = true, errorMessage = null)
            when (val result = repository.loginWithEmail(email, password)) {
                is AuthResult.Success -> _authState.value = AuthUiState()
                is AuthResult.Error -> _authState.value = AuthUiState(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun registerWithEmail(
        displayName: String,
        email: String,
        password: String,
        confirmPassword: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int
    ) {
        if (_authState.value.isLoading) return
        if (password != confirmPassword) {
            _authState.value = AuthUiState(errorMessage = "Die Passwörter stimmen nicht überein.")
            return
        }
        viewModelScope.launch {
            _authState.value = AuthUiState(isLoading = true, errorMessage = null)
            val result = repository.registerWithEmail(
                displayName = displayName,
                email = email,
                password = password,
                targetLanguage = targetLanguage,
                dailyGoal = dailyGoal,
                avatarColorIndex = avatarColorIndex,
                seedStarterDecks = true
            )
            when (result) {
                is AuthResult.Success -> _authState.value = AuthUiState()
                is AuthResult.Error -> _authState.value = AuthUiState(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun switchAccountWithPassword(
        accountId: Long,
        password: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val valid = repository.verifyAccountPassword(accountId, password)
            if (valid) {
                repository.switchAccount(accountId)
            }
            onResult(valid)
        }
    }

    fun updateAccountCredentials(
        email: String,
        currentPassword: String?,
        newPassword: String,
        confirmPassword: String,
        onResult: (String?) -> Unit
    ) {
        val accountId = activeAccountId.value ?: return
        if (newPassword != confirmPassword) {
            onResult("Die neuen Passwörter stimmen nicht überein.")
            return
        }
        viewModelScope.launch {
            when (val result = repository.updateAccountCredentials(accountId, email, currentPassword, newPassword)) {
                is AuthResult.Success -> onResult(null)
                is AuthResult.Error -> onResult(result.message)
            }
        }
    }

    fun createAccount(
        displayName: String,
        handle: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int,
        onCreated: () -> Unit = {}
    ) {
        if (displayName.isBlank()) return
        viewModelScope.launch {
            repository.createAccount(
                displayName = displayName,
                handle = handle,
                targetLanguage = targetLanguage,
                dailyGoal = dailyGoal,
                avatarColorIndex = avatarColorIndex,
                seedStarterDecks = true
            )
            onCreated()
        }
    }

    fun switchAccount(accountId: Long, onSwitched: () -> Unit = {}) {
        viewModelScope.launch {
            _authState.value = AuthUiState()
            repository.switchAccount(accountId)
            onSwitched()
        }
    }

    fun signOutToSwitcher() {
        viewModelScope.launch {
            _authState.value = AuthUiState()
            repository.signOutToSwitcher()
        }
    }

    fun updateActiveProfile(
        displayName: String,
        targetLanguage: String,
        dailyGoal: Int,
        avatarColorIndex: Int
    ) {
        val accountId = activeAccountId.value ?: return
        viewModelScope.launch {
            repository.updateAccountProfile(
                accountId = accountId,
                displayName = displayName,
                targetLanguage = targetLanguage,
                dailyGoal = dailyGoal,
                avatarColorIndex = avatarColorIndex
            )
        }
    }

    fun deleteActiveAccount() {
        val accountId = activeAccountId.value ?: return
        viewModelScope.launch {
            repository.deleteAccount(accountId)
        }
    }

    fun createDeck(
        title: String,
        description: String,
        targetLanguage: String,
        accentColorIndex: Int
    ) {
        val accountId = activeAccountId.value ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.createDeck(
                accountId = accountId,
                title = title,
                description = description,
                targetLanguage = targetLanguage,
                accentColorIndex = accentColorIndex
            )
        }
    }

    fun deleteDeck(deckId: Long) {
        viewModelScope.launch {
            repository.deleteDeck(deckId)
        }
    }

    fun saveCard(
        existingCard: VocabCardEntity? = null,
        deckId: Long,
        word: String,
        translation: String,
        phonetic: String,
        partOfSpeech: String,
        exampleSentence: String,
        notes: String
    ) {
        val accountId = activeAccountId.value ?: return
        if (word.isBlank() || translation.isBlank()) return
        viewModelScope.launch {
            val entity = if (existingCard != null) {
                existingCard.copy(
                    word = word.trim(),
                    translation = translation.trim(),
                    phonetic = phonetic.trim(),
                    partOfSpeech = partOfSpeech.trim(),
                    exampleSentence = exampleSentence.trim(),
                    notes = notes.trim()
                )
            } else {
                VocabCardEntity(
                    deckId = deckId,
                    accountId = accountId,
                    word = word.trim(),
                    translation = translation.trim(),
                    phonetic = phonetic.trim(),
                    partOfSpeech = partOfSpeech.trim().ifEmpty { "Vokabel" },
                    exampleSentence = exampleSentence.trim(),
                    notes = notes.trim()
                )
            }
            repository.upsertCard(entity)
        }
    }

    fun deleteCard(cardId: Long) {
        viewModelScope.launch {
            repository.deleteCard(cardId)
        }
    }

    fun startStudySession(deckId: Long?, deckTitle: String, targetLanguage: String) {
        val accountId = activeAccountId.value ?: return
        viewModelScope.launch {
            val due = if (deckId != null) {
                val deckDue = repository.getDueCardsForDeck(deckId)
                if (deckDue.isNotEmpty()) deckDue else repository.getCardsForDeckOnce(deckId)
            } else {
                repository.getDueCardsForAccount(accountId)
            }

            if (due.isEmpty()) {
                _studyState.value = StudySessionUiState(
                    isActive = true,
                    deckTitle = deckTitle,
                    targetLanguage = targetLanguage,
                    isEmpty = true
                )
            } else {
                _studyState.value = StudySessionUiState(
                    isActive = true,
                    deckTitle = deckTitle,
                    targetLanguage = targetLanguage,
                    queue = due.take(20),
                    currentIndex = 0,
                    isFlipped = false
                )
            }
        }
    }

    fun flipStudyCard() {
        _studyState.update { state ->
            state.copy(isFlipped = !state.isFlipped)
        }
    }

    fun rateStudyCard(rating: ReviewRating) {
        val current = _studyState.value
        val card = current.currentCard ?: return
        val accountId = activeAccountId.value ?: return

        viewModelScope.launch {
            val xp = repository.recordCardReview(card, rating)
            val wasCorrect = rating != ReviewRating.AGAIN
            val shouldRequeue = rating == ReviewRating.AGAIN && card.id !in current.requeuedIds

            val updatedQueue = if (shouldRequeue) {
                current.queue + card.copy(
                    repetitions = 0,
                    intervalDays = 0
                )
            } else {
                current.queue
            }
            val updatedRequeued = if (shouldRequeue) current.requeuedIds + card.id else current.requeuedIds
            val nextIndex = current.currentIndex + 1
            val newReviewed = current.reviewedCount + 1
            val newCorrect = current.correctCount + if (wasCorrect) 1 else 0
            val newXp = current.xpEarned + xp
            val finished = nextIndex >= updatedQueue.size

            if (finished) {
                repository.completeStudySession(
                    accountId = accountId,
                    deckTitle = current.deckTitle,
                    mode = "FLASHCARDS",
                    cardsReviewed = newReviewed,
                    correctCount = newCorrect,
                    xpEarned = newXp
                )
            }

            _studyState.value = current.copy(
                queue = updatedQueue,
                currentIndex = nextIndex,
                isFlipped = false,
                reviewedCount = newReviewed,
                correctCount = newCorrect,
                xpEarned = newXp,
                requeuedIds = updatedRequeued,
                isFinished = finished
            )
        }
    }

    fun startQuiz(deckId: Long?, deckTitle: String, targetLanguage: String, mode: QuizMode) {
        val accountId = activeAccountId.value ?: return
        viewModelScope.launch {
            val quizCards = repository.getQuizCards(accountId, deckId, 8)
            if (quizCards.isEmpty()) {
                _quizState.value = QuizUiState(
                    isActive = true,
                    mode = mode,
                    deckTitle = deckTitle,
                    emptyMessage = "Dieses Deck enthält noch keine Vokabeln."
                )
                return@launch
            }

            val pool = repository.getDistractorPool(accountId)
            val allTranslations = pool.map { it.translation }.distinct()

            val questions = quizCards.map { card ->
                val distractors = allTranslations
                    .filter { !it.equals(card.translation, ignoreCase = true) }
                    .shuffled()
                    .take(3)
                val fallbackPool = listOf("Bewegung", "Nachricht", "Vertrauen", "Gelegenheit")
                    .filter { fb -> !fb.equals(card.translation, ignoreCase = true) && fb !in distractors }
                val options = (listOf(card.translation) + distractors + fallbackPool)
                    .distinct()
                    .take(4)
                    .shuffled()
                QuizQuestion(card = card, options = options)
            }

            _quizState.value = QuizUiState(
                isActive = true,
                mode = mode,
                deckTitle = deckTitle,
                targetLanguage = targetLanguage,
                questions = questions,
                currentIndex = 0
            )
        }
    }

    fun submitMultipleChoice(option: String) {
        val state = _quizState.value
        if (state.isAnswered) return
        val currentQ = state.questions.getOrNull(state.currentIndex) ?: return
        val correct = option.equals(currentQ.card.translation, ignoreCase = true)

        applyQuizAnswer(state, currentQ.card, correct, selectedOption = option)
    }

    fun updateWrittenAnswer(text: String) {
        _quizState.update { it.copy(writtenAnswer = text) }
    }

    fun submitWrittenAnswer() {
        val state = _quizState.value
        if (state.isAnswered) return
        val currentQ = state.questions.getOrNull(state.currentIndex) ?: return
        val userClean = state.writtenAnswer.trim().lowercase()
        if (userClean.isEmpty()) return

        val acceptedVariants = currentQ.card.translation
            .split("/", ",", ";")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() } + currentQ.card.translation.trim().lowercase()

        val correct = acceptedVariants.any { it == userClean }
        applyQuizAnswer(state, currentQ.card, correct, selectedOption = null)
    }

    private fun applyQuizAnswer(
        state: QuizUiState,
        card: VocabCardEntity,
        correct: Boolean,
        selectedOption: String?
    ) {
        val newCombo = if (correct) state.comboStreak + 1 else 0
        val newBestCombo = maxOf(state.bestCombo, newCombo)
        val bonus = if (correct) 10 + (newCombo.coerceAtMost(5) * 2) else 2

        viewModelScope.launch {
            repository.recordCardReview(
                card = card,
                rating = if (correct) ReviewRating.GOOD else ReviewRating.AGAIN
            )
        }

        _quizState.value = state.copy(
            selectedOption = selectedOption,
            isAnswered = true,
            isLastCorrect = correct,
            correctCount = state.correctCount + if (correct) 1 else 0,
            comboStreak = newCombo,
            bestCombo = newBestCombo,
            xpEarned = state.xpEarned + bonus
        )
    }

    fun nextQuizQuestion() {
        val state = _quizState.value
        val nextIndex = state.currentIndex + 1
        if (nextIndex >= state.questions.size) {
            val accountId = activeAccountId.value
            if (accountId != null) {
                viewModelScope.launch {
                    repository.completeStudySession(
                        accountId = accountId,
                        deckTitle = state.deckTitle,
                        mode = if (state.mode == QuizMode.MULTIPLE_CHOICE) "QUIZ_MC" else "QUIZ_WRITE",
                        cardsReviewed = state.questions.size,
                        correctCount = state.correctCount,
                        xpEarned = state.xpEarned
                    )
                }
            }
            _quizState.value = state.copy(isFinished = true)
        } else {
            _quizState.value = state.copy(
                currentIndex = nextIndex,
                selectedOption = null,
                writtenAnswer = "",
                isAnswered = false,
                isLastCorrect = false
            )
        }
    }

    fun resetQuiz() {
        _quizState.value = QuizUiState()
    }

    override fun onCleared() {
        tts.shutdown()
        super.onCleared()
    }
}
