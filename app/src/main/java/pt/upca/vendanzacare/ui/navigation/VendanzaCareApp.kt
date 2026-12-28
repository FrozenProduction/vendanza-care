package pt.upca.vendanzacare.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import pt.upca.vendanzacare.domain.CalendarUtils
import pt.upca.vendanzacare.domain.EmergencyCardFormatter
import pt.upca.vendanzacare.repositories.ResultWrapper
import pt.upca.vendanzacare.ui.account.AccountView
import pt.upca.vendanzacare.ui.components.AppIcons
import pt.upca.vendanzacare.ui.components.CircleIcon
import pt.upca.vendanzacare.ui.components.EmergencyCardDialog
import pt.upca.vendanzacare.ui.components.GroupedCard
import pt.upca.vendanzacare.ui.components.GuestImportConfirmDialog
import pt.upca.vendanzacare.ui.components.LocalPhotos
import pt.upca.vendanzacare.ui.components.LocalQrEncoder
import pt.upca.vendanzacare.ui.components.PageMargin
import pt.upca.vendanzacare.ui.components.PrimaryButton
import pt.upca.vendanzacare.ui.components.clearThumbnailCache
import pt.upca.vendanzacare.ui.contacts.ContactsView
import pt.upca.vendanzacare.ui.contacts.ContactsViewModel
import pt.upca.vendanzacare.ui.guides.GuidesViewContent
import pt.upca.vendanzacare.ui.guides.GuidesViewModel
import pt.upca.vendanzacare.ui.guides.detail.GuideDetailView
import pt.upca.vendanzacare.ui.home.HomeView
import pt.upca.vendanzacare.ui.medication.MedicationListView
import pt.upca.vendanzacare.ui.medication.MedicationViewModel
import pt.upca.vendanzacare.ui.medication.detail.MedicationDetailView
import pt.upca.vendanzacare.ui.questions.QuestionsView
import pt.upca.vendanzacare.ui.session.SessionViewModel
import pt.upca.vendanzacare.ui.settings.SettingsView
import pt.upca.vendanzacare.ui.theme.MidnightBlue
import pt.upca.vendanzacare.ui.theme.Tone
import pt.upca.vendanzacare.ui.theme.VendanzaCareTheme
import pt.upca.vendanzacare.ui.theme.WarningBackground
import pt.upca.vendanzacare.ui.theme.WarningText
import pt.upca.vendanzacare.ui.util.AppStrings
import pt.upca.vendanzacare.ui.util.LocalAppStrings
import pt.upca.vendanzacare.ui.util.LocalTtsReader
import pt.upca.vendanzacare.ui.util.TtsReader
import pt.upca.vendanzacare.ui.util.rememberTtsReader
import pt.upca.vendanzacare.ui.util.stringsFor

private const val ENTER_MS = 180

private const val EXIT_MS = 120

private const val ARG_ID = "id"

@Composable
fun VendanzaCareApp() {
    val session: SessionViewModel = hiltViewModel()
    val result by session.state.collectAsStateWithLifecycle()
    when (val state = result) {
        ResultWrapper.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is ResultWrapper.Error -> VendanzaCareTheme {
            val strings = LocalAppStrings.current
            LoadErrorState(
                message = strings.messageFor(state.reason),
                retryLabel = strings.retry,
                onRetry = session::retry,
                modifier = Modifier.background(MaterialTheme.colorScheme.background),
            )
        }
        is ResultWrapper.Success -> key(state.data.uid) { UserNavigation(session, state.data) }
    }
}

@Composable
private fun UserNavigation(
    session: SessionViewModel,
    state: SessionViewModel.SessionState,
) {
    val context = LocalContext.current
    val uid = state.uid
    DisposableEffect(uid) {
        onDispose { clearThumbnailCache() }
    }
    val photos = remember(uid) { session.photosFor(uid) }
    val reader = rememberTtsReader(state.language)

    val medication: MedicationViewModel = hiltViewModel()
    LifecycleResumeEffect(medication, session) {
        medication.refreshDay()
        session.refreshGuestImport()
        onPauseOrDispose { }
    }
    LaunchedEffect(medication) {
        while (true) {
            delay(30_000)
            medication.refreshDay()
        }
    }
    val contactsViewModel: ContactsViewModel = hiltViewModel()
    val guidesViewModel: GuidesViewModel = hiltViewModel()
    LaunchedEffect(state.language) { guidesViewModel.setLanguage(state.language) }
    val medicationState by medication.state.collectAsStateWithLifecycle()
    val contactsState by contactsViewModel.state.collectAsStateWithLifecycle()
    val guideResult by guidesViewModel.state.collectAsStateWithLifecycle()
    val guides = (guideResult as? ResultWrapper.Success)?.data

    val data = (medicationState as? ResultWrapper.Success)?.data?.takeIf { it.uid == uid }
    val medications = data?.list.orEmpty()
    val contacts = (contactsState as? ResultWrapper.Success)?.data?.takeIf { it.uid == uid }?.contacts.orEmpty()
    val compatibilityState by medication.compatibilityState.collectAsStateWithLifecycle()
    val guestImport by session.guestImport.collectAsStateWithLifecycle()
    val importState by session.importState.collectAsStateWithLifecycle()
    val strings = stringsFor(state.language)
    var showEmergencyCard by remember { mutableStateOf(false) }
    var showGuestImportDialog by remember { mutableStateOf(false) }
    var importStartedFromDialog by remember { mutableStateOf(false) }

    LaunchedEffect(data != null, medications) {
        if (data == null) return@LaunchedEffect
        withContext(Dispatchers.IO) { photos.clear(medications.map { it.photo }) }
    }

    val hasScheduledMedications = remember(medications) { medications.any { it.times.isNotEmpty() } }
    var requestedNotifications by rememberSaveable { mutableStateOf(false) }
    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(hasScheduledMedications) {
        if (!hasScheduledMedications || requestedNotifications) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestedNotifications = true
                requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val messages = remember { SnackbarHostState() }
    val readError = listOf(contactsState, guideResult)
        .filterIsInstance<ResultWrapper.Error>().firstOrNull()?.reason
    LaunchedEffect(readError) {
        readError?.let { messages.showSnackbar(strings.messageFor(it)) }
    }
    val error by medication.error.collectAsStateWithLifecycle()
    val notice by contactsViewModel.notice.collectAsStateWithLifecycle()
    LaunchedEffect(error) {
        error?.let {
            messages.showSnackbar(strings.messageFor(it))
            medication.clearError()
        }
    }
    LaunchedEffect(notice) {
        notice?.let {
            messages.showSnackbar(strings.messageFor(it))
            contactsViewModel.clearNotice()
        }
    }
    LaunchedEffect(importState, importStartedFromDialog) {
        if (!importStartedFromDialog) return@LaunchedEffect
        when (val result = importState) {
            is ResultWrapper.Success -> {
                showGuestImportDialog = false
                importStartedFromDialog = false
                session.clearGuestImportResult()
                messages.showSnackbar(strings.guestImportSuccess)
            }
            is ResultWrapper.Error -> {
                showGuestImportDialog = false
                importStartedFromDialog = false
                session.clearGuestImportResult()
                messages.showSnackbar(strings.messageFor(result.reason))
            }
            else -> Unit
        }
    }
    val nav = rememberNavController()
    NavDestinationTtsEffect(nav = nav, reader = reader)

    fun switchTab(destination: String) {
        nav.navigate(destination) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    VendanzaCareTheme(scale = state.scale) {
        CompositionLocalProvider(
            LocalPhotos provides photos,
            LocalQrEncoder provides session.qrCodeEncoder,
            LocalTtsReader provides reader,
            LocalAppStrings provides strings,
        ) {
            if (showEmergencyCard) {
                val cardData = remember(medications, contacts, state.name, state.dateOfBirth, data?.day, state.language) {
                    EmergencyCardFormatter.buildCardData(
                        medications = medications,
                        contacts = contacts,
                        patientName = state.name,
                        dateOfBirth = state.dateOfBirth,
                        today = data?.day ?: CalendarUtils.day(),
                        language = state.language,
                    )
                }
                EmergencyCardDialog(cardData = cardData, onClose = { showEmergencyCard = false })
            }
            if (showGuestImportDialog && !state.guest) {
                GuestImportConfirmDialog(
                    summary = guestImport,
                    importing = importState is ResultWrapper.Loading,
                    onConfirm = {
                        importStartedFromDialog = true
                        session.importGuestData()
                    },
                    onDismiss = { showGuestImportDialog = false },
                )
            }
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(messages) },
                bottomBar = {
                    AppBottomBar(nav = nav, strings = strings, onChange = ::switchTab)
                },
            ) { insets ->
                // Wait for medication state belonging to the active user before showing the navigation graph.
                val currentMedicationState = medicationState
                if (currentMedicationState is ResultWrapper.Loading || (currentMedicationState is ResultWrapper.Success && data == null)) {
                    Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    return@Scaffold
                }
                if (currentMedicationState is ResultWrapper.Error) {
                    LoadErrorState(
                        message = strings.messageFor(currentMedicationState.reason),
                        retryLabel = strings.retry,
                        onRetry = medication::retry,
                        modifier = Modifier.padding(insets),
                    )
                    return@Scaffold
                }
                NavHost(
                    navController = nav,
                    startDestination = Screen.Home.route,
                    modifier = Modifier.padding(insets),
                    enterTransition = { fadeIn(tween(ENTER_MS)) },
                    exitTransition = { fadeOut(tween(EXIT_MS)) },
                    popEnterTransition = { fadeIn(tween(ENTER_MS)) },
                    popExitTransition = { fadeOut(tween(EXIT_MS)) },
                ) {
                    composable(Screen.Home.route) {
                        HomeView(
                            medications = medications,
                            name = state.name,
                            onOpenMedications = { switchTab(Screen.Medications.route) },
                            onOpenQuestions = { nav.navigate(Screen.Questions.route) },
                            onAddMedication = { nav.navigate(Screen.Medication.path(Screen.Medication.NEW_ID)) },
                            onOpenContacts = { nav.navigate(Screen.Contacts.route) },
                            takenDoses = data?.takenDoses.orEmpty(),
                            day = data?.day ?: CalendarUtils.day(),
                            onMarkDose = { day, ids, time, taken ->
                                medication.markDose(day, ids, time, taken)
                            },
                            onOpenEmergencyCard = { showEmergencyCard = true },
                        )
                    }

                    composable(Screen.Contacts.route) {
                        ContactsView(
                            readContact = contactsViewModel::readPickedContact,
                            contacts = contacts,
                            onSave = { contactsViewModel.save(it) },
                            onDelete = { contactsViewModel.delete(it) },
                            onBack = { nav.popBackStack() },
                            guest = state.guest,
                        )
                    }

                    composable(Screen.Guides.route) {
                        GuidesViewContent(
                            guides = guides?.guides.orEmpty(),
                            onOpen = { nav.navigate(Screen.GuideModule.path(it)) },
                        )
                    }

                    composable(Screen.GuideModule.route) { arguments ->
                        val id = arguments.arguments?.getString(ARG_ID).orEmpty()
                        GuideDetailView(
                            videoPath = guidesViewModel::videoPath,
                            videoSubtitles = { video -> guidesViewModel.subtitles(video, state.language) },
                            guide = guides?.guides?.firstOrNull { it.id == id },
                            onBack = { nav.popBackStack() },
                            onOpenQuestions = { nav.navigate(Screen.Questions.route) },
                        )
                    }

                    composable(Screen.Medications.route) {
                        MedicationListView(
                            medications = medications,
                            overlaps = data?.overlaps.orEmpty(),
                            name = state.name,
                            dateOfBirth = state.dateOfBirth,
                            onAdd = { nav.navigate(Screen.Medication.path(Screen.Medication.NEW_ID)) },
                            onOpen = { nav.navigate(Screen.Medication.path(it)) },
                            onDelete = { medication.delete(it) },
                            day = data?.day ?: CalendarUtils.day(),
                            guest = state.guest,
                            takenLast7Days = data?.takenLast7Days.orEmpty(),
                            compatibilityState = compatibilityState,
                            onCheckCompatibility = {
                                medication.checkCompatibility(state.language, state.cloudAiEnabled)
                            },
                            onDismissCompatibility = { medication.clearCompatibility() },
                            onOpenEmergencyCard = { showEmergencyCard = true },
                            guestMedicationCount = guestImport.medicationCount,
                            importingGuest = importState is ResultWrapper.Loading,
                            onRequestGuestImport = { showGuestImportDialog = true },
                        )
                    }

                    composable(Screen.Medication.route) { arguments ->
                        val id = arguments.arguments?.getString(ARG_ID).orEmpty()
                        MedicationDetailView(
                            medication = if (id == Screen.Medication.NEW_ID) null else medications.firstOrNull { it.id == id },
                            onSave = { medication.save(it) },
                            onDelete = { medication.delete(it) },
                            onBack = { nav.popBackStack() },
                            cloudAiEnabled = state.cloudAiEnabled,
                        )
                    }

                    composable(Screen.Questions.route) {
                        QuestionsView(
                            questions = guides?.questions.orEmpty(),
                            selected = state.selected,
                            onToggle = { id -> session.toggleQuestion(id) },
                            onClear = { session.clearQuestions() },
                            onBack = { nav.popBackStack() },
                        )
                    }

                    composable(Screen.Account.route) {
                        AccountView(
                            onBack = { nav.popBackStack() },
                            guestImport = guestImport,
                            importState = importState,
                            onImportGuestData = { session.importGuestData() },
                            onClearImportResult = { session.clearGuestImportResult() },
                        )
                    }

                    composable(Screen.Settings.route) {
                        SettingsView(
                            guest = state.guest,
                            email = state.email,
                            onOpenAccount = { nav.navigate(Screen.Account.route) },
                            scale = state.scale,
                            onScaleChange = { session.saveScale(it) },
                            language = state.language,
                            onLanguageChange = { session.saveLanguage(it) },
                            name = state.name,
                            onNameChange = { session.saveName(it) },
                            dateOfBirth = state.dateOfBirth,
                            onBirthDateChange = { session.saveBirthDate(it) },
                            cloudAiEnabled = state.cloudAiEnabled,
                            onCloudAiChange = { session.saveCloudAiEnabled(it) },
                            guestImport = guestImport,
                            onRequestGuestImport = { showGuestImportDialog = true },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadErrorState(
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = PageMargin),
        contentAlignment = Alignment.Center,
    ) {
        GroupedCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CircleIcon(AppIcons.Alert, Tone(WarningBackground, WarningText), size = 72.dp)
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleLarge,
                    color = MidnightBlue,
                    textAlign = TextAlign.Center,
                )
                PrimaryButton(retryLabel, onRetry)
            }
        }
    }
}

@Composable
private fun AppBottomBar(
    nav: NavHostController,
    strings: AppStrings,
    onChange: (String) -> Unit,
) {
    val input by nav.currentBackStackEntryAsState()
    val route = input?.destination?.route
    if (route != null && route in Screen.base) {
        BottomNavBar(route = route, strings = strings, onChange = onChange)
    }
}

@Composable
private fun NavDestinationTtsEffect(
    nav: NavHostController,
    reader: TtsReader,
) {
    DisposableEffect(nav, reader) {
        val listener = NavController.OnDestinationChangedListener { _, _, _ -> reader.stop() }
        nav.addOnDestinationChangedListener(listener)
        onDispose { nav.removeOnDestinationChangedListener(listener) }
    }
}
