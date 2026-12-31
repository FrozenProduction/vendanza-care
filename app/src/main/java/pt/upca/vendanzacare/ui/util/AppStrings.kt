package pt.upca.vendanzacare.ui.util

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import pt.upca.vendanzacare.domain.CompatibilityFallbackLabels
import pt.upca.vendanzacare.domain.EmergencyCardLabels
import pt.upca.vendanzacare.models.AppLanguages
import pt.upca.vendanzacare.models.GuestImportSummary
import pt.upca.vendanzacare.models.UiError

@Immutable
interface AppStrings {
    val language: String
    val preferencesUnavailable: String
    val locale: String

    val questions: String
    val searchAnswers: String
    val questionField: String
    val search: String
    val dictateQuestion: String
    val dictationPrompt: String
    val dictationUnavailable: String
    val consultationTitle: String
    val noAnswer: String
    val answerTitle: String
    val close: String
    val videoTitle: String
    val watchVideo: String
    val closeVideo: String
    val playVideo: String
    val pauseVideo: String
    val replayVideo: String
    val videoProgress: String
    val rewindTenSeconds: String
    val forwardTenSeconds: String
    val noVideo: String
    val englishSubtitlesNote: String
    val photoStep: String
    val detailsStep: String
    val timesStep: String
    val stepPhoto: String
    val stepDetails: String
    val stepTimes: String
    val enterManually: String
    val nextStep: String
    val previousStep: String
    val done: String
    val addPhoto: String
    val ingredient: String
    val strength: String
    val form: String
    val readPhoto: String
    val ocrEmpty: String
    val ocrReviewCloud: String
    val ocrReviewOffline: String
    val suggestedTimesNotice: String
    val ocrFailed: String
    val timeInMinutes: String
    val timeExample: String
    val invalidTime: String
    val day: String
    val month: String
    val year: String
    val increase: String
    val decrease: String
    val accountProfile: String
    val openAccount: String
    val manageAccount: String
    val accountTitle: String
    val create: String
    val signIn: String
    val accountInstructions: String
    val profileInstructions: String
    val cloudConsentLabel: String
    val cloudConsentRequired: String
    val cloudSyncPrivacyNote: String
    val contactsSyncedInCloud: String
    val email: String
    val password: String
    val showPassword: String
    val hidePassword: String
    val dateExample: String
    val saveProfile: String
    val invalidEmail: String
    val invalidPassword: String
    val enterCurrentPassword: String
    val invalidProfileName: String
    val invalidDate: String
    val invalidTreatmentDate: String
    val saved: String
    val alreadyRegistered: String
    val continueAsGuest: String
    val signOut: String
    val signOutSubtitle: String
    val sample: String
    val brand: String
    val doseWriteFailed: String
    val medicationSaveFailed: String
    val medicationDeleteFailed: String
    val contactSaveFailed: String
    val contactDeleteFailed: String
    val medicationReadFailed: String
    val contactReadFailed: String
    val accountsUnavailable: String
    val profileReadFailed: String
    val profileIncomplete: String
    val sessionChanged: String
    val signInAgain: String
    val profileUnsaved: String
    val offline: String
    val accountExists: String
    val accountError: String
    val wrongPassword: String
    val recentLoginRequired: String
    val deleteDataFailed: String
    val deleteAccountFailed: String

    // GDPR data and account erasure
    val dataAndPrivacyTitle: String
    val dataAndPrivacyIntro: String
    val deleteAllDataButton: String
    val deleteAllDataSubtitle: String
    val deleteAllDataTitle: String
    val deleteAllDataBody: String
    val deleteAllDataConfirm: String
    val deleteAllDataInProgress: String
    val deleteAllDataSuccess: String
    val deleteAccountButton: String
    val deleteAccountSubtitle: String
    val deleteAccountTitle: String
    val deleteAccountBody: String
    val deleteAccountPasswordPrompt: String
    val deleteAccountConfirm: String
    val deleteAccountInProgress: String
    val accountDeletedSuccess: String

    // Guest-to-account import
    val guestImportTitle: String
    val guestImportButton: String
    val guestImportSettingsLink: String
    val guestImportEmptyListOne: String
    val guestImportEmptyListMany: String
    val guestImportConfirmTitle: String
    val guestImportConfirmBody: String
    val guestImportConfirmAction: String
    val guestImportInProgress: String
    val guestImportSuccess: String
    val guestImportFailed: String

    // Navigation
    val start: String
    val guides: String
    val medication: String
    val settings: String
    val back: String

    // Home
    val goodMorning: String
    val goodAfternoon: String
    val goodEvening: String
    val dailyDoses: String
    val next: String
    val nextDose: String
    val tomorrow: String
    val now: String
    val inMinutes: String
    val inHoursMinutes: String
    val viewMedications: String
    val noMedicationTitle: String
    val noMedicationText: String
    val noActiveMedicationsTitle: String
    val noActiveMedicationsText: String
    val noUpcomingDoses: String
    val addToList: String
    val doseDue: String
    val minutesAgo: String
    val hoursMinutesAgo: String
    val markedTaken: String
    val taken: String
    val pendingDose: String
    val scheduleHelp: String

    // Emergency actions
    val helpNow: String
    val helpNowText: String
    val call112: String
    val callSns24: String
    val share: String
    val emergencyCard: String
    val emergencyCardButton: String
    val emergencyCardSubtitle: String
    val emergencyCardActive: String
    val emergencyCardRecent: String
    val emergencyCardContact: String
    val qrTapToEnlarge: String
    val qrFullScreenTitle: String
    val qrFullScreenHint: String
    val shareSummary: String
    val exportPdf: String
    val exportingPdf: String
    val pdfExportError: String
    val noActiveMedications: String
    val checkCompatibility: String
    val compatibilityTitle: String
    val checkingCompatibility: String
    val compatibilityCloudSource: String
    val compatibilityOfflineSource: String
    val compatibilityNoIssues: String
    val compatibilityOfflineNoDuplicates: String
    val compatibilityDisclaimer: String
    val adherenceTitle: String
    val adherenceCount: String
    val adherenceCountOne: String
    val adherenceDayStatus: String
    val shareQuestions: String
    val shareQuestionsAction: String
    val shareOneQuestion: String
    val otherContacts: String

    // Emergency contacts
    val emergencyContacts: String
    val contactsIntro: String
    val nationalNumbers: String
    val emergency: String
    val emergencyText: String
    val sns24: String
    val sns24Text: String
    val poisonCentre: String
    val poisonCentreText: String
    val myContacts: String
    val emptyContacts: String
    val addContact: String
    val fromPhone: String
    val newContact: String
    val editContact: String
    val contactName: String
    val contactNameHelp: String
    val number: String
    val numberHelp: String
    val invalidNumber: String
    val contactSuggestions: List<String>
    val dial: String
    val deleteContact: String
    val deleteContactText: String
    val contactsOnPhoneOnly: String
    val noContacts: String

    // Notifications
    val notificationTitle: String
    val notificationText: String
    val inTenMinutes: String

    // Guides
    val guidesTitle: String
    val guidesIntro: String
    val contentUnavailable: String
    val contentUnavailableText: String
    val topic: String
    val topicMissing: String
    val topicMissingText: String
    val listen: String
    val stop: String
    val voiceUnavailable: String
    val chooseQuestions: String
    val resetChecklist: String
    val itemChecked: String
    val itemUnchecked: String
    fun checklistProgress(checked: Int, total: Int): String
    val correctAnswer: String
    fun incorrectAnswer(correctOption: String): String
    fun quizResult(score: Int, total: Int): String

    // Medication list
    val myMedication: String
    val emptyListTitle: String
    val emptyListText: String
    val listOnPhoneOnly: String
    val medicationsInList: String
    val oneMedicationInList: String
    val noTimes: String
    val addMedication: String
    val remindersDisabled: String
    val enableNotifications: String
    /** %1$s is the other medicine as the person wrote it, %2$s the shared ingredient. */
    val sameIngredientAs: String
    /** When the other entry's name already is the ingredient ("Paracetamol"), naming it twice reads oddly. */
    val identicalTo: String
    val overlapAdvice: String

    // Medication form
    val newMedication: String
    val edit: String
    val name: String
    val nameHelp: String
    val dose: String
    val doseHelp: String
    val times: String
    val timesHelp: String
    val morning: String
    val lunch: String
    val dinner: String
    val bedtime: String
    val otherTime: String
    val chooseTime: String
    val removeTime: String
    val repeatByInterval: String
    val repeatByIntervalHelp: String
    val firstDose: String
    val everyHours: String
    val endDateOptional: String
    val endDateHelp: String
    val suggestedEndDateNotice: String
    val noLimit: String
    val daysCount: String
    val takeUntil: String
    val finishedTreatments: String
    val finishedOn: String
    val ok: String
    val photographyHelp: String
    val takePhoto: String
    val useCamera: String
    val fromGallery: String
    val existingPhoto: String
    val retakePhoto: String
    val removePhoto: String
    val savingPhoto: String
    val photoFailed: String
    val noCamera: String
    val note: String
    val noteHelp: String
    val save: String
    val deleteMedication: String
    val deletionTitle: String
    val deletionText: String
    val delete: String
    val cancel: String
    val retry: String
    val invalidName: String

    // Questions
    val questionsForProfessionals: String
    val questionsIntro: String
    val clearList: String

    // Settings
    val profile: String
    val yourName: String
    val yourNameHelp: String
    val birthDate: String
    val chooseDate: String
    val textSize: String
    val normal: String
    val large: String
    val veryLarge: String
    val sampleText: String
    val languageTitle: String
    val portuguese: String
    val english: String
    val cloudAiTitle: String
    val cloudAiToggle: String
    val cloudAiHelp: String
    val enableCloudAiInline: String
    val cloudAiPhotoNotice: String
    val cloudAiCheckNotice: String
    val about: String
    val aboutText: String
    val version: String

    fun messageFor(error: UiError?): String = when (error) {
        UiError.ACCOUNTS_UNAVAILABLE -> accountsUnavailable
        UiError.PROFILE_READ_FAILED -> profileReadFailed
        UiError.PROFILE_INCOMPLETE -> profileIncomplete
        UiError.SESSION_CHANGED -> sessionChanged
        UiError.SIGN_IN_AGAIN -> signInAgain
        UiError.PROFILE_UNSAVED -> profileUnsaved
        UiError.OFFLINE -> offline
        UiError.ACCOUNT_EXISTS -> accountExists
        UiError.ACCOUNT_ERROR -> accountError
        UiError.MEDICATION_READ_FAILED -> medicationReadFailed
        UiError.MEDICATION_SAVE_FAILED -> medicationSaveFailed
        UiError.MEDICATION_DELETE_FAILED -> medicationDeleteFailed
        UiError.DOSE_WRITE_FAILED -> doseWriteFailed
        UiError.CONTACT_READ_FAILED -> contactReadFailed
        UiError.CONTACT_SAVE_FAILED -> contactSaveFailed
        UiError.CONTACT_DELETE_FAILED -> contactDeleteFailed
        UiError.CONTENT_UNAVAILABLE -> contentUnavailable
        UiError.PREFERENCES_UNAVAILABLE -> preferencesUnavailable
        UiError.OCR_FAILED -> ocrFailed
        UiError.GUEST_IMPORT_FAILED -> guestImportFailed
        UiError.WRONG_PASSWORD -> wrongPassword
        UiError.RECENT_LOGIN_REQUIRED -> recentLoginRequired
        UiError.DELETE_DATA_FAILED -> deleteDataFailed
        UiError.DELETE_ACCOUNT_FAILED -> deleteAccountFailed
        null -> ""
    }

    fun minutesRemaining(n: Int) = String.format(inMinutes, n)
    fun hoursMinutesRemaining(h: Int, m: Int) = String.format(inHoursMinutes, h, m)
    fun minutesElapsed(n: Int) = String.format(minutesAgo, n)
    fun hoursMinutesElapsed(h: Int, m: Int) = String.format(hoursMinutesAgo, h, m)
    fun dialLabel(name: String) = String.format(dial, name)
    fun notificationTitleFor(name: String) = String.format(notificationTitle, name)
    fun medicationCount(n: Int) = if (n == 1) oneMedicationInList else String.format(medicationsInList, n)

    fun sameIngredient(other: String, ingredient: String) = String.format(sameIngredientAs, other, ingredient)
    fun identicalMedication(other: String) = String.format(identicalTo, other)
    fun removeTimeLabel(time: String) = String.format(removeTime, time)
    fun everyHoursLabel(hours: Int) = String.format(everyHours, hours)
    fun daysLabel(days: Int) = String.format(daysCount, days)
    fun takeUntilLabel(date: String) = String.format(takeUntil, date)
    fun finishedOnLabel(date: String) = String.format(finishedOn, date)
    fun adherenceSummary(taken: Int, expected: Int) =
        String.format(if (expected == 1) adherenceCountOne else adherenceCount, taken, expected)
    fun adherenceDayLabel(day: String, taken: Int, expected: Int) = String.format(adherenceDayStatus, day, taken, expected)

    fun emergencyCardLabels(): EmergencyCardLabels
    fun compatibilityFallbackLabels(): CompatibilityFallbackLabels

    /** Greeting by time of day: 05-12 h, 12-20 h, otherwise night. */
    fun greeting(minute: Int) = when (minute / 60) {
        in 5..11 -> goodMorning
        in 12..19 -> goodAfternoon
        else -> goodEvening
    }
    fun questionCount(n: Int) = if (n == 1) shareOneQuestion else String.format(shareQuestions, n)
    fun deletionTitleFor(name: String) = String.format(deletionTitle, name)
    fun importGuestMedicationsButton(count: Int) =
        if (count == 1) guestImportEmptyListOne else String.format(guestImportEmptyListMany, count)
    fun guestImportSummaryText(summary: GuestImportSummary): String
}

object PortugueseStrings : AppStrings {
    override val preferencesUnavailable = "Não foi possível ler as definições."
    override val questions = "Perguntas"
    override val searchAnswers = "Pesquisar resposta validada"
    override val questionField = "Escreva a sua pergunta"
    override val search = "Procurar"
    override val dictateQuestion = "Ditar a pergunta"
    override val dictationPrompt = "Diga a sua pergunta."
    override val dictationUnavailable = "O reconhecimento de voz não está disponível. Pode escrever a pergunta."
    override val consultationTitle = "Preparar a consulta"
    override val noAnswer = "Não encontrámos uma resposta para essa pergunta nos nossos guias. Fale com o seu médico, farmacêutico ou ligue para o SNS 24 (808 24 24 24)."
    override val answerTitle = "Resposta"
    override val close = "Fechar"
    override val videoTitle = "Vídeo do guia"
    override val watchVideo = "Ver vídeo com legendas"
    override val closeVideo = "Fechar vídeo"
    override val playVideo = "Retomar"
    override val pauseVideo = "Pausar"
    override val replayVideo = "Repetir"
    override val videoProgress = "Posição do vídeo"
    override val rewindTenSeconds = "Recuar 10 segundos"
    override val forwardTenSeconds = "Avançar 10 segundos"
    override val noVideo = "O vídeo ainda não está disponível neste telemóvel. Pode ouvir o guia."
    override val englishSubtitlesNote = ""
    override val photoStep = "Fotografia e leitura automática"
    override val detailsStep = "Dados do medicamento"
    override val timesStep = "Horários dos lembretes"
    override val stepPhoto = "1. Foto"
    override val stepDetails = "2. Dados"
    override val stepTimes = "3. Horas"
    override val enterManually = "Preencher manualmente"
    override val nextStep = "Seguinte"
    override val previousStep = "Anterior"
    override val done = "Concluir"
    override val addPhoto = "Tirar foto"
    override val ingredient = "Princípio ativo"
    override val strength = "Dosagem impressa"
    override val form = "Forma"
    override val readPhoto = "A analisar a fotografia…"
    override val ocrEmpty = "Não foi possível identificar um único medicamento. Pode preencher os campos ou fotografar apenas uma caixa de cada vez."
    override val ocrReviewCloud = "Leitura concluída. Confirme o nome, a dosagem e a forma com a caixa ou a guia."
    override val ocrReviewOffline = "Leitura local concluída. Confirme o nome, a dosagem e a forma com a caixa ou a guia."
    override val suggestedTimesNotice = "Sugerido pela leitura: confirme ou ajuste os horários."
    override val ocrFailed = "Não foi possível ler a fotografia. Tente outra vez com mais luz."
    override val timeInMinutes = "Hora e minutos"
    override val timeExample = "Por exemplo, 08:30"
    override val invalidTime = "Escreva uma hora válida, por exemplo 08:30."
    override val day = "Dia"
    override val month = "Mês"
    override val year = "Ano"
    override val increase = "Aumentar"
    override val decrease = "Diminuir"
    override val accountProfile = "Perfil e conta"
    override val openAccount = "Entrar ou criar conta"
    override val manageAccount = "Gerir conta"
    override val accountTitle = "A minha conta"
    override val create = "Criar conta"
    override val signIn = "Entrar"
    override val accountInstructions = "Pode continuar como convidado só neste telemóvel, sem internet. Com conta, os seus dados sincronizam na nuvem privada (Firebase UE) para os poder recuperar se trocar ou perder o telemóvel."
    override val profileInstructions = "O nome e a data de nascimento identificam a pessoa a quem pertence a lista. A medicação, as tomas, os contactos e as definições são guardados neste telemóvel e sincronizados de forma privada na sua conta."
    override val cloudConsentLabel = "Aceito guardar de forma privada o meu perfil, medicação, contactos e definições na nuvem (Firebase UE) para poder recuperá-los se trocar ou perder o telemóvel."
    override val cloudConsentRequired = "Confirme o consentimento para guardar os dados na sua conta ou continue como convidado."
    override val cloudSyncPrivacyNote = "Guardado neste telemóvel e sincronizado na sua conta privada (Firebase UE)."
    override val contactsSyncedInCloud = "Os contactos ficam guardados neste telemóvel e sincronizados na sua conta privada."
    override val email = "E-mail"
    override val password = "Palavra-passe"
    override val showPassword = "Mostrar palavra-passe"
    override val hidePassword = "Ocultar palavra-passe"
    override val dateExample = "Dia/mês/ano, por exemplo 12/03/1948"
    override val saveProfile = "Guardar perfil"
    override val invalidEmail = "Escreva um e-mail válido."
    override val invalidPassword = "Escreva a palavra-passe. Ao criar conta, use pelo menos 6 caracteres."
    override val enterCurrentPassword = "Escreva a sua palavra-passe atual."
    override val invalidProfileName = "Escreva o seu nome."
    override val invalidDate = "Verifique o dia, o mês e o ano de nascimento."
    override val invalidTreatmentDate = "Verifique o dia, o mês e o ano do fim do tratamento."
    override val saved = "Dados guardados."
    override val alreadyRegistered = "Já tenho conta"
    override val continueAsGuest = "Continuar como convidado"
    override val signOut = "Sair da conta"
    override val signOutSubtitle = "Mantém os seus dados seguros na nuvem."
    override val sample = "Aa"
    override val brand = "VendanzaCare"
    override val doseWriteFailed = "Não foi possível guardar a toma."
    override val medicationSaveFailed = "Não foi possível guardar o medicamento."
    override val medicationDeleteFailed = "Não foi possível apagar o medicamento."
    override val contactSaveFailed = "Não foi possível guardar o contacto."
    override val contactDeleteFailed = "Não foi possível apagar o contacto."
    override val medicationReadFailed = "Não foi possível ler a medicação."
    override val contactReadFailed = "Não foi possível ler os contactos."
    override val accountsUnavailable = "As contas estão indisponíveis nesta instalação. Pode usar a aplicação como convidado."
    override val profileReadFailed = "Não foi possível ler o perfil."
    override val profileIncomplete = "Complete os dados da sua conta."
    override val sessionChanged = "A sessão mudou. Abra a sua conta."
    override val signInAgain = "Entre novamente na sua conta."
    override val profileUnsaved = "O perfil ficou por guardar. Verifique a ligação e tente novamente na Conta."
    override val offline = "Sem ligação. Tente novamente ou continue como convidado."
    override val accountExists = "Este e-mail já tem conta. Escolha Entrar."
    override val accountError = "Não foi possível entrar ou criar a conta. Verifique o e-mail e a palavra-passe."
    override val wrongPassword = "A palavra-passe está incorreta. Tente novamente."
    override val recentLoginRequired = "Por segurança, saia da conta e volte a entrar antes de a apagar."
    override val deleteDataFailed = "Não foi possível apagar os seus dados agora. Verifique a ligação e tente novamente."
    override val deleteAccountFailed = "Não foi possível apagar a conta agora. Verifique a ligação e tente novamente."
    override val dataAndPrivacyTitle = "Sessão e privacidade"
    override val dataAndPrivacyIntro = "Pode apagar apenas os seus registos ou eliminar também a conta."
    override val deleteAllDataSubtitle = "Remove registos; mantém a conta ativa."
    override val deleteAccountSubtitle = "Ação irreversível. Pede palavra-passe."
    override val deleteAllDataButton = "Apagar todos os dados"
    override val deleteAllDataTitle = "Apagar todos os dados?"
    override val deleteAllDataBody = "Serão apagados na nuvem e neste telemóvel toda a medicação, fotografias, tomas, contactos pessoais e perguntas selecionadas. A sua conta e o seu perfil mantêm-se ativos."
    override val deleteAllDataConfirm = "Apagar dados"
    override val deleteAllDataInProgress = "A apagar os seus dados…"
    override val deleteAllDataSuccess = "Todos os seus dados foram apagados."
    override val deleteAccountButton = "Apagar conta permanentemente"
    override val deleteAccountTitle = "Apagar conta permanentemente?"
    override val deleteAccountBody = "Esta ação é irreversível. Serão apagados o seu perfil, todos os dados sincronizados na nuvem, os dados desta conta neste telemóvel e o acesso à conta. Os dados do modo convidado neste telemóvel não são afetados."
    override val deleteAccountPasswordPrompt = "Confirme a sua palavra-passe atual para continuar."
    override val deleteAccountConfirm = "Apagar conta"
    override val deleteAccountInProgress = "A apagar a conta…"
    override val accountDeletedSuccess = "Conta apagada permanentemente."
    override val guestImportTitle = "Dados do modo convidado"
    override val guestImportButton = "Importar para esta conta"
    override val guestImportSettingsLink = "Importar dados do modo convidado"
    override val guestImportEmptyListOne = "Importar 1 medicamento do modo convidado"
    override val guestImportEmptyListMany = "Importar %d medicamentos do modo convidado"
    override val guestImportConfirmTitle = "Importar dados do modo convidado?"
    override val guestImportConfirmBody = "Os itens encontrados neste telemóvel serão copiados para a sua conta e sincronizados na nuvem. Os dados do modo convidado ficam intactos neste telemóvel."
    override val guestImportConfirmAction = "Importar agora"
    override val guestImportInProgress = "A importar e sincronizar…"
    override val guestImportSuccess = "Dados importados para a sua conta. A sincronização na nuvem conclui-se assim que houver ligação."
    override val guestImportFailed = "Não foi possível importar os dados agora. Tente novamente."
    override val language = AppLanguages.PT
    override val locale = "pt-PT"

    override val start = "Início"
    override val guides = "Guias"
    override val medication = "Medicação"
    override val settings = "Definições"
    override val back = "Voltar"

    override val goodMorning = "Bom dia"
    override val goodAfternoon = "Boa tarde"
    override val goodEvening = "Boa noite"
    override val dailyDoses = "As tomas de hoje"
    override val next = "Próxima"
    override val nextDose = "Próxima toma"
    override val tomorrow = "amanhã"
    override val now = "agora"
    override val inMinutes = "daqui a %d minutos"
    override val inHoursMinutes = "daqui a %d h %d min"
    override val viewMedications = "Ver a minha medicação"
    override val noMedicationTitle = "Ainda não tem medicação"
    override val noMedicationText = "Registe a sua medicação uma só vez. Assim, terá sempre a lista pronta para mostrar nas consultas ou na urgência."
    override val noActiveMedicationsTitle = "Sem tratamentos ativos"
    override val noActiveMedicationsText = "Pode consultar os tratamentos que já terminaram na sua lista de medicação."
    override val noUpcomingDoses = "Sem mais tomas previstas para hoje"
    override val addToList = "Adicionar à minha lista"
    override val doseDue = "Está na hora"
    override val minutesAgo = "há %d minutos"
    override val hoursMinutesAgo = "há %d h %d min"
    override val markedTaken = "Já tomei"
    override val taken = "Tomada"
    override val pendingDose = "Por tomar"
    override val scheduleHelp = "Toque num medicamento para o marcar como tomado."

    override val helpNow = "Precisa de ajuda agora?"
    override val helpNowText = "Em caso de perigo de vida, ligue 112."
    override val call112 = "Ligar 112"
    override val callSns24 = "SNS 24 · 808 24 24 24"
    override val share = "Mostrar"
    override val emergencyCard = "Cartão de urgência"
    override val emergencyCardButton = "Cartão de urgência e QR"
    override val emergencyCardSubtitle = "Resumo da medicação e código QR offline para mostrar no hospital."
    override val emergencyCardActive = "Medicação ativa"
    override val emergencyCardRecent = "Terminada recentemente (últimos 14 dias)"
    override val emergencyCardContact = "Contacto de urgência"
    override val qrTapToEnlarge = "Código QR offline: toque para ampliar"
    override val qrFullScreenTitle = "Código QR de urgência"
    override val qrFullScreenHint = "Mostre este código ao médico ou enfermeiro. Funciona sem internet."
    override val shareSummary = "Partilhar resumo"
    override val exportPdf = "Exportar PDF"
    override val exportingPdf = "A gerar o PDF…"
    override val pdfExportError = "Não foi possível gerar ou partilhar o PDF. Tente novamente ou partilhe o resumo."
    override val noActiveMedications = "Sem medicação ativa registada."
    override val checkCompatibility = "Verificar compatibilidade"
    override val compatibilityTitle = "Verificação da lista"
    override val checkingCompatibility = "A verificar a sua medicação…"
    override val compatibilityCloudSource = "Verificação inteligente (IA)"
    override val compatibilityOfflineSource = "Verificação offline"
    override val compatibilityNoIssues = "Não foram encontrados alertas conhecidos nesta lista."
    override val compatibilityOfflineNoDuplicates = "A verificação neste telemóvel não detetou substâncias ativas repetidas. A análise de possíveis interações entre medicamentos requer ligação à internet e a IA na nuvem ativa."
    override val compatibilityDisclaimer = "Esta verificação não substitui o médico ou o farmacêutico. Nunca altere ou pare a medicação sem aconselhamento profissional."
    override val adherenceTitle = "Resumo dos últimos 7 dias"
    override val adherenceCount = "%1\$d de %2\$d tomas registadas"
    override val adherenceCountOne = "%1\$d de %2\$d toma registada"
    override val adherenceDayStatus = "%1\$s: %2\$d de %3\$d"
    override val shareQuestions = "Mostrar %d perguntas"
    override val shareQuestionsAction = "Partilhar perguntas"
    override val shareOneQuestion = "Mostrar 1 pergunta"
    override val otherContacts = "Outros contactos"

    override val emergencyContacts = "Contactos de urgência"
    override val contactsIntro = "Toque num contacto para ligar. O telemóvel mostra o número antes de chamar."
    override val nationalNumbers = "Números nacionais"
    override val emergency = "Emergência"
    override val emergencyText = "Bombeiros, ambulância (INEM) e polícia. Grátis, a qualquer hora."
    override val sns24 = "SNS 24"
    override val sns24Text = "Dúvidas de saúde, a qualquer hora. Um profissional de saúde diz-lhe o que fazer."
    override val poisonCentre = "Centro Antivenenos"
    override val poisonCentreText = "Se tomou medicamentos a mais ou engoliu um produto tóxico."
    override val myContacts = "Os meus contactos"
    override val emptyContacts = "Junte aqui os números que quer ter à mão: os bombeiros da sua terra, um familiar, " +
        "o centro de saúde, a farmácia."
    override val addContact = "Adicionar contacto"
    override val fromPhone = "Escolher dos contactos do telemóvel"
    override val newContact = "Novo contacto"
    override val editContact = "Editar contacto"
    override val contactName = "Nome"
    override val contactNameHelp = "Ex.: Bombeiros, Filha Ana, Centro de saúde."
    override val number = "Número de telefone"
    override val numberHelp = "O número que marca no telefone."
    override val invalidNumber = "Escreva um número de telefone."
    override val contactSuggestions = listOf("Bombeiros", "Família", "Centro de saúde", "Farmácia", "Vizinho")
    override val dial = "Ligar para %s"
    override val deleteContact = "Apagar contacto"
    override val deleteContactText = "Este contacto pessoal desaparece da sua lista de contactos de urgência."
    override val contactsOnPhoneOnly = "Os contactos ficam só neste telemóvel."
    override val noContacts = "Não foi possível abrir os contactos do telemóvel."

    override val notificationTitle = "Está na hora: %s"
    override val notificationText = "Está na hora da sua medicação."
    override val inTenMinutes = "Daqui a 10 min"

    override val guidesTitle = "Guias de saúde"
    override val guidesIntro = "Cuidados práticos para a sua segurança em casa e no hospital."
    override val contentUnavailable = "Conteúdo indisponível"
    override val contentUnavailableText = "O ficheiro de conteúdos não carregou. Reinicie a aplicação."
    override val topic = "Guia"
    override val topicMissing = "Guia não encontrado"
    override val topicMissingText = "Este guia já não existe nesta versão da aplicação."
    override val listen = "Ouvir"
    override val stop = "Parar"
    override val voiceUnavailable = "Sem voz neste telemóvel"
    override val chooseQuestions = "Escolher perguntas para a consulta"
    override val resetChecklist = "Limpar"
    override val itemChecked = "Verificado."
    override val itemUnchecked = "Por verificar."
    override fun checklistProgress(checked: Int, total: Int) = "$checked de $total verificados"
    override val correctAnswer = "Resposta certa."
    override fun incorrectAnswer(correctOption: String) = "Resposta incorreta. A resposta certa é «$correctOption»"
    override fun quizResult(score: Int, total: Int) = "Acertou em $score de $total. " +
        if (score == total) "Muito bem!" else "Reveja as explicações e tente novamente."

    override val myMedication = "A minha medicação"
    override val emptyListTitle = "A lista está vazia"
    override val emptyListText = "Escreva o nome do medicamento, a dose e as horas a que toma. Depois mostre a lista " +
        "nas consultas, na urgência e no hospital."
    override val listOnPhoneOnly = "A lista fica só neste telemóvel."
    override val medicationsInList = "%d medicamentos nesta lista."
    override val oneMedicationInList = "1 medicamento nesta lista."
    override val noTimes = "Sem horas definidas: não há lembretes"
    override val addMedication = "Adicionar medicamento"
    override val remindersDisabled = "Os lembretes estão desligados neste telemóvel. Ligue as notificações nas " +
        "definições do Android para receber os avisos das tomas."
    override val enableNotifications = "Ligar notificações"
    override val sameIngredientAs = "Igual a %1\$s: os dois têm %2\$s."
    override val identicalTo = "Igual a %s: o mesmo princípio ativo."
    override val overlapAdvice = "Fale com um profissional de saúde, por exemplo o farmacêutico."

    override val newMedication = "Novo medicamento"
    override val edit = "Editar"
    override val name = "Nome"
    override val nameHelp = "Ex.: Paracetamol. O nome da caixa pode ser diferente."
    override val dose = "Dose a tomar"
    override val doseHelp = "Ex.: 1 comprimido, 5 gotas."
    override val times = "Horas"
    override val timesHelp = "Toque nas horas a que toma. Cada hora tem um lembrete."
    override val morning = "Manhã"
    override val lunch = "Almoço"
    override val dinner = "Jantar"
    override val bedtime = "Deitar"
    override val otherTime = "Outra hora"
    override val chooseTime = "Escolha a hora"
    override val removeTime = "Remover %s"
    override val repeatByInterval = "Repetir por intervalo"
    override val repeatByIntervalHelp = "Escolha de quantas em quantas horas toma e a hora da 1.ª toma."
    override val firstDose = "1.ª toma"
    override val everyHours = "%1\$d/%1\$d h"
    override val endDateOptional = "Data limite (opcional)"
    override val endDateHelp = "Para tratamentos com fim, como antibióticos. Os lembretes param automaticamente após esta data."
    override val suggestedEndDateNotice = "Duração sugerida pela leitura: confirme ou ajuste a data limite."
    override val noLimit = "Sem limite"
    override val daysCount = "%d dias"
    override val takeUntil = "Tomar até %s"
    override val finishedTreatments = "Tratamentos terminados"
    override val finishedOn = "Terminou em %s"
    override val ok = "OK"
    override val photographyHelp = "Tire uma fotografia à caixa ou à guia de tratamento. A aplicação preenche os dados automaticamente para si."
    override val takePhoto = "Tirar fotografia"
    override val useCamera = "com a câmara"
    override val fromGallery = "Da galeria"
    override val existingPhoto = "escolher foto"
    override val retakePhoto = "Tirar outra"
    override val removePhoto = "Remover fotografia"
    override val savingPhoto = "A guardar a fotografia…"
    override val photoFailed = "Não foi possível abrir essa fotografia. Tente outra vez."
    override val noCamera = "Este telemóvel não tem aplicação de câmara. Escolha uma foto da galeria."
    override val note = "Nota (opcional)"
    override val noteHelp = "Ex.: em jejum, ao deitar."
    override val save = "Guardar"
    override val deleteMedication = "Apagar medicamento"
    override val deletionTitle = "Apagar %s?"
    override val deletionText = "O medicamento e os lembretes das tomas desaparecem desta lista."
    override val delete = "Apagar"
    override val cancel = "Cancelar"
    override val retry = "Tentar novamente"
    override val invalidName = "Escreva o nome do medicamento."

    override val questionsForProfessionals = "Perguntas para os profissionais de saúde"
    override val questionsIntro = "Marque as perguntas que quer levar à consulta."
    override val clearList = "Limpar"

    override val profile = "Perfil"
    override val yourName = "O seu nome"
    override val yourNameHelp = "Aparece na saudação e na lista que mostra aos profissionais de saúde."
    override val birthDate = "Data de nascimento"
    override val chooseDate = "Escolher data"
    override val textSize = "Tamanho do texto"
    override val normal = "Normal"
    override val large = "Grande"
    override val veryLarge = "Muito grande"
    override val sampleText = "Assim fica o texto."
    override val languageTitle = "Idioma"
    override val portuguese = "Português"
    override val english = "English"
    override val cloudAiTitle = "Leitura inteligente (IA)"
    override val cloudAiToggle = "Usar leitura assistida na nuvem"
    override val cloudAiHelp = "No modo convidado, os registos ficam apenas neste telemóvel e a IA está desativada por predefinição. Com uma conta, está ativada por predefinição. Com a IA ativa e ligação à internet, a aplicação envia fotografias para leitura ou dados dos medicamentos para verificar a lista. Sem IA ou sem ligação, a leitura e a pesquisa de substâncias ativas repetidas são feitas neste telemóvel."
    override val enableCloudAiInline = "Ativar leitura inteligente na nuvem (IA)"
    override val cloudAiPhotoNotice = "Com a IA ativa e ligação à internet, a aplicação envia para a nuvem as fotografias que escolher para leitura."
    override val cloudAiCheckNotice = "Ao ativar a IA, repete a verificação e envia dados dos medicamentos para a nuvem, sem o seu perfil, fotografias ou notas."
    override val about = "Sobre esta aplicação"
    override val aboutText = "Os guias são protótipos e aguardam validação pela ULSBE. " +
        "No modo convidado, os seus registos ficam guardados apenas neste telemóvel. Com uma conta e o seu consentimento, o Firebase (UE) sincroniza o perfil, a medicação, as miniaturas das caixas, as tomas, os contactos e as definições. Pode recuperar noutro telemóvel estes dados, incluindo as tomas dos últimos 14 dias.\n\n" +
        "A IA na nuvem é opcional e independente da sincronização. Por predefinição, está desativada no modo convidado e ativada nas contas. Se estiver ativa, pode enviar fotografias para leitura e dados dos medicamentos para verificar a lista. Pode alterar esta opção nas definições.\n\nProjeto 50+10 · Grupo 14"
    override val version = "Versão %s"

    override fun emergencyCardLabels() = EmergencyCardLabels(
        qrHeader = "VENDANZACARE - CARTÃO DE URGÊNCIA",
        shareHeader = "VendanzaCare - Cartão de Urgência",
        datePrefix = "Data",
        patientPrefix = "Utente",
        contactPrefix = "Contacto",
        emergencyContactPrefix = "Contacto de urgência",
        activeQrHeading = "ATIVA:",
        recentQrHeading = "TERMINADA <=14D:",
        activeShareHeading = "Medicação ativa:",
        recentShareHeading = "Terminada recentemente (últimos 14 dias):",
        noneQr = "- Nenhuma",
        noneShare = "• Nenhuma registada",
        untilWord = "até",
        endedQrWord = "fim",
        endedShareWord = "terminou em",
        moreSuffix = "mais...",
        birthDatePrefix = "Data de nascimento",
        pdfDisclaimer = "Documento informativo gerado pela aplicação VendanzaCare · " +
            "Confirme sempre com o seu profissional de saúde.",
    )

    override fun compatibilityFallbackLabels() = CompatibilityFallbackLabels(
        duplicateTitle = { ingredient -> "Possível princípio ativo repetido ($ingredient)" },
        duplicateDetail = { medA, medB, ingredient ->
            "$medA e $medB contêm $ingredient. Confirme com o seu médico ou farmacêutico antes de fazer qualquer alteração."
        },
    )

    override fun guestImportSummaryText(summary: GuestImportSummary): String {
        val parts = buildList {
            if (summary.medicationCount > 0) {
                add(if (summary.medicationCount == 1) "1 medicamento" else "${summary.medicationCount} medicamentos")
            }
            if (summary.doseCount > 0) {
                add(if (summary.doseCount == 1) "1 toma" else "${summary.doseCount} tomas")
            }
            if (summary.contactCount > 0) {
                add(if (summary.contactCount == 1) "1 contacto" else "${summary.contactCount} contactos")
            }
            if (summary.hasSettings) add("definições")
        }
        if (parts.isEmpty()) return ""
        val participle = when {
            parts.size == 1 && summary.medicationCount == 1 -> "guardado"
            parts.size == 1 && summary.contactCount == 1 -> "guardado"
            parts.size == 1 && summary.doseCount == 1 -> "guardada"
            summary.medicationCount == 0 && summary.contactCount == 0 -> "guardadas"
            else -> "guardados"
        }
        return "Encontrámos ${joinNaturally(parts, " e ")} $participle no modo convidado deste telemóvel."
    }
}

object EnglishStrings : AppStrings {
    override val preferencesUnavailable = "Could not read settings."
    override val questions = "Questions"
    override val searchAnswers = "Search for a validated answer"
    override val questionField = "Write your question"
    override val search = "Search"
    override val dictateQuestion = "Dictate your question"
    override val dictationPrompt = "Say your question."
    override val dictationUnavailable = "Speech recognition is unavailable. You can type your question."
    override val consultationTitle = "Prepare for your appointment"
    override val noAnswer = "We could not find an answer to that question in our guides. Speak with your doctor or pharmacist, or call SNS 24 (808 24 24 24)."
    override val answerTitle = "Answer"
    override val close = "Close"
    override val videoTitle = "Guide video"
    override val watchVideo = "Watch captioned video"
    override val closeVideo = "Close video"
    override val playVideo = "Play"
    override val pauseVideo = "Pause"
    override val replayVideo = "Replay"
    override val videoProgress = "Video position"
    override val rewindTenSeconds = "Rewind 10 seconds"
    override val forwardTenSeconds = "Forward 10 seconds"
    override val noVideo = "The video is unavailable on this phone. You can listen to the guide."
    override val englishSubtitlesNote = "Portuguese narration · English subtitles"
    override val photoStep = "Photo and automatic reading"
    override val detailsStep = "Medicine details"
    override val timesStep = "Reminder times"
    override val stepPhoto = "1. Photo"
    override val stepDetails = "2. Details"
    override val stepTimes = "3. Times"
    override val enterManually = "Enter manually"
    override val nextStep = "Next"
    override val previousStep = "Previous"
    override val done = "Done"
    override val addPhoto = "Take photo"
    override val ingredient = "Active ingredient"
    override val strength = "Printed strength"
    override val form = "Form"
    override val readPhoto = "Analysing the photo…"
    override val ocrEmpty = "Could not identify a single medicine. You can enter the details or photograph one box at a time."
    override val ocrReviewCloud = "Scan complete. Check the name, strength and form against the box or treatment guide."
    override val ocrReviewOffline = "On-device scan complete. Check the name, strength and form against the box or treatment guide."
    override val suggestedTimesNotice = "Suggested from scan: confirm or adjust the times."
    override val ocrFailed = "Could not read the photo. Try again with more light."
    override val timeInMinutes = "Hours and minutes"
    override val timeExample = "For example, 08:30"
    override val invalidTime = "Enter a valid time, for example 08:30."
    override val day = "Day"
    override val month = "Month"
    override val year = "Year"
    override val increase = "Increase"
    override val decrease = "Decrease"
    override val accountProfile = "Profile and account"
    override val openAccount = "Sign in or create an account"
    override val manageAccount = "Manage account"
    override val accountTitle = "My account"
    override val create = "Create account"
    override val signIn = "Sign in"
    override val accountInstructions = "You can continue as a guest offline on this phone only. With an account, your data syncs privately to the cloud (Firebase EU) so you can recover it if you change or lose your phone."
    override val profileInstructions = "Your name and date of birth identify whose list this is. Your medication, dose logs, contacts and settings are saved on this phone and synced privately to your account."
    override val cloudConsentLabel = "I agree to privately store my profile, medication, contacts and settings in the cloud (Firebase EU) so I can recover them if I change or lose my phone."
    override val cloudConsentRequired = "Please confirm your consent to store your data in your account, or continue as a guest."
    override val cloudSyncPrivacyNote = "Saved on this phone and synced privately to your account (Firebase EU)."
    override val contactsSyncedInCloud = "Contacts are saved on this phone and synced privately to your account."
    override val email = "Email"
    override val password = "Password"
    override val showPassword = "Show password"
    override val hidePassword = "Hide password"
    override val dateExample = "Day/month/year, for example 12/03/1948"
    override val saveProfile = "Save profile"
    override val invalidEmail = "Enter a valid email address."
    override val invalidPassword = "Enter your password. Use at least 6 characters for a new account."
    override val enterCurrentPassword = "Enter your current password."
    override val invalidProfileName = "Enter your name."
    override val invalidDate = "Check the day, month and year of birth."
    override val invalidTreatmentDate = "Check the day, month and year of the treatment end date."
    override val saved = "Details saved."
    override val alreadyRegistered = "I already have an account"
    override val continueAsGuest = "Continue as a guest"
    override val signOut = "Sign out"
    override val signOutSubtitle = "Keeps your data safe in the cloud."
    override val sample = "Aa"
    override val brand = "VendanzaCare"
    override val doseWriteFailed = "Could not save this dose."
    override val medicationSaveFailed = "Could not save the medicine."
    override val medicationDeleteFailed = "Could not delete the medicine."
    override val contactSaveFailed = "Could not save the contact."
    override val contactDeleteFailed = "Could not delete the contact."
    override val medicationReadFailed = "Could not load the medication list."
    override val contactReadFailed = "Could not load contacts."
    override val accountsUnavailable = "Accounts are unavailable in this installation. You can use the app as a guest."
    override val profileReadFailed = "Could not load the profile."
    override val profileIncomplete = "Complete your account details."
    override val sessionChanged = "Your session changed. Open your account."
    override val signInAgain = "Sign in again."
    override val profileUnsaved = "Your profile could not be saved. Check your connection and try again in Account."
    override val offline = "No connection. Try again or continue as a guest."
    override val accountExists = "This email already has an account. Choose Sign in."
    override val accountError = "Could not sign in or create the account. Check your email and password."
    override val wrongPassword = "The password is incorrect. Please try again."
    override val recentLoginRequired = "For security, sign out and sign in again before deleting your account."
    override val deleteDataFailed = "Could not delete your data right now. Check your connection and try again."
    override val deleteAccountFailed = "Could not delete your account right now. Check your connection and try again."
    override val dataAndPrivacyTitle = "Session and privacy"
    override val dataAndPrivacyIntro = "You can delete just your records or delete your account as well."
    override val deleteAllDataSubtitle = "Removes your records and keeps your account active."
    override val deleteAccountSubtitle = "This cannot be undone. Your password is required."
    override val deleteAllDataButton = "Delete all data"
    override val deleteAllDataTitle = "Delete all data?"
    override val deleteAllDataBody = "All medication, photos, dose logs, personal contacts and selected questions will be erased from the cloud and this phone. Your account and profile remain active."
    override val deleteAllDataConfirm = "Delete data"
    override val deleteAllDataInProgress = "Deleting your data…"
    override val deleteAllDataSuccess = "All your data has been deleted."
    override val deleteAccountButton = "Delete account permanently"
    override val deleteAccountTitle = "Delete account permanently?"
    override val deleteAccountBody = "This action cannot be undone. Your profile, all cloud-synced data, this account's data on this phone and your login will be permanently deleted. Guest mode data on this phone is not affected."
    override val deleteAccountPasswordPrompt = "Confirm your current password to continue."
    override val deleteAccountConfirm = "Delete account"
    override val deleteAccountInProgress = "Deleting account…"
    override val accountDeletedSuccess = "Account permanently deleted."
    override val guestImportTitle = "Guest mode data"
    override val guestImportButton = "Import into this account"
    override val guestImportSettingsLink = "Import guest mode data"
    override val guestImportEmptyListOne = "Import 1 medicine from guest mode"
    override val guestImportEmptyListMany = "Import %d medicines from guest mode"
    override val guestImportConfirmTitle = "Import guest mode data?"
    override val guestImportConfirmBody = "The items found on this phone will be copied into your account and synced to the cloud. Your guest mode data stays untouched on this phone."
    override val guestImportConfirmAction = "Import now"
    override val guestImportInProgress = "Importing and syncing…"
    override val guestImportSuccess = "Data imported into your account. Cloud sync will finish as soon as you have an internet connection."
    override val guestImportFailed = "Could not import your data right now. Please try again."
    override val language = AppLanguages.EN
    override val locale = "en-GB"

    override val start = "Home"
    override val guides = "Guides"
    override val medication = "Medication"
    override val settings = "Settings"
    override val back = "Back"

    override val goodMorning = "Good morning"
    override val goodAfternoon = "Good afternoon"
    override val goodEvening = "Good evening"
    override val dailyDoses = "Today's doses"
    override val next = "Next"
    override val nextDose = "Next dose"
    override val tomorrow = "tomorrow"
    override val now = "now"
    override val inMinutes = "in %d minutes"
    override val inHoursMinutes = "in %d h %d min"
    override val viewMedications = "Open my medication"
    override val noMedicationTitle = "No medication yet"
    override val noMedicationText = "Add your medicines once. Your list will always be ready to show at appointments or in emergencies."
    override val noActiveMedicationsTitle = "No active treatments"
    override val noActiveMedicationsText = "You can review past treatments in your medication list."
    override val noUpcomingDoses = "No more doses scheduled for today"
    override val addToList = "Add to my list"
    override val doseDue = "Time to take"
    override val minutesAgo = "%d minutes ago"
    override val hoursMinutesAgo = "%d h %d min ago"
    override val markedTaken = "I've taken it"
    override val taken = "Taken"
    override val pendingDose = "Not taken"
    override val scheduleHelp = "Tap a medicine to mark it as taken."

    override val helpNow = "Need help now?"
    override val helpNowText = "If life is in danger, call 112."
    override val call112 = "Call 112"
    override val callSns24 = "SNS 24 · 808 24 24 24"
    override val share = "Show"
    override val emergencyCard = "Emergency card"
    override val emergencyCardButton = "Emergency card & QR"
    override val emergencyCardSubtitle = "Medication summary and offline QR code to show at the hospital."
    override val emergencyCardActive = "Active medication"
    override val emergencyCardRecent = "Recently finished (last 14 days)"
    override val emergencyCardContact = "Emergency contact"
    override val qrTapToEnlarge = "Offline QR code: tap to enlarge"
    override val qrFullScreenTitle = "Emergency QR code"
    override val qrFullScreenHint = "Show this code to your doctor or nurse. Works offline."
    override val shareSummary = "Share summary"
    override val exportPdf = "Export PDF"
    override val exportingPdf = "Generating PDF…"
    override val pdfExportError = "Could not create or share the PDF. Try again or share the summary."
    override val noActiveMedications = "No active medication listed."
    override val checkCompatibility = "Check compatibility"
    override val compatibilityTitle = "Medication list check"
    override val checkingCompatibility = "Checking your medication…"
    override val compatibilityCloudSource = "Smart AI check"
    override val compatibilityOfflineSource = "Offline check"
    override val compatibilityNoIssues = "No known alerts were found in this list."
    override val compatibilityOfflineNoDuplicates = "The check on this phone found no duplicate active ingredients. Checking for possible drug interactions requires an internet connection and cloud AI."
    override val compatibilityDisclaimer = "This check does not replace your doctor or pharmacist. Never change or stop a medicine without professional advice."
    override val adherenceTitle = "Last 7 days summary"
    override val adherenceCount = "%1\$d of %2\$d doses recorded"
    override val adherenceCountOne = "%1\$d of %2\$d dose recorded"
    override val adherenceDayStatus = "%1\$s: %2\$d of %3\$d"
    override val shareQuestions = "Show %d questions"
    override val shareQuestionsAction = "Share questions"
    override val shareOneQuestion = "Show 1 question"
    override val otherContacts = "Other contacts"

    override val emergencyContacts = "Emergency contacts"
    override val contactsIntro = "Tap a contact to call. The phone shows the number before dialling."
    override val nationalNumbers = "National numbers"
    override val emergency = "Emergency"
    override val emergencyText = "Fire brigade, ambulance (INEM) and police. Free, at any time."
    override val sns24 = "SNS 24"
    override val sns24Text = "Health questions, at any time. A health professional tells you what to do."
    override val poisonCentre = "Poison Centre"
    override val poisonCentreText = "If you took too much medicine or swallowed something toxic."
    override val myContacts = "My contacts"
    override val emptyContacts = "Add the numbers you want close at hand: your local fire brigade, a relative, " +
        "the health centre, the pharmacy."
    override val addContact = "Add contact"
    override val fromPhone = "Choose from the phone's contacts"
    override val newContact = "New contact"
    override val editContact = "Edit contact"
    override val contactName = "Name"
    override val contactNameHelp = "E.g. Fire brigade, Daughter Ana, Health centre."
    override val number = "Phone number"
    override val numberHelp = "The number you dial on the phone."
    override val invalidNumber = "Write a phone number."
    override val contactSuggestions = listOf("Fire brigade", "Family", "Health centre", "Pharmacy", "Neighbour")
    override val dial = "Call %s"
    override val deleteContact = "Delete contact"
    override val deleteContactText = "This personal contact will be removed from your emergency contacts list."
    override val contactsOnPhoneOnly = "Contacts stay on this phone only."
    override val noContacts = "The phone's contacts could not be opened."

    override val notificationTitle = "Time to take: %s"
    override val notificationText = "It is time for your medication."
    override val inTenMinutes = "In 10 min"

    override val guidesTitle = "Health guides"
    override val guidesIntro = "Practical guidance for staying safe at home and in hospital."
    override val contentUnavailable = "Content unavailable"
    override val contentUnavailableText = "The content file did not load. Restart the app."
    override val topic = "Guide"
    override val topicMissing = "Guide not found"
    override val topicMissingText = "This guide no longer exists in this version of the app."
    override val listen = "Listen"
    override val stop = "Stop"
    override val voiceUnavailable = "No voice on this phone"
    override val chooseQuestions = "Choose questions for the appointment"
    override val resetChecklist = "Reset"
    override val itemChecked = "Checked."
    override val itemUnchecked = "Unchecked."
    override fun checklistProgress(checked: Int, total: Int) = "$checked of $total checked"
    override val correctAnswer = "Correct."
    override fun incorrectAnswer(correctOption: String) = "Incorrect. The correct answer is “$correctOption”"
    override fun quizResult(score: Int, total: Int) = "You got $score out of $total right. " +
        if (score == total) "Well done!" else "Review the explanations and try again."

    override val myMedication = "My medication"
    override val emptyListTitle = "The list is empty"
    override val emptyListText = "Write the medicine name, the dose and the times you take it. Then show the list at " +
        "appointments, at the emergency department and in hospital."
    override val listOnPhoneOnly = "The list stays on this phone only."
    override val medicationsInList = "%d medicines in this list."
    override val oneMedicationInList = "1 medicine in this list."
    override val noTimes = "No times set: no reminders"
    override val addMedication = "Add medicine"
    override val remindersDisabled = "Reminders are turned off on this phone. Allow notifications in Android settings " +
        "to get dose alerts."
    override val enableNotifications = "Turn on notifications"
    override val sameIngredientAs = "Same as %1\$s: both contain %2\$s."
    override val identicalTo = "Same as %s: the same active ingredient."
    override val overlapAdvice = "Talk to a health professional, such as your pharmacist."

    override val newMedication = "New medicine"
    override val edit = "Edit"
    override val name = "Name"
    override val nameHelp = "E.g. Paracetamol. The box may carry a different name."
    override val dose = "Dose to take"
    override val doseHelp = "E.g. 1 tablet, 5 drops."
    override val times = "Times"
    override val timesHelp = "Tap the times you take it. Each time gets a reminder."
    override val morning = "Morning"
    override val lunch = "Lunch"
    override val dinner = "Dinner"
    override val bedtime = "Bedtime"
    override val otherTime = "Other time"
    override val chooseTime = "Choose the time"
    override val removeTime = "Remove %s"
    override val repeatByInterval = "Repeat by interval"
    override val repeatByIntervalHelp = "Choose how often you take it and the first dose time."
    override val firstDose = "First dose"
    override val everyHours = "Every %dh"
    override val endDateOptional = "End date (optional)"
    override val endDateHelp = "For short courses such as antibiotics. Reminders stop automatically after this date."
    override val suggestedEndDateNotice = "Duration suggested from scan: confirm or adjust the end date."
    override val noLimit = "No limit"
    override val daysCount = "%d days"
    override val takeUntil = "Take until %s"
    override val finishedTreatments = "Finished treatments"
    override val finishedOn = "Finished on %s"
    override val ok = "OK"
    override val photographyHelp = "Take a photo of the medicine box or treatment guide. The app fills in the details automatically for you."
    override val takePhoto = "Take a photo"
    override val useCamera = "with the camera"
    override val fromGallery = "From gallery"
    override val existingPhoto = "choose a photo"
    override val retakePhoto = "Take another"
    override val removePhoto = "Remove photo"
    override val savingPhoto = "Saving the photo…"
    override val photoFailed = "That photo could not be opened. Please try again."
    override val noCamera = "This phone has no camera app. Choose a photo from the gallery."
    override val note = "Note (optional)"
    override val noteHelp = "E.g. on an empty stomach, at bedtime."
    override val save = "Save"
    override val deleteMedication = "Delete medicine"
    override val deletionTitle = "Delete %s?"
    override val deletionText = "The medicine and its dose reminders disappear from this list."
    override val delete = "Delete"
    override val cancel = "Cancel"
    override val retry = "Try again"
    override val invalidName = "Write the medicine name."

    override val questionsForProfessionals = "Questions for your health professionals"
    override val questionsIntro = "Select the questions you want to take to your appointment."
    override val clearList = "Clear the list"

    override val profile = "Profile"
    override val yourName = "Your name"
    override val yourNameHelp = "Shown in the greeting and on the list you show health professionals."
    override val birthDate = "Date of birth"
    override val chooseDate = "Choose date"
    override val textSize = "Text size"
    override val normal = "Normal"
    override val large = "Large"
    override val veryLarge = "Very large"
    override val sampleText = "This is how text will look."
    override val languageTitle = "Language"
    override val portuguese = "Português"
    override val english = "English"
    override val cloudAiTitle = "Smart AI reading"
    override val cloudAiToggle = "Use cloud-assisted reading"
    override val cloudAiHelp = "In guest mode, records are stored only on this phone and AI is off by default. With an account, AI is on by default. When AI is on and you are online, the app sends photos for reading or medication details for a list check. Without AI or an internet connection, this phone reads photos and checks for duplicate active ingredients locally."
    override val enableCloudAiInline = "Turn on smart reading with cloud AI"
    override val cloudAiPhotoNotice = "When AI is on and you are online, the app sends the photos you choose to scan to the cloud."
    override val cloudAiCheckNotice = "Turning on AI repeats the check and sends medication details to the cloud without your profile, photos or notes."
    override val about = "About this app"
    override val aboutText = "Prototype guides await ULSBE validation. " +
        "In guest mode, your records are stored only on this phone. With an account and your consent, Firebase (EU) syncs your profile, medication list, box thumbnails, dose logs, contacts and settings. You can restore these details on another phone, including the last 14 days of dose logs.\n\n" +
        "Cloud AI is optional and separate from sync. It is off by default in guest mode and on by default for accounts. When enabled, it can send photos for reading and medication details for list checks. You can change this in Settings.\n\nProjeto 50+10 · Group 14"
    override val version = "Version %s"

    override fun emergencyCardLabels() = EmergencyCardLabels()

    override fun compatibilityFallbackLabels() = CompatibilityFallbackLabels()

    override fun guestImportSummaryText(summary: GuestImportSummary): String {
        val parts = buildList {
            if (summary.medicationCount > 0) {
                add(if (summary.medicationCount == 1) "1 medicine" else "${summary.medicationCount} medicines")
            }
            if (summary.doseCount > 0) {
                add(if (summary.doseCount == 1) "1 dose" else "${summary.doseCount} doses")
            }
            if (summary.contactCount > 0) {
                add(if (summary.contactCount == 1) "1 contact" else "${summary.contactCount} contacts")
            }
            if (summary.hasSettings) add("settings")
        }
        if (parts.isEmpty()) return ""
        return "We found ${joinNaturally(parts, " and ")} saved in guest mode on this phone."
    }
}

private fun joinNaturally(parts: List<String>, conjunction: String): String = when (parts.size) {
    0 -> ""
    1 -> parts.first()
    else -> parts.dropLast(1).joinToString(", ") + conjunction + parts.last()
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { PortugueseStrings }

fun stringsFor(language: String): AppStrings =
    if (AppLanguages.normalize(language) == AppLanguages.EN) EnglishStrings else PortugueseStrings
