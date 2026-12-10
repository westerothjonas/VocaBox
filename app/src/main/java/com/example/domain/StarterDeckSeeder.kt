package com.example.domain

import com.example.data.local.DeckEntity
import com.example.data.local.VocabCardEntity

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
        val accentColorIndex: Int,
        val cards: List<SeedCard>
    )

    fun getStarterDecks(targetLanguage: String): List<SeedDeck> {
        return when (targetLanguage) {
            "Spanisch" -> spanishDecks()
            "Französisch" -> frenchDecks()
            "Japanisch" -> japaneseDecks()
            else -> englishDecks()
        }
    }

    fun toDeckEntity(
        accountId: Long,
        targetLanguage: String,
        seed: SeedDeck
    ): DeckEntity = DeckEntity(
        accountId = accountId,
        title = seed.title,
        description = seed.description,
        sourceLanguage = "Deutsch",
        targetLanguage = targetLanguage,
        accentColorIndex = seed.accentColorIndex
    )

    fun toCardEntities(
        deckId: Long,
        accountId: Long,
        cards: List<SeedCard>
    ): List<VocabCardEntity> = cards.map { card ->
        VocabCardEntity(
            deckId = deckId,
            accountId = accountId,
            word = card.word,
            translation = card.translation,
            phonetic = card.phonetic,
            partOfSpeech = card.partOfSpeech,
            exampleSentence = card.exampleSentence
        )
    }

    private fun englishDecks() = listOf(
        SeedDeck(
            title = "Alltag & Reisen",
            description = "Wichtige Ausdrücke für unterwegs, Gespräche und den Alltag",
            accentColorIndex = 0,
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
            accentColorIndex = 1,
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
            accentColorIndex = 2,
            cards = listOf(
                SeedCard("break the ice", "das Eis brechen", "Idiom", "Ausdruck", "A quick warm-up game helped break the ice."),
                SeedCard("on the same page", "sich einig sein", "Idiom", "Ausdruck", "Let's sync briefly so we're on the same page."),
                SeedCard("call it a day", "Feierabend machen", "Idiom", "Ausdruck", "We solved the tricky bug—let's call it a day."),
                SeedCard("cut corners", "an der falschen Stelle sparen", "Idiom", "Ausdruck", "Quality matters, so we never cut corners.")
            )
        )
    )

    private fun spanishDecks() = listOf(
        SeedDeck(
            title = "Alltag & Café",
            description = "Freundliche Gespräche, Bestellungen und Alltagssituationen",
            accentColorIndex = 1,
            cards = listOf(
                SeedCard("madrugada", "früher Morgen / Morgengrauen", "/ma.ðɾuˈɣa.ða/", "Nomen", "Salimos de madrugada para evitar el tráfico."),
                SeedCard("sobremesa", "gemütliches Beisammensein nach dem Essen", "/so.βɾeˈme.sa/", "Nomen", "La sobremesa duró casi dos horas."),
                SeedCard("aprovechar", "nutzen / auskosten", "/a.pɾo.βeˈtʃaɾ/", "Verb", "Hay que aprovechar el buen tiempo hoy."),
                SeedCard("cotidiano", "alltäglich", "/ko.tiˈðja.no/", "Adjektiv", "Disfruto de los pequeños momentos cotidianos."),
                SeedCard("amable", "freundlich / höflich", "/aˈma.βle/", "Adjektiv", "El camarero fue muy amable con nosotros."),
                SeedCard("alojamiento", "Unterkunft", "/a.lo.xaˈmjen.to/", "Nomen", "Reservamos un alojamiento cerca del centro.")
            )
        ),
        SeedDeck(
            title = "Unterwegs & Kultur",
            description = "Nützliche Wörter für Reisen und Entdeckungen",
            accentColorIndex = 0,
            cards = listOf(
                SeedCard("itinerario", "Reiseroute", "/i.ti.neˈɾa.ɾjo/", "Nomen", "Preparamos el itinerario para el fin de semana."),
                SeedCard("imprescindible", "unverzichtbar", "/im.pɾes.θinˈdi.βle/", "Adjektiv", "Un buen mapa es imprescindible en la montaña."),
                SeedCard("atardecer", "Sonnenuntergang", "/a.taɾ.ðeˈθeɾ/", "Nomen", "Vimos el atardecer desde el mirador."),
                SeedCard("desayuno", "Frühstück", "/de.saˈʝu.no/", "Nomen", "El desayuno incluye fruta fresca y café.")
            )
        )
    )

    private fun frenchDecks() = listOf(
        SeedDeck(
            title = "Alltag & Bistro",
            description = "Typische Ausdrücke für Gespräche und Alltag in Frankreich",
            accentColorIndex = 0,
            cards = listOf(
                SeedCard("flâner", "schlendern / bummeln", "/flɑ.ne/", "Verb", "J'aime flâner le long de la rivière."),
                SeedCard("quotidien", "Alltag / täglich", "/kɔ.ti.djɛ̃/", "Nomen", "La lecture fait partie de mon quotidien."),
                SeedCard("chaleureux", "herzlich / warm", "/ʃa.lœ.ʁø/", "Adjektiv", "Nous avons reçu un accueil très chaleureux."),
                SeedCard("épanoui", "aufgeblüht / erfüllt", "/e.pa.nwi/", "Adjektiv", "Elle semble vraiment épanouie dans son travail."),
                SeedCard("rendez-vous", "Treffen / Termin", "/ʁɑ̃.de.vu/", "Nomen", "J'ai un rendez-vous à quinze heures."),
                SeedCard("savoureux", "schmackhaft / köstlich", "/sa.vu.ʁø/", "Adjektiv", "Ce plat est particulièrement savoureux.")
            )
        ),
        SeedDeck(
            title = "Kultur & Ideen",
            description = "Ausdrucksstarke Begriffe für Diskussionen",
            accentColorIndex = 3,
            cards = listOf(
                SeedCard("nuance", "Feinheit / Nuance", "/ny.ɑ̃s/", "Nomen", "Il faut comprendre chaque nuance du texte."),
                SeedCard("pertinent", "treffend / relevant", "/pɛʁ.ti.nɑ̃/", "Adjektiv", "C'est une remarque très pertinente."),
                SeedCard("démarche", "Vorgehensweise / Schritt", "/de.maʁʃ/", "Nomen", "Votre démarche est claire et structurée."),
                SeedCard("fiable", "zuverlässig", "/fjabl/", "Adjektiv", "Cette source d'information est tout à fait fiable.")
            )
        )
    )

    private fun japaneseDecks() = listOf(
        SeedDeck(
            title = "Alltag & Höflichkeit",
            description = "Grundlegende Vokabeln mit Umschrift für den Einstieg",
            accentColorIndex = 2,
            cards = listOf(
                SeedCard("木漏れ日 (こもれび)", "Sonnenlicht durch Blätter", "komorebi", "Nomen", "森の中で木漏れ日がとてもきれいです。"),
                SeedCard("約束 (やくそく)", "Versprechen / Verabredung", "yakusoku", "Nomen", "明日の午後に友達と約束があります。"),
                SeedCard("準備 (じゅんび)", "Vorbereitung", "junbi", "Nomen", "旅行の準備はもう終わりましたか。"),
                SeedCard("丁寧 (ていねい)", "höflich / sorgfältig", "teinei", "Adjektiv", "スタッフはとても丁寧に対応してくれました。"),
                SeedCard("振り返る (ふりかえる)", "zurückblicken / reflektieren", "furikaeru", "Verb", "一日の終わりに学んだことを振り返る。"),
                SeedCard("安心 (あんしん)", "Erleichterung / Beruhigung", "anshin", "Nomen", "無事に着いたと聞いて安心しました。")
            )
        )
    )
}
