package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.example.data.model.VocabCard
import com.example.data.model.VocabDeck
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.ReviewRating
import com.example.domain.SpacedRepetitionEngine
import com.example.domain.StarterDeckSeeder
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

class FirestoreVocabRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Nutzer muss mit Google angemeldet sein.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun decksCol(uid: String) = userDoc(uid).collection("decks")
    private fun cardsCol(uid: String) = userDoc(uid).collection("cards")
    private fun sessionsCol(uid: String) = userDoc(uid).collection("sessions")

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeDecks(uid: String): Flow<List<VocabDeck>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/decks"
        emitAll(
            decksCol(uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VocabDeck::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeDeck(uid: String, deckId: String): Flow<VocabDeck?> = flow {
        if (uid.isBlank() || deckId.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid/decks/$deckId"
        emitAll(
            decksCol(uid).document(deckId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(VocabDeck::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeAllCards(uid: String): Flow<List<VocabCard>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/cards"
        emitAll(
            cardsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VocabCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCardsInDeck(uid: String, deckId: String): Flow<List<VocabCard>> = flow {
        if (uid.isBlank() || deckId.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/cards"
        emitAll(
            cardsCol(uid)
                .whereEqualTo("deckId", deckId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VocabCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRecentSessions(uid: String): Flow<List<StudySession>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/sessions"
        emitAll(
            sessionsCol(uid)
                .orderBy("completedAt", Query.Direction.DESCENDING)
                .limit(15)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StudySession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createProfileAndSeedStarterDecks(
        displayName: String,
        email: String,
        dailyGoal: Int,
        avatarBase64: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanName = displayName.trim().take(40)
            require(cleanName.isNotEmpty()) { "Bitte gib einen Nickname ein." }
            val safeGoal = dailyGoal.coerceIn(5, 100).toLong()
            val safeAvatar = avatarBase64.takeIf { it.length <= 60_000 }.orEmpty()
            val cleanEmail = email.trim().take(254)

            val batch = db.batch()
            val profilePayload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "email" to cleanEmail,
                "nativeLanguage" to "Deutsch",
                "targetLanguage" to "Englisch",
                "dailyGoal" to safeGoal,
                "streakDays" to 0L,
                "lastStudyEpochDay" to 0L,
                "todayReviewedCount" to 0L,
                "totalXp" to 0L,
                "avatarBase64" to safeAvatar,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(userDoc(uid), profilePayload)

            StarterDeckSeeder.getStarterDecks().forEach { seedDeck ->
                val deckRef = decksCol(uid).document()
                batch.set(deckRef, StarterDeckSeeder.toDeckPayload(uid, seedDeck))
                seedDeck.cards.forEach { seedCard ->
                    val cardRef = cardsCol(uid).document()
                    batch.set(cardRef, StarterDeckSeeder.toCardPayload(uid, deckRef.id, seedCard))
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        dailyGoal: Int,
        avatarBase64: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanName = displayName.trim().take(40)
            require(cleanName.isNotEmpty()) { "Bitte gib einen Nickname ein." }
            val safeGoal = dailyGoal.coerceIn(5, 100).toLong()
            val safeAvatar = avatarBase64.takeIf { it.length <= 60_000 }.orEmpty()

            userDoc(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "dailyGoal" to safeGoal,
                    "avatarBase64" to safeAvatar,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createDeck(
        title: String,
        description: String,
        accentColorIndex: Int
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/decks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Deck-Titel darf nicht leer sein." }
            val deckRef = decksCol(uid).document()
            docPath = deckRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "description" to description.trim().take(240),
                "sourceLanguage" to "Deutsch",
                "targetLanguage" to "Englisch",
                "accentColorIndex" to accentColorIndex.coerceIn(0, 10).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            deckRef.set(payload).await()
            Result.success(deckRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDeck(deckId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/decks/$deckId"
        return try {
            val uid = requireUserId()
            require(deckId.isNotBlank()) { "Ungültige Deck-ID." }
            val deckRef = decksCol(uid).document(deckId)
            docPath = deckRef.path

            val cardSnapshots = cardsCol(uid)
                .whereEqualTo("deckId", deckId)
                .get()
                .await()

            val refsToDelete = cardSnapshots.documents.map { it.reference } + deckRef
            commitDeletesInChunks(refsToDelete)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCard(
        existingCard: VocabCard?,
        deckId: String,
        word: String,
        translation: String,
        phonetic: String,
        partOfSpeech: String,
        exampleSentence: String,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cards"
        return try {
            val uid = requireUserId()
            val cleanWord = word.trim().take(120)
            val cleanTranslation = translation.trim().take(200)
            require(cleanWord.isNotEmpty() && cleanTranslation.isNotEmpty()) {
                "Vokabel und Übersetzung dürfen nicht leer sein."
            }
            val cleanPhonetic = phonetic.trim().take(120)
            val cleanPos = partOfSpeech.trim().ifEmpty { "Nomen" }.take(40)
            val cleanExample = exampleSentence.trim().take(300)
            val cleanNotes = notes.trim().take(300)

            if (existingCard != null && existingCard.id.isNotBlank()) {
                val cardRef = cardsCol(uid).document(existingCard.id)
                docPath = cardRef.path
                cardRef.update(
                    mapOf(
                        "word" to cleanWord,
                        "translation" to cleanTranslation,
                        "phonetic" to cleanPhonetic,
                        "partOfSpeech" to cleanPos,
                        "exampleSentence" to cleanExample,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                require(deckId.isNotBlank()) { "Ungültige Deck-ID." }
                val cardRef = cardsCol(uid).document()
                docPath = cardRef.path
                cardRef.set(
                    mapOf(
                        "userId" to uid,
                        "deckId" to deckId,
                        "word" to cleanWord,
                        "translation" to cleanTranslation,
                        "phonetic" to cleanPhonetic,
                        "partOfSpeech" to cleanPos,
                        "exampleSentence" to cleanExample,
                        "notes" to cleanNotes,
                        "easeFactor" to 2.5,
                        "intervalDays" to 0L,
                        "repetitions" to 0L,
                        "nextReviewAt" to 0L,
                        "lastReviewedAt" to 0L,
                        "timesCorrect" to 0L,
                        "timesIncorrect" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingCard == null) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteCard(cardId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cards/$cardId"
        return try {
            val uid = requireUserId()
            require(cardId.isNotBlank()) { "Ungültige Karten-ID." }
            val cardRef = cardsCol(uid).document(cardId)
            docPath = cardRef.path
            cardRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getDueCardsForDeck(deckId: String): Result<List<VocabCard>> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cards"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/cards"
            val now = System.currentTimeMillis()
            val cards = cardsCol(uid)
                .whereEqualTo("deckId", deckId)
                .get()
                .await()
                .toObjects(VocabCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val due = cards.filter { it.nextReviewAt <= now }.sortedBy { it.nextReviewAt }
            Result.success(if (due.isNotEmpty()) due else cards)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun getDueCardsForAccount(): Result<List<VocabCard>> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cards"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/cards"
            val now = System.currentTimeMillis()
            val cards = cardsCol(uid)
                .get()
                .await()
                .toObjects(VocabCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(cards.filter { it.nextReviewAt <= now }.sortedBy { it.nextReviewAt })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun getQuizCardsAndPool(deckId: String?, limit: Int = 8): Result<Pair<List<VocabCard>, List<VocabCard>>> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cards"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/cards"
            val allCards = cardsCol(uid)
                .get()
                .await()
                .toObjects(VocabCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val selected = if (deckId != null) {
                allCards.filter { it.deckId == deckId }
            } else {
                allCards
            }.shuffled().take(limit)
            Result.success(selected to allCards)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordCardReview(card: VocabCard, rating: ReviewRating): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cards/${card.id}"
        return try {
            val uid = requireUserId()
            require(card.id.isNotBlank()) { "Ungültige Karten-ID." }
            val cardRef = cardsCol(uid).document(card.id)
            docPath = cardRef.path

            val outcome = SpacedRepetitionEngine.evaluate(card, rating)
            val updated = outcome.updatedCard
            cardRef.update(
                mapOf(
                    "easeFactor" to updated.easeFactor,
                    "intervalDays" to updated.intervalDays,
                    "repetitions" to updated.repetitions,
                    "nextReviewAt" to updated.nextReviewAt,
                    "lastReviewedAt" to updated.lastReviewedAt,
                    "timesCorrect" to updated.timesCorrect,
                    "timesIncorrect" to updated.timesIncorrect,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(outcome.xpAwarded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeStudySession(
        deckTitle: String,
        mode: String,
        cardsReviewed: Int,
        correctCount: Int,
        xpEarned: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = userDoc(uid)
            docPath = userRef.path

            val profileSnap = userRef.get().await()
            val profile = profileSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Profil nicht gefunden."))

            val cleanTitle = deckTitle.trim().ifEmpty { "Lernrunde" }.take(80)
            val validMode = if (mode in setOf("FLASHCARDS", "QUIZ_MC", "QUIZ_WRITE")) mode else "FLASHCARDS"
            val safeReviewed = cardsReviewed.coerceIn(0, 500).toLong()
            val safeCorrect = correctCount.coerceIn(0, safeReviewed.toInt()).toLong()
            val safeXp = xpEarned.coerceIn(0, 10_000).toLong()

            val todayEpoch = LocalDate.now().toEpochDay()
            val isSameDay = profile.lastStudyEpochDay == todayEpoch
            val isConsecutiveDay = profile.lastStudyEpochDay == todayEpoch - 1L
            val newStreak = when {
                isSameDay -> profile.streakDays.coerceAtLeast(1L)
                isConsecutiveDay -> (profile.streakDays + 1L).coerceAtMost(100_000L)
                else -> 1L
            }
            val newTodayCount = (if (isSameDay) {
                profile.todayReviewedCount + safeReviewed
            } else {
                safeReviewed
            }).coerceIn(0L, 10_000L)
            val newTotalXp = (profile.totalXp + safeXp).coerceAtLeast(0L)

            val batch = db.batch()
            val sessionRef = sessionsCol(uid).document()
            batch.set(
                sessionRef,
                mapOf(
                    "userId" to uid,
                    "deckTitle" to cleanTitle,
                    "mode" to validMode,
                    "cardsReviewed" to safeReviewed,
                    "correctCount" to safeCorrect,
                    "xpEarned" to safeXp,
                    "completedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "streakDays" to newStreak,
                    "lastStudyEpochDay" to todayEpoch,
                    "todayReviewedCount" to newTodayCount,
                    "totalXp" to newTotalXp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountData(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cards = cardsCol(uid).get().await().documents.map { it.reference }
            val decks = decksCol(uid).get().await().documents.map { it.reference }
            val sessions = sessionsCol(uid).get().await().documents.map { it.reference }
            commitDeletesInChunks(cards + decks + sessions + userDoc(uid))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun commitDeletesInChunks(refs: List<DocumentReference>) {
        refs.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
