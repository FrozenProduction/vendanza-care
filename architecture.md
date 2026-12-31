# Arquitetura do VendanzaCare

A unidade curricular de Programação de Dispositivos Móveis (PDM) abrange toda a aplicação Android e a respetiva Clean Architecture. O módulo Gradle [`:app`](app/build.gradle.kts) usa Kotlin e Jetpack Compose no pacote `pt.upca.vendanzacare`.

A aplicação adota o padrão MVVM. O Room guarda os registos no telemóvel e permite consultá-los sem ligação à internet. A sincronização com o Firestore depende de uma conta. A leitura de embalagens e a verificação de medicação têm alternativas locais.

## Pacotes e dependências

| Pacote | Responsabilidade |
|---|---|
| `models/` | Tipos partilhados para contas, medicação, tomas, contactos, guias, leitura de texto e sincronização. `AppLanguages`, `NationalContacts` e `UiError` têm ficheiros próprios. O ficheiro `CloudSyncModels.kt` inclui `FirestoreSchema`. |
| `domain/` | Regras de medicação, alarmes, adesão, cartão de urgência, escala do texto e análise de legendas WebVTT. Inclui `MedicationExtractor`, `CompatibilitySanitizer` e `QuestionMatcher`. O `GuideQuizRules` valida os questionários e calcula a pontuação. |
| `database/` | Base de dados Room, entidades, interfaces de acesso a dados (DAO) e migrações. |
| `repositories/` | Acesso aos dados com Room e `SharedPreferences`, sincronização, importação e eliminação de dados. Inclui os contratos de fotografia, código QR, leitura, compatibilidade e exportação do cartão em PDF (`EmergencyPdfExporter`). |
| `services/` | Integração com o Firestore em `cloud/`, leitores em `ocr/` e lembretes em `reminders/`. O pacote `services/local/` gere ficheiros e recursos e inclui o `EmergencyCardPdfGenerator`. |
| `ui/` | Ecrãs e modelos de apresentação por funcionalidade. Partilha a gestão da sessão, a navegação, os componentes, o tema e os textos. Em `ui/guides/detail/`, o `GuideChecklistCard` apresenta a lista de verificação e o `GuideQuizCard` apresenta o questionário. |

### Limites verificados

O teste `ArchitectureBoundaryTest` verifica as importações nos ficheiros Kotlin.

- Os pacotes `models/` e `domain/` não importam Android, AndroidX ou Firebase.
- O pacote `repositories/` não importa componentes de `ui/`.
- O pacote `ui/` não importa diretamente Room, Firebase, `database/` ou `services/`.

As principais dependências a explicitar são as seguintes.

- Em `domain/`, `CompatibilitySanitizer` usa `JsonParser` da biblioteca `Gson` para ler e validar a resposta de compatibilidade.
- Em `services/reminders/`, `AlarmReceiver` usa `stringsFor` de `ui/util/` para obter os textos das notificações no idioma escolhido e `MainActivity` para abrir a aplicação a partir da notificação.
- Em `ui/session/`, `SessionViewModel` recebe diretamente o `CloudSyncCoordinator` de `repositories/`. Usa-o para enviar preferências e observar alterações sincronizadas.
- Em `database/`, `LegacyPrefsMigration` usa `LocalStoragePaths` de `services/local/` para localizar as preferências antigas de cada utilizador.
- Em `repositories/`, `SharedPreferencesRepository` usa `LocalStoragePaths` para localizar as preferências de cada utilizador.
- A interface partilha os contratos de fotografia, geração de códigos QR e exportação de PDF através de três `CompositionLocal` (`LocalPhotos`, `LocalQrEncoder` e `LocalPdfExporter`). O `MedicationDetailView` usa `LocalPhotos.current` para importar e confirmar fotografias e eliminar capturas provisórias.

### Arranque e estado dos ecrãs

[VendanzaApp](app/src/main/java/pt/upca/vendanzacare/VendanzaApp.kt) inicializa o Dagger Hilt e observa a sessão ativa. Quando muda o utilizador, reinicia a observação da medicação e da sincronização. As alterações à lista de medicamentos atualizam os lembretes.

[AppModule](app/src/main/java/pt/upca/vendanzacare/AppModule.kt) fornece a base de dados, os DAO, os repositórios e os serviços Android. Sem `app/google-services.json`, a aplicação usa as implementações locais e mantém indisponíveis os serviços Firebase.

[MainActivity](app/src/main/java/pt/upca/vendanzacare/MainActivity.kt) aloja a navegação em Compose. Seleciona a maior taxa de atualização suportada pelo ecrã à resolução atual. Indica essa preferência ao Android, que determina a taxa efetiva. A partir do Android 15, ativa `frameRateBoostOnTouchEnabled`.

O método `onTrimMemory` limpa a memória temporária das miniaturas quando há pouca memória ou a interface deixa de estar visível.

Os modelos de apresentação publicam o estado através de `StateFlow`. Em Compose, o estado é observado através de `collectAsStateWithLifecycle`, respeitando o ciclo de vida do ecrã. O tipo `ResultWrapper` distingue `Loading`, `Success` e `Error(UiError)`. A interface `@Immutable AppStrings` fornece os textos através de `PortugueseStrings` e `EnglishStrings`.

O ficheiro [app/compose_compiler_config.conf](app/compose_compiler_config.conf) indica ao compilador que trate `pt.upca.vendanzacare.models.*`, `pt.upca.vendanzacare.domain.*` e `java.util.Locale` como estáveis. Assim, o Compose pode evitar recomposições quando os dados se mantêm. Na versão de distribuição, `androidx.profileinstaller` instala os perfis de desempenho incluídos em `assets/dexopt/baseline.prof`.

## Privacidade e armazenamento

### Modo convidado e conta

No modo convidado (`local_guest`), a aplicação guarda os registos no telemóvel e permite consultá-los e alterá-los sem internet. O ditado opcional depende do serviço de voz do Android. O `CloudSyncCoordinator` e o `FirestoreSyncGateway` impedem a sincronização dos registos deste utilizador.

A preferência inicial do convidado é `cloudAiEnabled = false`. Após ler o aviso de envio de dados, pode ativar a IA na nuvem com um toque. A opção está disponível na leitura de fotografias e na verificação de compatibilidade. A ativação permite enviar a imagem escolhida ou os campos da medicação necessários à verificação. Os registos do convidado continuam fora do Firestore.

A criação de conta em `AccountView.kt` exige consentimento explícito para sincronizar os dados. No protótipo, a IA na nuvem começa ativa com conta e pode ser desligada nas definições. Os [requisitos para utilização em produção](docs/contexto-e-ambito.md) preveem uma escolha explícita por serviço e aprovação institucional.

### Organização dos dados

| Armazenamento | Dados e isolamento |
|---|---|
| Firebase Authentication | Autenticação por e-mail e palavra-passe. O identificador da sessão (UID) distingue os utilizadores. |
| Firestore `users/{uid}` | Campos obrigatórios `nomeUtilizador`, `dataNascimento`, `email` e `createdAt`. O servidor fixa a data de criação. As definições opcionais são `language`, `textScale`, `selectedQuestions` (até 50 itens) e `cloudAiEnabled`. |
| Subcoleções de `users/{uid}/` | `medications/{medId}` admite até 24 horários, `endDate` opcional e uma miniatura `photoBase64`. As tomas ficam em `doses/{doseDocId}` e os contactos em `contacts/{contactId}`. |
| Room `vendanzacare.db` | Tabelas `medicamentos`, `tomas` e `contactos`. As chaves primárias incluem `userId` e as consultas separam os registos por utilizador. |
| Ficheiros e `SharedPreferences` | Fotografias em `files/fotos/<uid>/`, imagens provisórias em `cache/fotos/<uid>/` e preferências separadas por UID. |

A equipa configurou a localização europeia `eur3` do Cloud Firestore na Firebase Console. As [regras do Firestore](docs/firestore.rules) controlam o acesso e validam os campos, sem definir a localização. As regras verificam o formato ISO `YYYY-MM-DD` e os intervalos do mês e do dia. Os formulários de introdução de dados e as regras de domínio da aplicação validam a data completa no calendário.

O `PhotoStorage` limita as miniaturas a 480 píxeis no lado maior e 140 000 caracteres em Base64. As regras admitem até 150 000 caracteres. A comparação do conteúdo evita voltar a guardar miniaturas idênticas. O manifesto desativa a cópia de segurança automática do Android (`android:allowBackup="false"`).

### Esquema e migrações do Room

A base de dados mantém a versão 2. A anotação `@ColumnInfo` liga os nomes originais das colunas às propriedades Kotlin de `MedicationEntity`, `DoseEntity` e `ContactEntity`. A migração `VendanzaDatabase.MIGRATION_1_2` acrescenta `fimTratamento TEXT NOT NULL DEFAULT ''` sem apagar os registos existentes.

Antes de ler os dados, os repositórios recorrem a `DatabaseBootstrap.ensureMigrated`. O `LegacyPrefsMigration` transfere os dados das preferências antigas uma vez por utilizador.

## Sincronização e recuperação

O `FirestoreSyncGateway` observa as alterações com `addSnapshotListener`. O `callbackFlow` transmite os resultados e `awaitClose` remove a subscrição quando a observação termina.

Os três repositórios conciliam as alterações recebidas do Firestore com os registos locais. Cada repositório usa o seu `localMutex` e liberta o bloqueio antes de comunicar com a rede.

- `RoomMedicationRepository` e `RoomContactRepository` registam as gravações em curso em `pendingSaves`.
- `RoomDoseRepository` regista cada alteração em `pendingMarks` por utilizador, dia e chave de toma.

Assim, uma atualização intermédia do Firestore não desfaz uma alteração local ainda em curso.

### Coleções vazias e dados apagados

O `CloudSyncCoordinator` inicia três subscrições de coleções (`medications`, `doses`, `contacts`) e uma subscrição do perfil e das preferências. Antes de as iniciar, consulta `hasSyncedWithCloud` para a conta nesse telemóvel. As três coleções partilham a mesma decisão inicial.

- Na primeira sincronização, uma coleção remota vazia pode receber os registos locais existentes.
- Após uma sincronização anterior, uma coleção vazia já não desencadeia esse envio automático. Esta proteção evita repor dados eliminados noutro dispositivo a partir de uma cópia local desatualizada.

### Conservação das tomas

O `RoomDoseRepository` fixa a data de corte 14 dias antes da data atual (`RETENTION_DAYS`). Ao marcar ou desmarcar uma toma e ao sincronizar as tomas, elimina do telemóvel os registos anteriores a essa data. Tanto a conservação local como a leitura no Firestore incluem o dia de corte.

**A janela de leitura não apaga registos no servidor.** A eliminação automática por prazo de validade (TTL) no servidor fica para trabalho futuro.

### Importação do modo convidado

O utilizador decide se quer copiar os registos do modo convidado para a conta. O ficheiro [GuestImportModels.kt](app/src/main/java/pt/upca/vendanzacare/models/GuestImportModels.kt) define `GuestImportSummary` para os dados disponíveis e `GuestImportResult` para o resultado. O `DefaultGuestDataImporter` mantém os originais de `local_guest` no telemóvel.

1. Identifica medicamentos e contactos repetidos pelo identificador ou pela assinatura normalizada.
2. Copia fotografias JPEG verificadas com `PhotoStorage.copyPhotoFromGuest`, sem voltar a comprimi-las.
3. Associa as tomas aos identificadores dos medicamentos na conta de destino. Inclui as tomas desde a data de corte, 14 dias antes da importação, inclusive.
4. Ao importar as definições, copia a escala do texto e o idioma e reúne até 50 perguntas selecionadas. Só mantém a IA na nuvem ativa se já estivesse ativa nos dois perfis. O progresso nas listas de verificação permanece no perfil de origem.

Quando há ligação à internet, a aplicação tenta sincronizar os registos importados com o Firestore. A conclusão da importação local não garante a confirmação de todas as gravações no servidor. Fica para trabalho futuro a repetição automática das tentativas de sincronização com `WorkManager`.

### Eliminação de dados e da conta

O `DefaultAccountDataManager` disponibiliza duas operações relacionadas com o direito ao apagamento previsto no artigo 17.º do RGPD.

- **Apagar todos os dados** (`deleteAllAccountData`) elimina a medicação, as tomas, os contactos e a seleção de perguntas na nuvem. Em seguida, limpa os registos locais da conta, as fotografias, as imagens provisórias e os lembretes. Mantém o perfil, a conta e a sessão.
- **Apagar conta permanentemente** (`deleteAccount`) volta a autenticar o utilizador com a palavra-passe atual. Elimina também o perfil `users/{uid}` e as preferências locais. Por fim, remove a conta no Firebase Authentication.

Ambas as operações apagam o progresso da conta nas listas de verificação e eliminam da cache o PDF exportado pela conta. A aplicação revoga as permissões de leitura do URI antes de apagar o ficheiro. Se ainda existir o PDF de versões anteriores na raiz de `cache/exports/`, aplica-lhe o mesmo procedimento. Os dados de `local_guest` ficam intactos. As cópias guardadas noutras aplicações ficam fora do controlo do VendanzaCare.

O `FirestoreSyncGateway` consulta o servidor com `Source.SERVER` antes de iniciar a eliminação. Se a leitura falhar, a aplicação mantém os dados locais.

No plano Firebase Spark, o cliente elimina até 400 documentos por lote. Cada lote é atómico, mas não existe uma transação única entre lotes, armazenamento local e Firebase Authentication. Se a ligação falhar a meio, alguns lotes podem já ter sido eliminados. A operação pode ficar incompleta e exigir nova tentativa.

## Medicação e segurança

### Registo e leitura

O ecrã `MedicationDetailView.kt` organiza a ficha em três passos.

1. **Foto.** A câmara ou a galeria fornece a imagem ao `OcrReaderViewModel`. O utente também pode optar pelo preenchimento manual.
2. **Dados.** O utente revê nome, princípio ativo, dosagem, forma, dose e nota. Pode ouvir os dados e consultar a imagem e a origem da leitura. Os campos vazios da leitura preservam o texto já introduzido, salvo se a leitura identificar outro medicamento. Nesse caso, `MedicationDraft.applyExtraction` em `OcrReaderViewModel.kt` reinicia o rascunho. Ao editar uma ficha existente, pode guardá-la neste passo se a leitura não tiver aplicado sugestões de horários ou de data de fim.
3. **Horas.** O utente pode escolher atalhos (`08:00`, `13:00`, `20:00` e `22:00`) ou indicar as horas. Pode ainda gerar intervalos de 6, 8, 12 ou 24 horas a partir da primeira toma. A data de fim é opcional, com atalhos para 7, 10 ou 14 dias.

A ficha e o repositório guardam até 24 horários distintos por medicamento e por dia. O limite `MedicationRules.MAX_MEDICATION_TIMES` corresponde ao das regras do Firestore.

Com a opção ativa, rede e Firebase configurado, o `FirebaseGeminiBoxReader` usa o Firebase AI Logic (`GenerativeBackend.googleAI()`). O leitor usa o modelo `gemini-3.5-flash-lite` com temperatura zero, esquema JSON e limite de 12 segundos. As instruções pedem que deixe o princípio ativo vazio quando este estiver oculto, sem o deduzir da marca.

Se o serviço estiver desativado, falhar ou não identificar o medicamento, o leitor tenta a via local. O `MlKitBoxOcrReader` reconhece o texto e o `MedicationExtractor` consulta um dicionário experimental com 76 associações entre marcas e princípios ativos. A consulta local permite sugerir uma substância a partir da marca.

O extrator trata frações como uma unidade, respeita negações e dá prioridade a horas explícitas compatíveis com o intervalo. Não cria alarmes para indicações em `S.O.S.` nem para horas de impressão isoladas. A [documentação de IA](ai/README.md) descreve as regras de extração e os ensaios com textos e rótulos sintéticos.

### Compatibilidade

A verificação requer pelo menos dois medicamentos ativos. O `CompatibilitySanitizer` exclui os campos do perfil, fotografias e notas livres. Os campos editáveis de medicação não passam por uma pesquisa de dados pessoais.

Sem internet ou com a IA desligada, `MedicationRules.findOverlaps` procura princípios ativos repetidos. A pesquisa de possíveis interações exige internet e IA na nuvem ativa. O `FirebaseCompatibilityChecker` analisa também os horários. O `CompatibilityDialog` apresenta sempre um aviso clínico fixo com o resultado, independentemente do texto devolvido pelo modelo.

### Cartão de urgência e adesão

O `EmergencyCardFormatter` prepara um resumo da medicação ativa, dos tratamentos terminados nos últimos 14 dias e do contacto principal. O `QrCodeGenerator` usa `com.google.zxing:core` para criar localmente o código QR com até 900 caracteres.

O utente pode partilhar o resumo em texto ou escolher **Exportar PDF**. O `EmergencyCardPdfGenerator` usa a classe nativa `PdfDocument` do Android para gerar, sem internet, um documento A4 com o código QR na primeira página. O ficheiro fica em `cache/exports/<hash>/vendanzacare-medicacao.pdf`. O nome da pasta corresponde aos primeiros 16 caracteres hexadecimais do resumo SHA-256 do UID, sem expor o identificador no caminho.

O `FileProvider` fornece o URI do PDF. O VendanzaCare concede à aplicação escolhida permissão temporária de leitura. Antes de substituir o PDF do mesmo utilizador ou de o eliminar por qualquer das duas opções de apagamento, revoga as permissões de leitura associadas ao URI.

O `AdherenceCalculator` estima a adesão nos últimos 7 dias a partir das tomas registadas e dos horários atuais. Respeita a data de fim de cada tratamento. A contagem começa no primeiro dia com uma toma correspondente ou, na sua ausência, no dia atual.

**O resumo não reconstitui o histórico do plano de medicação.** O Room v2 não guarda a data de criação de cada medicamento nem as versões anteriores dos horários. Uma alteração hoje pode mudar o número de tomas previstas para dias anteriores. Guardar `createdAt` por medicamento e o histórico de horários permitiria melhorar a estimativa.

## Lembretes e mudança de dia

O `AlarmReminderScheduler` agenda as tomas dos tratamentos ativos, incluindo o último dia indicado. Sem permissão para alarmes exatos, usa alarmes inexatos. Após a data de fim, o tratamento sai do ecrã Início e passa para a lista de tratamentos terminados.

- O `BootReceiver` reage ao reinício do telemóvel e à atualização da aplicação. Também reagenda os alarmes quando muda a hora, o fuso horário ou a permissão para alarmes exatos.
- Antes de notificar, o `AlarmReceiver` verifica a sessão, o medicamento e o horário. Usa a data original da toma para verificar a validade do tratamento e consultar o registo.
- O `DoseActionReceiver` permite registar «Já tomei» ou adiar 10 minutos. Se o adiamento passar da meia-noite, mantém a data original da toma.

O ficheiro [ReceiverWork.kt](app/src/main/java/pt/upca/vendanzacare/services/reminders/ReceiverWork.kt) define a extensão `BroadcastReceiver.runOnIo`. Esta usa `goAsync()`, executa o trabalho em `Dispatchers.IO` e conclui a operação em `finally`.

O `VendanzaCareApp` chama `MedicationViewModel.refreshDay()` no regresso ao primeiro plano e a cada 30 segundos.

## Guias, vídeos e acessibilidade

Os ficheiros `conteudo.json` e `conteudo_en.json` incluem 12 guias com 52 secções. As 17 perguntas de quatro temas estão em `perguntas.json` e `perguntas_en.json`. O `QuestionMatcher` está implementado e testado, mas os ficheiros ainda não incluem respostas aprovadas pela ULSBE. A pesquisa encaminha o utente para o médico, o farmacêutico ou o SNS 24.

As listas de verificação interativas de `cirurgia` e `quedas` funcionam sem internet. O `SharedPreferencesRepository` guarda os itens assinalados em `SharedPreferences`, por UID e por guia. O progresso fica apenas no telemóvel.

Os questionários de autoavaliação de `erros` e `prevencao` funcionam sem internet e apresentam uma explicação após cada resposta. O `rememberSaveable` mantém apenas os índices das opções escolhidas no estado do ecrã. Os questionários não guardam dados pessoais no dispositivo nem enviam dados para a nuvem.

No ecrã `QuestionsView`, o utente pode ditar a pergunta na barra de pesquisa. O VendanzaCare usa `RecognizerIntent` com a opção `EXTRA_PREFER_OFFLINE`. O reconhecimento sem internet depende do serviço de voz do dispositivo. O VendanzaCare não pede a permissão `RECORD_AUDIO` nem guarda gravações.

O `ContentRepository` e o `GuidesViewModel` atualizam os conteúdos quando muda o idioma. O `TtsReader` procura uma voz local em português ou inglês (`pt-PT`, `en-GB` ou `en-US`). A leitura em voz alta depende das vozes instaladas no dispositivo para o idioma escolhido.

Cada guia inclui um vídeo em `res/raw/guia_<id>.mp4` e legendas sincronizadas em `assets/subtitles/pt/` e `assets/subtitles/en/`. No nome do recurso `R.raw.guia_<id>`, os hífenes do identificador dão lugar a sublinhados, como em `guia_uso_seguro.mp4`. O `AssetsContentParser` procura primeiro um ficheiro em `files/guias/`. O mapa `BUNDLED_VIDEOS` referencia diretamente os recursos `R.raw` para os preservar durante a otimização com R8.

O `GuideDetailView` carrega as legendas `.vtt` de forma assíncrona com `produceState` e `Dispatchers.IO`. Quando muda o vídeo ou o idioma, a aplicação volta a ler as legendas sem bloquear a interface.

O `GuideVideoPlayer` usa `VideoView`, interrompe a leitura em voz alta e apresenta legendas de alto contraste. Os controlos incluem uma barra de progresso, saltos de 10 segundos, pausa, retoma e repetição.

A interface incorpora medidas alinhadas com as WCAG 2.1 AA. Estas incluem contraste, alvos táteis de pelo menos 48 dp, escala de texto até 200% e leitura em voz alta. A auditoria formal de conformidade e a declaração de acessibilidade ficam para a fase de validação institucional.

A interface usa a letra Atkinson Hyperlegible Next. A política em `domain/TextScalePolicy.kt` define as opções Normal (100%), Grande (150%) e Muito grande (200%). A partir de 150%, a navegação inferior passa a uma grelha de duas colunas. Em `ListenButton.kt`, o botão **Ouvir** tem 38 dp de altura visual e um alvo tátil de 48 × 48 dp.

## Verificação

Execute o comando na raiz do repositório para correr os testes unitários e gerar os APK.

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
```

A JVM executa **151 testes unitários distribuídos por 17 classes de teste**.

| Área | Classes de teste |
|---|---|
| Dependências e estados de operação | `ArchitectureBoundaryTest`, `ResultWrapperTest` |
| Sincronização, importação e eliminação | `CloudSyncTest`, `GuestDataImporterTest`, `AccountDataManagerTest` |
| Medicação, lembretes, adesão e urgência | `MedicationViewModelTest`, `MedicationRulesTest`, `AlarmPolicyTest`, `AdherenceCalculatorTest`, `EmergencyCardFormatterTest` |
| Leitura, perguntas e compatibilidade | `MedicationExtractorTest`, `OcrReaderViewModelTest`, `CompatibilityCheckerTest`, `CompatibilitySanitizerTest` |
| Conteúdos, questionários, vídeos, legendas e escala do texto | `ContentAssetsTest`, `GuideQuizRulesTest`, `TextScalePolicyTest` |

Em dispositivo ou emulador, `LocalStorageTest` reúne quatro testes. Cobrem a leitura local, a migração de preferências, o isolamento entre utilizadores e a migração do Room. O `DualEngineAiBenchmarkTest` corre 15 casos sintéticos. A asserção verifica a execução dos casos locais e não estabelece um limiar de precisão.

Consulte também o [README principal](README.md), a [avaliação da componente de IA](ai/README.md) e a [documentação de contexto e dados](docs/README.md).
