package com.example.domain

import com.example.data.local.VocabCardEntity
import kotlin.math.max
import kotlin.math.roundToInt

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
        val updatedCard: VocabCardEntity,
        val xpAwarded: Int
    )

    fun evaluate(
        card: VocabCardEntity,
        rating: ReviewRating,
        nowMillis: Long = System.currentTimeMillis()
    ): ReviewOutcome {
        val q = rating.quality
        var ease = card.easeFactor
        var reps = card.repetitions
        val intervalDays: Int
        val nextReviewAt: Long

        if (rating == ReviewRating.AGAIN) {
            reps = 0
            intervalDays = 0
            nextReviewAt = nowMillis + 2L * MINUTE_MS
        } else {
            reps += 1
            intervalDays = when (reps) {
                1 -> if (rating == ReviewRating.EASY) 3 else 1
                2 -> if (rating == ReviewRating.HARD) 3 else if (rating == ReviewRating.EASY) 8 else 6
                else -> {
                    val multiplier = when (rating) {
                        ReviewRating.HARD -> 0.8
                        ReviewRating.GOOD -> 1.0
                        ReviewRating.EASY -> 1.3
                        ReviewRating.AGAIN -> 1.0
                    }
                    max(1, (card.intervalDays * ease * multiplier).roundToInt())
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
            timesCorrect = card.timesCorrect + if (wasCorrect) 1 else 0,
            timesIncorrect = card.timesIncorrect + if (!wasCorrect) 1 else 0
        )

        return ReviewOutcome(updatedCard = updated, xpAwarded = xp)
    }

    fun previewIntervalLabel(card: VocabCardEntity, rating: ReviewRating): String {
        if (rating == ReviewRating.AGAIN) return "< 2 Min"
        val preview = evaluate(card, rating, nowMillis = 0L).updatedCard
        val days = preview.intervalDays
        return when {
            days <= 0 -> "Heute"
            days == 1 -> "1 Tag"
            days < 30 -> "$days Tage"
            else -> {
                val months = days / 30
                if (months == 1) "1 Monat" else "$months Monate"
            }
        }
    }
}
