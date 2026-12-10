package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabDao {

    // Accounts
    @Query("SELECT * FROM accounts ORDER BY createdAt ASC")
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :accountId")
    fun observeAccount(accountId: Long): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE id = :accountId")
    suspend fun getAccountById(accountId: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getAccountByEmail(email: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: Long)

    // Decks
    @Query(
        """
        SELECT d.id, d.accountId, d.title, d.description, d.sourceLanguage, d.targetLanguage,
               d.accentColorIndex, d.createdAt,
               COUNT(c.id) AS totalCards,
               SUM(CASE WHEN c.id IS NOT NULL AND c.nextReviewAt <= :now THEN 1 ELSE 0 END) AS dueCards,
               SUM(CASE WHEN c.id IS NOT NULL AND c.repetitions >= 3 AND c.intervalDays >= 6 THEN 1 ELSE 0 END) AS masteredCards
        FROM decks d
        LEFT JOIN vocab_cards c ON d.id = c.deckId
        WHERE d.accountId = :accountId
        GROUP BY d.id
        ORDER BY d.createdAt DESC
        """
    )
    fun observeDecksWithStats(accountId: Long, now: Long): Flow<List<DeckWithStats>>

    @Query("SELECT * FROM decks WHERE id = :deckId")
    fun observeDeck(deckId: Long): Flow<DeckEntity?>

    @Query("SELECT * FROM decks WHERE id = :deckId")
    suspend fun getDeckById(deckId: Long): DeckEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: DeckEntity): Long

    @Update
    suspend fun updateDeck(deck: DeckEntity)

    @Query("DELETE FROM decks WHERE id = :deckId")
    suspend fun deleteDeckById(deckId: Long)

    // Cards
    @Query("SELECT * FROM vocab_cards WHERE deckId = :deckId ORDER BY createdAt DESC")
    fun observeCardsInDeck(deckId: Long): Flow<List<VocabCardEntity>>

    @Query("SELECT * FROM vocab_cards WHERE accountId = :accountId ORDER BY createdAt DESC")
    fun observeAllCardsForAccount(accountId: Long): Flow<List<VocabCardEntity>>

    @Query("SELECT * FROM vocab_cards WHERE accountId = :accountId AND nextReviewAt <= :now ORDER BY nextReviewAt ASC")
    suspend fun getDueCardsForAccount(accountId: Long, now: Long): List<VocabCardEntity>

    @Query("SELECT * FROM vocab_cards WHERE deckId = :deckId AND nextReviewAt <= :now ORDER BY nextReviewAt ASC")
    suspend fun getDueCardsForDeck(deckId: Long, now: Long): List<VocabCardEntity>

    @Query("SELECT * FROM vocab_cards WHERE deckId = :deckId ORDER BY nextReviewAt ASC")
    suspend fun getCardsForDeckOnce(deckId: Long): List<VocabCardEntity>

    @Query("SELECT * FROM vocab_cards WHERE accountId = :accountId ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomCardsForAccount(accountId: Long, limit: Int): List<VocabCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: VocabCardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<VocabCardEntity>)

    @Update
    suspend fun updateCard(card: VocabCardEntity)

    @Query("DELETE FROM vocab_cards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: Long)

    // Sessions
    @Query("SELECT * FROM study_sessions WHERE accountId = :accountId ORDER BY completedAt DESC LIMIT 12")
    fun observeRecentSessions(accountId: Long): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySessionEntity): Long
}
