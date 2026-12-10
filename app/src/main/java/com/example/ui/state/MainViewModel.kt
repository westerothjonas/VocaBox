package com.example.ui.state

import com.example.data.model.DeckWithStats
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.example.data.model.VocabCard
import com.example.data.model.VocabDeck
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.FirestoreVocabRepository
import com.example.domain.ReviewRating
import com.example.ui.theme.ThemeMode
import com.example.util.PronunciationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class QuizMode(val label: String, val subtitle: String) {
    MULTIPLE_CHOICE("Multiple Choice", "Wähle aus 4 Übersetzungen"),
    WRITING("Schreib-Training", "Tippe die passende Übersetzung")
}

data class QuizQuestion(
    val card: VocabCard,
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
    val queue: List<VocabCard> = emptyList(),
    val currentIndex: Int = 0,
    val isFlipped: Boolean = false,
    val reviewedCount: Int = 0,
    val correctCount: Int = 0,
    val xpEarned: Int = 0,
    val isFinished: Boolean = false,
    val requeuedIds: Set<String> = emptySet(),
    val isEmpty: Boolean = false
) {
    val currentCard: VocabCard?
        get() = queue.getOrNull(currentIndex)
}

class MainViewModel(
    private val repository: FirestoreVocabRepository,
    private val prefs: UserPreferencesDataStore,
    private val tts: PronunciationHelper,
    val currentUserId: String,
    val initialGoogleName: String,
    val initialGoogleEmail: String
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val profileState: StateFlow<UiState<UserProfile?>> = repository
        .observeProfile(currentUserId)
        .asUiState("Profil konnte nicht geladen werden.")

    val decksState: StateFlow<UiState<List<VocabDeck>>> = repository
        .observeDecks(currentUserId)
        .asUiState("Decks konnten nicht geladen werden.")

    val allCardsState: StateFlow<UiState<List<VocabCard>>> = repository
        .observeAllCards(currentUserId)
        .asUiState("Vokabeln konnten nicht geladen werden.")

    val recentSessionsState: StateFlow<UiState<List<StudySession>>> = repository
        .observeRecentSessions(currentUserId)
        .asUiState("Lerneinheiten konnten nicht geladen werden.")

    val decksWithStats: StateFlow<List<DeckWithStats>> = combine(
        decksState,
        allCardsState
    ) { dState, cState ->
        val decks = (dState as? UiState.Success)?.data ?: emptyList()
        val cards = (cState as? UiState.Success)?.data ?: emptyList()
        val now = System.currentTimeMillis()
        val cardsByDeck = cards.groupBy { it.deckId }
        decks.map { deck ->
            val deckCards = cardsByDeck[deck.id].orEmpty()
            DeckWithStats(
                id = deck.id,
                userId = deck.userId,
                title = deck.title,
                description = deck.description,
                sourceLanguage = deck.sourceLanguage,
                targetLanguage = deck.targetLanguage,
                accentColorIndex = deck.accentColorIndex.toInt(),
                totalCards = deckCards.size,
                dueCards = deckCards.count { it.nextReviewAt <= now },
                masteredCards = deckCards.count { it.isMastered() }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allCards: StateFlow<List<VocabCard>> = allCardsState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val recentSessions: StateFlow<List<StudySession>> = recentSessionsState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _isCreatingProfile = MutableStateFlow(false)
    val isCreatingProfile: StateFlow<Boolean> = _isCreatingProfile.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    private val _studyState = MutableStateFlow(StudySessionUiState())
    val studyState: StateFlow<StudySessionUiState> = _studyState.asStateFlow()

    private val _quizState = MutableStateFlow(QuizUiState())
    val quizState: StateFlow<QuizUiState> = _quizState.asStateFlow()

    fun observeDeck(deckId: String): Flow<VocabDeck?> =
        repository.observeDeck(currentUserId, deckId).catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            handleFirestoreError(firestoreError ?: error, OperationType.GET, "users/$currentUserId/decks/$deckId")
            emit(null)
        }

    fun observeCardsInDeck(deckId: String): Flow<List<VocabCard>> =
        repository.observeCardsInDeck(currentUserId, deckId).catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            handleFirestoreError(firestoreError ?: error, OperationType.LIST, "users/$currentUserId/cards")
            emit(emptyList())
        }

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    fun speakWord(word: String, language: String) {
        tts.speak(word, language)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
        }
    }

    fun createProfile(
        displayName: String,
        dailyGoal: Int,
        avatarBase64: String
    ) {
        if (_isCreatingProfile.value) return
        viewModelScope.launch {
            _isCreatingProfile.value = true
            repository.createProfileAndSeedStarterDecks(
                displayName = displayName,
                email = initialGoogleEmail,
                dailyGoal = dailyGoal,
                avatarBase64 = avatarBase64
            ).onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Profil konnte nicht gespeichert werden."
            }
            _isCreatingProfile.value = false
        }
    }

    fun updateActiveProfile(
        displayName: String,
        dailyGoal: Int,
        avatarBase64: String
    ) {
        viewModelScope.launch {
            repository.updateProfile(
                displayName = displayName,
                dailyGoal = dailyGoal,
                avatarBase64 = avatarBase64
            ).onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Profil konnte nicht aktualisiert werden."
            }
        }
    }

    fun deleteActiveAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteUserAccountData()
                .onSuccess { onDeleted() }
                .onFailure { err ->
                    _uiMessage.value = err.localizedMessage ?: "Konto konnte nicht gelöscht werden."
                }
        }
    }

    fun createDeck(
        title: String,
        description: String,
        accentColorIndex: Int
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.createDeck(
                title = title,
                description = description,
                accentColorIndex = accentColorIndex
            ).onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Deck konnte nicht erstellt werden."
            }
        }
    }

    fun deleteDeck(deckId: String) {
        viewModelScope.launch {
            repository.deleteDeck(deckId).onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Deck konnte nicht gelöscht werden."
            }
        }
    }

    fun saveCard(
        existingCard: VocabCard? = null,
        deckId: String,
        word: String,
        translation: String,
        phonetic: String,
        partOfSpeech: String,
        exampleSentence: String,
        notes: String
    ) {
        if (word.isBlank() || translation.isBlank()) return
        viewModelScope.launch {
            repository.upsertCard(
                existingCard = existingCard,
                deckId = deckId,
                word = word,
                translation = translation,
                phonetic = phonetic,
                partOfSpeech = partOfSpeech,
                exampleSentence = exampleSentence,
                notes = notes
            ).onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Vokabel konnte nicht gespeichert werden."
            }
        }
    }

    fun deleteCard(cardId: String) {
        viewModelScope.launch {
            repository.deleteCard(cardId).onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Vokabel konnte nicht gelöscht werden."
            }
        }
    }

    fun startStudySession(deckId: String?, deckTitle: String, targetLanguage: String) {
        viewModelScope.launch {
            val result = if (deckId != null) {
                repository.getDueCardsForDeck(deckId)
            } else {
                repository.getDueCardsForAccount()
            }
            result.onSuccess { due ->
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
            }.onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Karten konnten nicht geladen werden."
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

        viewModelScope.launch {
            val xp = repository.recordCardReview(card, rating).getOrElse {
                when (rating) {
                    ReviewRating.AGAIN -> 2
                    ReviewRating.HARD -> 8
                    ReviewRating.GOOD -> 12
                    ReviewRating.EASY -> 16
                }
            }
            val wasCorrect = rating != ReviewRating.AGAIN
            val shouldRequeue = rating == ReviewRating.AGAIN && card.id !in current.requeuedIds

            val updatedQueue = if (shouldRequeue) {
                current.queue + card.copy(
                    repetitions = 0L,
                    intervalDays = 0L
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

    fun startQuiz(deckId: String?, deckTitle: String, targetLanguage: String, mode: QuizMode) {
        viewModelScope.launch {
            repository.getQuizCardsAndPool(deckId, 8).onSuccess { (quizCards, pool) ->
                if (quizCards.isEmpty()) {
                    _quizState.value = QuizUiState(
                        isActive = true,
                        mode = mode,
                        deckTitle = deckTitle,
                        emptyMessage = "Dieses Deck enthält noch keine Vokabeln."
                    )
                    return@onSuccess
                }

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
            }.onFailure { err ->
                _uiMessage.value = err.localizedMessage ?: "Quiz konnte nicht gestartet werden."
            }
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
        card: VocabCard,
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
            viewModelScope.launch {
                repository.completeStudySession(
                    deckTitle = state.deckTitle,
                    mode = if (state.mode == QuizMode.MULTIPLE_CHOICE) "QUIZ_MC" else "QUIZ_WRITE",
                    cardsReviewed = state.questions.size,
                    correctCount = state.correctCount,
                    xpEarned = state.xpEarned
                )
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

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    override fun onCleared() {
        tts.shutdown()
        super.onCleared()
    }
}
