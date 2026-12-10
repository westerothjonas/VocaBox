package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val nativeLanguage: String = "Deutsch",
    val targetLanguage: String = "Englisch",
    val dailyGoal: Long = 15L,
    val streakDays: Long = 0L,
    val lastStudyEpochDay: Long = 0L,
    val todayReviewedCount: Long = 0L,
    val totalXp: Long = 0L,
    val avatarBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VocabDeck(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val sourceLanguage: String = "Deutsch",
    val targetLanguage: String = "Englisch",
    val accentColorIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VocabCard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deckId: String = "",
    val word: String = "",
    val translation: String = "",
    val phonetic: String = "",
    val partOfSpeech: String = "Nomen",
    val exampleSentence: String = "",
    val notes: String = "",
    val easeFactor: Double = 2.5,
    val intervalDays: Long = 0L,
    val repetitions: Long = 0L,
    val nextReviewAt: Long = 0L,
    val lastReviewedAt: Long = 0L,
    val timesCorrect: Long = 0L,
    val timesIncorrect: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isMastered(): Boolean = repetitions >= 3L && intervalDays >= 6L
}

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deckTitle: String = "",
    val mode: String = "FLASHCARDS",
    val cardsReviewed: Long = 0L,
    val correctCount: Long = 0L,
    val xpEarned: Long = 0L,
    @ServerTimestamp val completedAt: Timestamp? = null
)

data class DeckWithStats(
    val id: String,
    val userId: String,
    val title: String,
    val description: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val accentColorIndex: Int,
    val totalCards: Int,
    val dueCards: Int,
    val masteredCards: Int
)
