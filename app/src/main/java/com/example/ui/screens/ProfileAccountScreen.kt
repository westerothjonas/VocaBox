package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.StudySessionEntity
import com.example.data.local.VocabCardEntity
import com.example.ui.components.ColorPalettePicker
import com.example.ui.components.DailyGoalOptions
import com.example.ui.components.FirebaseStatusCard
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SupportedTargetLanguages
import com.example.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileAccountScreen(
    account: AccountEntity,
    allAccounts: List<AccountEntity>,
    allCards: List<VocabCardEntity>,
    recentSessions: List<StudySessionEntity>,
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSwitchAccount: (Long) -> Unit,
    onSwitchAccountWithPassword: (accountId: Long, password: String, onResult: (Boolean) -> Unit) -> Unit,
    onOpenNewAccountFlow: () -> Unit,
    onUpdateProfile: (displayName: String, targetLanguage: String, dailyGoal: Int, avatarColorIndex: Int) -> Unit,
    onUpdateCredentials: (email: String, currentPassword: String?, newPassword: String, confirmPassword: String, onResult: (String?) -> Unit) -> Unit,
    onDeleteAccount: () -> Unit
) {
    var showEditSheet by remember { mutableStateOf(false) }
    var showCredentialsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingSwitchAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var switchPasswordError by remember { mutableStateOf<String?>(null) }

    val masteredCount = remember(allCards) { allCards.count { it.isMastered } }
    val totalCorrect = remember(allCards) { allCards.sumOf { it.timesCorrect } }
    val totalIncorrect = remember(allCards) { allCards.sumOf { it.timesIncorrect } }
    val accuracyPercent = remember(totalCorrect, totalIncorrect) {
        val sum = totalCorrect + totalIncorrect
        if (sum == 0) 0 else (totalCorrect * 100) / sum
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Konto & Profil",
                    style = MaterialTheme.typography.headlineLarge
                )
            }

            // Active Profile Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileAvatar(
                                name = account.displayName,
                                colorIndex = account.avatarColorIndex,
                                size = 60.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.displayName,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = "${account.email.ifBlank { account.handle }} • Ziel: ${account.targetLanguage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { showEditSheet = true },
                                modifier = Modifier.testTag("edit_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = stringResource(R.string.cd_edit)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileStatBox(
                                label = "Gesamt XP",
                                value = "${account.totalXp}",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatBox(
                                label = "Streak",
                                value = "${account.streakDays} T",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatBox(
                                label = "Gemeistert",
                                value = "$masteredCount",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatBox(
                                label = "Quote",
                                value = "$accuracyPercent%",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedButton(
                            onClick = { showCredentialsSheet = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_credentials_sheet_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (account.passwordHash.isBlank()) "E-Mail & Passwort einrichten"
                                else "E-Mail & Passwort ändern"
                            )
                        }
                    }
                }
            }

            // Firebase / Cloud Sync Status Card
            item {
                FirebaseStatusCard()
            }

            // Theme Appearance
            item {
                Text(
                    text = "Darstellung",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThemeMode.SYSTEM to "System",
                        ThemeMode.LIGHT to "Hell",
                        ThemeMode.DARK to "Dunkel"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // Account Switcher Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Konten verwalten",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(
                        onClick = onOpenNewAccountFlow,
                        modifier = Modifier.testTag("switch_or_add_account_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Konto hinzufügen")
                    }
                }
            }

            items(allAccounts, key = { it.id }) { itemAccount ->
                val isCurrent = itemAccount.id == account.id
                val hasPassword = itemAccount.passwordHash.isNotBlank()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isCurrent) {
                            if (hasPassword) {
                                switchPasswordError = null
                                pendingSwitchAccount = itemAccount
                            } else {
                                onSwitchAccount(itemAccount.id)
                            }
                        }
                        .testTag("profile_account_row_${itemAccount.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(
                            name = itemAccount.displayName,
                            colorIndex = itemAccount.avatarColorIndex,
                            size = 40.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = itemAccount.displayName,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${itemAccount.email.ifBlank { itemAccount.targetLanguage }} • ${itemAccount.totalXp} XP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isCurrent) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Aktiv",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (hasPassword) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = "Wechseln",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Recent Study Sessions
            if (recentSessions.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Letzte Lerneinheiten",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                items(recentSessions, key = { it.id }) { session ->
                    val dateStr = remember(session.completedAt) {
                        SimpleDateFormat("dd.MM., HH:mm", Locale.GERMAN).format(Date(session.completedAt))
                    }
                    val modeName = when (session.mode) {
                        "QUIZ_MC" -> "Multiple Choice"
                        "QUIZ_WRITE" -> "Schreib-Training"
                        else -> "Karteikarten"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${session.deckTitle} ($modeName)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "$dateStr • ${session.correctCount}/${session.cardsReviewed} richtig",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "+${session.xpEarned} XP",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Sign out / Delete Account Actions
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenNewAccountFlow,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("logout_to_switcher_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abmelden")
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("delete_account_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Konto löschen", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showEditSheet) {
        var name by remember(account) { mutableStateOf(account.displayName) }
        var language by remember(account) { mutableStateOf(account.targetLanguage) }
        var dailyGoal by remember(account) { mutableIntStateOf(account.dailyGoal) }
        var colorIndex by remember(account) { mutableIntStateOf(account.avatarColorIndex) }

        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Profil bearbeiten",
                    style = MaterialTheme.typography.headlineSmall
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input")
                )
                Text(text = "Zielsprache", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SupportedTargetLanguages.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang) }
                        )
                    }
                }
                Text(text = "Tagesziel", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DailyGoalOptions.forEach { goal ->
                        FilterChip(
                            selected = dailyGoal == goal,
                            onClick = { dailyGoal = goal },
                            label = { Text("$goal") }
                        )
                    }
                }
                Text(text = "Profilfarbe", style = MaterialTheme.typography.titleSmall)
                ColorPalettePicker(
                    selectedIndex = colorIndex,
                    onSelect = { colorIndex = it }
                )
                Button(
                    onClick = {
                        onUpdateProfile(name, language, dailyGoal, colorIndex)
                        showEditSheet = false
                    },
                    enabled = name.trim().isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_profile_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Speichern")
                }
            }
        }
    }

    if (showCredentialsSheet) {
        var email by remember(account) { mutableStateOf(account.email) }
        var currentPassword by remember { mutableStateOf("") }
        var newPassword by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        var showPasswords by remember { mutableStateOf(false) }
        var credentialError by remember { mutableStateOf<String?>(null) }

        ModalBottomSheet(
            onDismissRequest = { showCredentialsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (account.passwordHash.isBlank()) "E-Mail & Passwort einrichten" else "E-Mail & Passwort ändern",
                    style = MaterialTheme.typography.headlineSmall
                )

                if (credentialError != null) {
                    Text(
                        text = credentialError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        credentialError = null
                    },
                    label = { Text("E-Mail-Adresse") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("credentials_email_input")
                )

                if (account.passwordHash.isNotBlank()) {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = {
                            currentPassword = it
                            credentialError = null
                        },
                        label = { Text("Aktuelles Passwort") },
                        singleLine = true,
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("credentials_current_password_input")
                    )
                }

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        credentialError = null
                    },
                    label = { Text("Neues Passwort (min. 6 Zeichen)") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { showPasswords = !showPasswords }) {
                            Icon(
                                imageVector = if (showPasswords) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(R.string.cd_toggle_password_visibility)
                            )
                        }
                    },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("credentials_new_password_input")
                )

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        credentialError = null
                    },
                    label = { Text("Neues Passwort bestätigen") },
                    singleLine = true,
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("credentials_confirm_password_input")
                )

                Button(
                    onClick = {
                        onUpdateCredentials(
                            email,
                            currentPassword.takeIf { account.passwordHash.isNotBlank() },
                            newPassword,
                            confirmPassword
                        ) { err ->
                            if (err == null) {
                                showCredentialsSheet = false
                            } else {
                                credentialError = err
                            }
                        }
                    },
                    enabled = email.trim().isNotEmpty() && newPassword.length >= 6 && confirmPassword.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_credentials_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Zugangsdaten speichern")
                }
            }
        }
    }

    val switchTarget = pendingSwitchAccount
    if (switchTarget != null) {
        var switchPassword by remember(switchTarget.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingSwitchAccount = null },
            title = { Text("Zu „${switchTarget.displayName}“ wechseln") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Gib das Passwort für ${switchTarget.email.ifBlank { switchTarget.displayName }} ein.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = switchPassword,
                        onValueChange = {
                            switchPassword = it
                            switchPasswordError = null
                        },
                        label = { Text("Passwort") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = switchPasswordError != null,
                        supportingText = switchPasswordError?.let { msg -> { Text(msg) } },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("switch_password_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSwitchAccountWithPassword(switchTarget.id, switchPassword) { ok ->
                            if (ok) {
                                pendingSwitchAccount = null
                            } else {
                                switchPasswordError = "Passwort ist nicht korrekt."
                            }
                        }
                    },
                    enabled = switchPassword.isNotEmpty(),
                    modifier = Modifier.testTag("confirm_switch_password_button")
                ) {
                    Text("Anmelden")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSwitchAccount = null }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Konto „${account.displayName}“ löschen?") },
            text = { Text("Alle Decks, Vokabeln und Lernstatistiken dieses lokalen Profils werden entfernt.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Löschen", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}

@Composable
private fun ProfileStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
