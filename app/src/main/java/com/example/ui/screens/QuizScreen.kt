package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeckWithStats
import com.example.ui.components.AsyncDrawableImage
import com.example.ui.state.QuizMode
import com.example.ui.state.QuizUiState

@Composable
fun QuizScreen(
    decks: List<DeckWithStats>,
    defaultLanguage: String,
    quizState: QuizUiState,
    onStartQuiz: (deckId: String?, deckTitle: String, targetLanguage: String, mode: QuizMode) -> Unit,
    onSelectOption: (String) -> Unit,
    onUpdateWrittenAnswer: (String) -> Unit,
    onSubmitWrittenAnswer: () -> Unit,
    onNextQuestion: () -> Unit,
    onResetQuiz: () -> Unit,
    onSpeakWord: (String, String) -> Unit
) {
    BackHandler(enabled = quizState.isActive) {
        onResetQuiz()
    }

    var selectedMode by remember { mutableStateOf(QuizMode.MULTIPLE_CHOICE) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        if (!quizState.isActive) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = "Quiz-Training",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Teste dein aktives Wissen mit Tempo und Kombo-Punkten.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuizMode.entries.forEach { mode ->
                            val isSelected = selectedMode == mode
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedMode = mode }
                                    .testTag("quiz_mode_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                ),
                                border = if (isSelected) {
                                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (mode == QuizMode.MULTIPLE_CHOICE) {
                                            Icons.Rounded.GridView
                                        } else {
                                            Icons.Rounded.EditNote
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    val totalCards = decks.sumOf { it.totalCards }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = totalCards > 0) {
                                onStartQuiz(null, "Gemischtes Quiz", defaultLanguage, selectedMode)
                            }
                            .testTag("quiz_all_decks_button"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Alle Decks gemischt",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = "$totalCards verfügbare Vokabeln",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Oder nach Deck wählen",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                items(decks.filter { it.totalCards > 0 }, key = { it.id }) { deck ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onStartQuiz(deck.id, deck.title, deck.targetLanguage, selectedMode)
                            }
                            .testTag("quiz_deck_${deck.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = deck.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${deck.totalCards} Vokabeln • ${deck.targetLanguage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        } else if (quizState.emptyMessage != null) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = quizState.emptyMessage,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onResetQuiz, modifier = Modifier.height(48.dp)) {
                    Text("Zurück")
                }
            }
        } else if (quizState.isFinished) {
            val total = quizState.questions.size.coerceAtLeast(1)
            val accuracy = (quizState.correctCount * 100) / total

            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AsyncDrawableImage(
                    resId = R.drawable.img_trophy_mastery,
                    contentDescription = stringResource(R.string.cd_trophy_mastery),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(150.dp)
                        .clip(RoundedCornerShape(26.dp))
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Quiz abgeschlossen!",
                    style = MaterialTheme.typography.headlineLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${quizState.correctCount} von $total richtig ($accuracy%) • Beste Serie: ${quizState.bestCombo}x",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "+${quizState.xpEarned} XP erhalten",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(28.dp))
                Button(
                    onClick = onResetQuiz,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("quiz_done_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Neues Quiz starten")
                }
            }
        } else {
            val question = quizState.questions.getOrNull(quizState.currentIndex)
            val total = quizState.questions.size.coerceAtLeast(1)
            val progress = (quizState.currentIndex.toFloat() / total.toFloat()).coerceIn(0f, 1f)

            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Frage ${quizState.currentIndex + 1} / $total",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (quizState.comboStreak > 1) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bolt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${quizState.comboStreak}x Kombo",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            OutlinedButton(
                                onClick = onResetQuiz,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("quiz_abort_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                            ) {
                                Text("Beenden", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )

                    if (question != null) {
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Was bedeutet dieses Wort?",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = question.card.word,
                                    style = MaterialTheme.typography.displayMedium,
                                    textAlign = TextAlign.Center
                                )
                                if (question.card.phonetic.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = question.card.phonetic,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                IconButton(
                                    onClick = {
                                        onSpeakWord(question.card.word, quizState.targetLanguage)
                                    },
                                    modifier = Modifier.testTag("quiz_speak_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = stringResource(R.string.cd_speak_word),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (quizState.mode == QuizMode.MULTIPLE_CHOICE) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                question.options.forEachIndexed { idx, option ->
                                    val isCorrectOption = option.equals(question.card.translation, ignoreCase = true)
                                    val isChosen = quizState.selectedOption == option

                                    val containerColor = when {
                                        !quizState.isAnswered -> MaterialTheme.colorScheme.surfaceContainerLow
                                        isCorrectOption -> MaterialTheme.colorScheme.tertiaryContainer
                                        isChosen -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                    val borderColor = when {
                                        !quizState.isAnswered -> MaterialTheme.colorScheme.outlineVariant
                                        isCorrectOption -> MaterialTheme.colorScheme.tertiary
                                        isChosen -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }

                                    Surface(
                                        onClick = { onSelectOption(option) },
                                        enabled = !quizState.isAnswered,
                                        shape = RoundedCornerShape(16.dp),
                                        color = containerColor,
                                        border = BorderStroke(1.5.dp, borderColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("quiz_option_$idx")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = option,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontWeight = if (isChosen || (quizState.isAnswered && isCorrectOption)) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (quizState.isAnswered && isCorrectOption) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.tertiary
                                                )
                                            } else if (quizState.isAnswered && isChosen && !isCorrectOption) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = quizState.writtenAnswer,
                                onValueChange = onUpdateWrittenAnswer,
                                enabled = !quizState.isAnswered,
                                label = { Text("Deutsche Übersetzung eingeben") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quiz_write_input")
                            )

                            if (!quizState.isAnswered) {
                                Button(
                                    onClick = onSubmitWrittenAnswer,
                                    enabled = quizState.writtenAnswer.trim().isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("quiz_write_submit_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Antwort prüfen")
                                }
                            } else {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (quizState.isLastCorrect) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = if (quizState.isLastCorrect) "Richtig!" else "Nicht ganz richtig",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Lösung: ${question.card.translation}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (quizState.isAnswered) {
                    Button(
                        onClick = onNextQuestion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("quiz_next_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            if (quizState.currentIndex + 1 >= total) "Ergebnis ansehen" else "Nächste Frage"
                        )
                    }
                }
            }
        }
    }
}
