package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.GoogleAuthHelper
import com.example.auth.GoogleAuthHelper.authStateFlow
import com.example.data.local.UserPreferencesDataStore
import com.example.data.model.UserProfile
import com.example.data.repository.FirestoreVocabRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DeckDetailScreen
import com.example.ui.screens.FlashcardStudyScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingAccountScreen
import com.example.ui.screens.ProfileAccountScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.state.MainViewModel
import com.example.ui.state.QuizMode
import com.example.ui.state.UiState
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.VokabelBoxTheme
import com.example.util.PronunciationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

object AppRoutes {
    const val HOME = "home"
    const val QUIZ = "quiz"
    const val ACCOUNT = "account"
    const val DECK_DETAIL = "deck/{deckId}"
    const val STUDY = "study"

    fun deckDetail(deckId: String) = "deck/${Uri.encode(deckId)}"
}

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = AppRoutes.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Style,
        unselectedIcon = Icons.Outlined.Style,
        testTag = "nav_home_tab"
    ),
    TopLevelDestination(
        route = AppRoutes.QUIZ,
        labelRes = R.string.nav_quiz,
        selectedIcon = Icons.Rounded.Quiz,
        unselectedIcon = Icons.Outlined.Quiz,
        testTag = "nav_quiz_tab"
    ),
    TopLevelDestination(
        route = AppRoutes.ACCOUNT,
        labelRes = R.string.nav_account,
        selectedIcon = Icons.Rounded.AccountCircle,
        unselectedIcon = Icons.Outlined.AccountCircle,
        testTag = "nav_account_tab"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appContext = applicationContext
            val prefs = remember(appContext) { UserPreferencesDataStore(appContext) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)

            VokabelBoxTheme(themeMode = themeMode) {
                AppContent(prefs = prefs)
            }
        }
    }
}

@Composable
fun AppContent(prefs: UserPreferencesDataStore) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    val uid = currentUser?.uid.orEmpty()
    if (uid.isBlank()) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    key(uid) {
        val viewModel: MainViewModel = viewModel(
            key = uid,
            factory = viewModelFactory {
                initializer {
                    val db = FirebaseFirestore.getInstance(
                        appContext.getString(R.string.firestore_database_id)
                    )
                    MainViewModel(
                        repository = FirestoreVocabRepository(db, Firebase.auth),
                        prefs = prefs,
                        tts = PronunciationHelper(appContext),
                        currentUserId = uid,
                        initialGoogleName = currentUser?.displayName.orEmpty(),
                        initialGoogleEmail = currentUser?.email.orEmpty()
                    )
                }
            }
        )
        AuthenticatedApp(viewModel = viewModel)
    }
}

@Composable
private fun AuthenticatedApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val isCreatingProfile by viewModel.isCreatingProfile.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiMessage) {
        val msg = uiMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearUiMessage()
        }
    }

    val performSignOut: () -> Unit = {
        GoogleAuthHelper.signOut(credentialManager = credentialManager, scope = scope)
    }

    when (val pState = profileState) {
        UiState.Loading -> {
            var showIndicator by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(200)
                showIndicator = true
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                if (showIndicator) {
                    CircularProgressIndicator()
                }
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Verbindungsfehler",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = pState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = performSignOut,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Abmelden")
                        }
                    }
                }
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        OnboardingAccountScreen(
                            initialNickname = viewModel.initialGoogleName,
                            googleEmail = viewModel.initialGoogleEmail,
                            isSaving = isCreatingProfile,
                            onCreateProfile = { name, goal, avatarBase64 ->
                                viewModel.createProfile(
                                    displayName = name,
                                    dailyGoal = goal,
                                    avatarBase64 = avatarBase64
                                )
                            },
                            onSwitchGoogleAccount = performSignOut
                        )
                    }
                }
            } else {
                VokabelBoxMainScaffold(
                    account = profile,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onSignOut = performSignOut
                )
            }
        }
    }
}

@Composable
private fun VokabelBoxMainScaffold(
    account: UserProfile,
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit
) {
    val decks by viewModel.decksWithStats.collectAsStateWithLifecycle()
    val allCards by viewModel.allCards.collectAsStateWithLifecycle()
    val recentSessions by viewModel.recentSessions.collectAsStateWithLifecycle()
    val studyState by viewModel.studyState.collectAsStateWithLifecycle()
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in TopLevelDestinations.map { it.route }

    val navigateToTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoutes.HOME) {
                        HomeScreen(
                            account = account,
                            decks = decks,
                            onOpenDeck = { deckId ->
                                navController.navigate(AppRoutes.deckDetail(deckId))
                            },
                            onStartDueReview = {
                                viewModel.startStudySession(
                                    deckId = null,
                                    deckTitle = "Heute fällig",
                                    targetLanguage = account.targetLanguage
                                )
                                navController.navigate(AppRoutes.STUDY)
                            },
                            onCreateDeck = { title, desc, colorIdx ->
                                viewModel.createDeck(title, desc, colorIdx)
                            },
                            onOpenAccount = {
                                navigateToTopLevel(AppRoutes.ACCOUNT)
                            }
                        )
                    }

                    composable(AppRoutes.QUIZ) {
                        QuizScreen(
                            decks = decks,
                            defaultLanguage = account.targetLanguage,
                            quizState = quizState,
                            onStartQuiz = { deckId, title, lang, mode ->
                                viewModel.startQuiz(deckId, title, lang, mode)
                            },
                            onSelectOption = { option -> viewModel.submitMultipleChoice(option) },
                            onUpdateWrittenAnswer = { text -> viewModel.updateWrittenAnswer(text) },
                            onSubmitWrittenAnswer = { viewModel.submitWrittenAnswer() },
                            onNextQuestion = { viewModel.nextQuizQuestion() },
                            onResetQuiz = { viewModel.resetQuiz() },
                            onSpeakWord = { word, lang -> viewModel.speakWord(word, lang) }
                        )
                    }

                    composable(AppRoutes.ACCOUNT) {
                        ProfileAccountScreen(
                            account = account,
                            allCards = allCards,
                            recentSessions = recentSessions,
                            themeMode = themeMode,
                            onSetThemeMode = { mode -> viewModel.setThemeMode(mode) },
                            onUpdateProfile = { name, goal, avatarBase64 ->
                                viewModel.updateActiveProfile(name, goal, avatarBase64)
                            },
                            onSignOut = onSignOut,
                            onDeleteAccount = {
                                viewModel.deleteActiveAccount(onDeleted = onSignOut)
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.DECK_DETAIL,
                        arguments = listOf(navArgument("deckId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val deckId = backStackEntry.arguments?.getString("deckId") ?: return@composable
                        val deck by viewModel.observeDeck(deckId).collectAsStateWithLifecycle(initialValue = null)
                        val cards by viewModel.observeCardsInDeck(deckId).collectAsStateWithLifecycle(initialValue = emptyList())

                        DeckDetailScreen(
                            deck = deck,
                            cards = cards,
                            onBack = { navController.popBackStack() },
                            onStartStudy = {
                                viewModel.startStudySession(
                                    deckId = deckId,
                                    deckTitle = deck?.title ?: "Lernrunde",
                                    targetLanguage = deck?.targetLanguage ?: account.targetLanguage
                                )
                                navController.navigate(AppRoutes.STUDY)
                            },
                            onStartQuiz = {
                                viewModel.startQuiz(
                                    deckId = deckId,
                                    deckTitle = deck?.title ?: "Quiz",
                                    targetLanguage = deck?.targetLanguage ?: account.targetLanguage,
                                    mode = QuizMode.MULTIPLE_CHOICE
                                )
                                navigateToTopLevel(AppRoutes.QUIZ)
                            },
                            onSpeakWord = { word, lang -> viewModel.speakWord(word, lang) },
                            onSaveCard = { existing, word, translation, phonetic, pos, example, notes ->
                                viewModel.saveCard(
                                    existingCard = existing,
                                    deckId = deckId,
                                    word = word,
                                    translation = translation,
                                    phonetic = phonetic,
                                    partOfSpeech = pos,
                                    exampleSentence = example,
                                    notes = notes
                                )
                            },
                            onDeleteCard = { cardId -> viewModel.deleteCard(cardId) },
                            onDeleteDeck = {
                                viewModel.deleteDeck(deckId)
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(AppRoutes.STUDY) {
                        FlashcardStudyScreen(
                            state = studyState,
                            onBack = { navController.popBackStack() },
                            onFlipCard = { viewModel.flipStudyCard() },
                            onRateCard = { rating -> viewModel.rateStudyCard(rating) },
                            onSpeakWord = { word, lang -> viewModel.speakWord(word, lang) }
                        )
                    }
                }
            }
        }
    }
}
