package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "accounts",
    indices = [Index("email")]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val handle: String,
    val email: String = "",
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val nativeLanguage: String = "Deutsch",
    val targetLanguage: String = "Englisch",
    val dailyGoal: Int = 15,
    val streakDays: Int = 0,
    val lastStudyEpochDay: Long = 0L,
    val todayReviewedCount: Int = 0,
    val totalXp: Int = 0,
    val avatarColorIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "decks",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("accountId")]
)
data class DeckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val title: String,
    val description: String = "",
    val sourceLanguage: String = "Deutsch",
    val targetLanguage: String = "Englisch",
    val accentColorIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vocab_cards",
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("deckId"), Index("accountId"), Index("nextReviewAt")]
)
data class VocabCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val accountId: Long,
    val word: String,
    val translation: String,
    val phonetic: String = "",
    val partOfSpeech: String = "Nomen",
    val exampleSentence: String = "",
    val notes: String = "",
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewAt: Long = System.currentTimeMillis(),
    val lastReviewedAt: Long? = null,
    val timesCorrect: Int = 0,
    val timesIncorrect: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isMastered: Boolean
        get() = repetitions >= 3 && intervalDays >= 6
}

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("accountId"), Index("completedAt")]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val deckTitle: String,
    val mode: String, // "FLASHCARDS", "QUIZ_MC", "QUIZ_WRITE"
    val cardsReviewed: Int,
    val correctCount: Int,
    val xpEarned: Int,
    val completedAt: Long = System.currentTimeMillis()
)

data class DeckWithStats(
    val id: Long,
    val accountId: Long,
    val title: String,
    val description: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val accentColorIndex: Int,
    val createdAt: Long,
    val totalCards: Int,
    val dueCards: Int,
    val masteredCards: Int
)
