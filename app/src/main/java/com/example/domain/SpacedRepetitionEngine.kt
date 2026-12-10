package com.example.domain

import com.example.data.model.VocabCard
import kotlin.math.max
import kotlin.math.roundToLong

enum class ReviewRating(val quality: Int, val label: String) {
    AGAIN(1, "Nochmal"),
    HARD(3, "Schwer"),
    GOOD(4, "Gut"),
    EASY(5, "Einfach")
}

object SpacedRepetitionEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val MINUTE_MS = 60L * 1000L

    data class ReviewOutcome(
        val updatedCard: VocabCard,
        val xpAwarded: Int
    )

    fun evaluate(
        card: VocabCard,
        rating: ReviewRating,
        nowMillis: Long = System.currentTimeMillis()
    ): ReviewOutcome {
        val q = rating.quality
        var ease = card.easeFactor.coerceIn(1.3, 5.0)
        var reps = card.repetitions
        val intervalDays: Long
        val nextReviewAt: Long

        if (rating == ReviewRating.AGAIN) {
            reps = 0L
            intervalDays = 0L
            nextReviewAt = nowMillis + 2L * MINUTE_MS
        } else {
            reps = (reps + 1L).coerceAtMost(10_000L)
            intervalDays = when (reps) {
                1L -> if (rating == ReviewRating.EASY) 3L else 1L
                2L -> if (rating == ReviewRating.HARD) 3L else if (rating == ReviewRating.EASY) 8L else 6L
                else -> {
                    val multiplier = when (rating) {
                        ReviewRating.HARD -> 0.8
                        ReviewRating.GOOD -> 1.0
                        ReviewRating.EASY -> 1.3
                        ReviewRating.AGAIN -> 1.0
                    }
                    max(1L, (card.intervalDays * ease * multiplier).roundToLong()).coerceAtMost(36_500L)
                }
            }
            nextReviewAt = nowMillis + intervalDays * DAY_MS
        }

        val delta = 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)
        ease = max(1.3, ease + delta).coerceAtMost(5.0)

        val wasCorrect = rating != ReviewRating.AGAIN
        val xp = when (rating) {
            ReviewRating.AGAIN -> 2
            ReviewRating.HARD -> 8
            ReviewRating.GOOD -> 12
            ReviewRating.EASY -> 16
        }

        val updated = card.copy(
            easeFactor = ease,
            intervalDays = intervalDays,
            repetitions = reps,
            nextReviewAt = nextReviewAt,
            lastReviewedAt = nowMillis,
            timesCorrect = card.timesCorrect + if (wasCorrect) 1L else 0L,
            timesIncorrect = card.timesIncorrect + if (!wasCorrect) 1L else 0L
        )

        return ReviewOutcome(updatedCard = updated, xpAwarded = xp)
    }

    fun previewIntervalLabel(card: VocabCard, rating: ReviewRating): String {
        if (rating == ReviewRating.AGAIN) return "< 2 Min"
        val preview = evaluate(card, rating, nowMillis = 0L).updatedCard
        val days = preview.intervalDays
        return when {
            days <= 0L -> "Heute"
            days == 1L -> "1 Tag"
            days < 30L -> "$days Tage"
            else -> {
                val months = days / 30L
                if (months == 1L) "1 Monat" else "$months Monate"
            }
        }
    }
}
