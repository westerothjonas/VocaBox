package com.example.domain

import com.google.firebase.firestore.FieldValue

object StarterDeckSeeder {

    data class SeedCard(
        val word: String,
        val translation: String,
        val phonetic: String,
        val partOfSpeech: String,
        val exampleSentence: String
    )

    data class SeedDeck(
        val title: String,
        val description: String,
        val accentColorIndex: Long,
        val cards: List<SeedCard>
    )

    fun getStarterDecks(): List<SeedDeck> = englishDecks()

    fun toDeckPayload(userId: String, seed: SeedDeck): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to seed.title.take(80),
        "description" to seed.description.take(240),
        "sourceLanguage" to "Deutsch",
        "targetLanguage" to "Englisch",
        "accentColorIndex" to seed.accentColorIndex.coerceIn(0L, 10L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toCardPayload(
        userId: String,
        deckId: String,
        card: SeedCard
    ): Map<String, Any> = mapOf(
        "userId" to userId,
        "deckId" to deckId,
        "word" to card.word.take(120),
        "translation" to card.translation.take(200),
        "phonetic" to card.phonetic.take(120),
        "partOfSpeech" to card.partOfSpeech.take(40),
        "exampleSentence" to card.exampleSentence.take(300),
        "notes" to "",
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

    private fun englishDecks() = listOf(
        SeedDeck(
            title = "Alltag & Reisen",
            description = "Wichtige Ausdrücke für unterwegs, Gespräche und den Alltag",
            accentColorIndex = 0L,
            cards = listOf(
                SeedCard("itinerary", "Reiseplan / Reiseroute", "/aɪˈtɪn.ə.rer.i/", "Nomen", "Let's review our itinerary before boarding."),
                SeedCard("serendipity", "glücklicher Zufall", "/ˌser.ənˈdɪp.ə.ti/", "Nomen", "Finding that quiet café was pure serendipity."),
                SeedCard("accommodate", "unterbringen / entgegenkommen", "/əˈkɒm.ə.deɪt/", "Verb", "The hotel can accommodate up to eighty guests."),
                SeedCard("commute", "pendeln / Arbeitsweg", "/kəˈmjuːt/", "Verb", "My morning commute takes twenty minutes by train."),
                SeedCard("reliable", "zuverlässig", "/rɪˈlaɪ.ə.bəl/", "Adjektiv", "The regional express is usually very reliable."),
                SeedCard("hospitality", "Gastfreundschaft", "/ˌhɒs.pɪˈtæl.ə.ti/", "Nomen", "We were touched by their warm hospitality."),
                SeedCard("adjacent", "angrenzend / benachbart", "/əˈdʒeɪ.sənt/", "Adjektiv", "Our room is adjacent to the rooftop garden."),
                SeedCard("hesitate", "zögern", "/ˈhez.ɪ.teɪt/", "Verb", "Please do not hesitate to ask for directions.")
            )
        ),
        SeedDeck(
            title = "Business & Fokus",
            description = "Präzises Vokabular für Meetings, Produktarbeit und Kommunikation",
            accentColorIndex = 1L,
            cards = listOf(
                SeedCard("feasible", "machbar / realisierbar", "/ˈfiː.zə.bəl/", "Adjektiv", "Is this timeline feasible for the whole team?"),
                SeedCard("consensus", "Einigkeit / Konsens", "/kənˈsen.səs/", "Nomen", "After a long debate, we reached a consensus."),
                SeedCard("streamline", "verschlanken / optimieren", "/ˈstriːm.laɪn/", "Verb", "We want to streamline the onboarding flow."),
                SeedCard("milestone", "Meilenstein", "/ˈmaɪl.stəʊn/", "Nomen", "Shipping the beta was a major milestone."),
                SeedCard("leverage", "nutzen / gezielt einsetzen", "/ˈlev.ər.ɪdʒ/", "Verb", "Let's leverage existing insights for the redesign."),
                SeedCard("resilient", "widerstandsfähig", "/rɪˈzɪl.i.ənt/", "Adjektiv", "A resilient system recovers gracefully from errors.")
            )
        ),
        SeedDeck(
            title = "Redewendungen",
            description = "Lebendige Idiome für natürliches Sprachgefühl",
            accentColorIndex = 2L,
            cards = listOf(
                SeedCard("break the ice", "das Eis brechen", "Idiom", "Ausdruck", "A quick warm-up game helped break the ice."),
                SeedCard("on the same page", "sich einig sein", "Idiom", "Ausdruck", "Let's sync briefly so we're on the same page."),
                SeedCard("call it a day", "Feierabend machen", "Idiom", "Ausdruck", "We solved the tricky bug—let's call it a day."),
                SeedCard("cut corners", "an der falschen Stelle sparen", "Idiom", "Ausdruck", "Quality matters, so we never cut corners.")
            )
        )
    )
}
