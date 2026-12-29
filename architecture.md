# Arquitetura do VendanzaCare

O VendanzaCare é uma aplicação Android nativa de literacia em saúde e segurança do doente, desenvolvida em Kotlin e Jetpack Compose no âmbito de Programação de Dispositivos Móveis (PDM) para os utentes e cuidadores da ULS de Barcelos/Esposende (ULSBE). Permite consultar guias de saúde com vídeos narrados, gerir horários e adesão à medicação, gerar um cartão de urgência offline com código QR, preparar perguntas para a consulta e aceder a números de emergência através do marcador do telemóvel. Os textos clínicos e o dicionário local de marcas carecem de validação pela ULSBE antes de distribuição clínica alargada.

## Estrutura de pacotes e dependências

O módulo Gradle `:app` usa o pacote [`pt.upca.vendanzacare`](app/src/main/java/pt/upca/vendanzacare/) com Clean Architecture orientada para o interior: `ui/` nunca importa Room, Firebase nem implementações de `services/`, `domain/` e `models/` são Kotlin puro sem dependências Android ou Firebase, e `repositories/` não depende de `ui/`. Estas fronteiras são validadas automaticamente em `ArchitectureBoundaryTest`.

| Pacote | Responsabilidade |
|---|---|
| `models/` | Tipos de dados em Kotlin puro e constantes partilhadas (`AppLanguages`, `NationalContacts`, `FirestoreSchema` em `CloudSyncModels.kt`, `GuestImportModels`) para contas, importação de convidado, medicamentos, tomas, contactos, guias, resultados OCR, modelos de sincronização, relatórios de compatibilidade e `UiError` |
| `domain/` | Regras independentes de framework: escalonamento de alarmes, geração de intervalos, expiração de tratamentos, saneamento de marcas genéricas, deteção de princípios ativos repetidos, cálculo de adesão a 7 dias, formatação do cartão de urgência, filtragem sem dados pessoais para compatibilidade, análise WebVTT, política de escala de texto, correspondência de perguntas (`QuestionMatcher`) e extrator OCR offline (`MedicationExtractor`) |
| `database/` | Base de dados Room versão 2 (`vendanzacare.db`), entidades `MedicationEntity`, `DoseEntity` e `ContactEntity`, DAOs, migração explícita `MIGRATION_1_2` e arranque de migração de preferências antigas (`DatabaseBootstrap` e `LegacyPrefsMigration`) |
| `repositories/` | Contratos consumidos pelos ViewModels, adaptadores Room e `SharedPreferences`, `CloudSyncCoordinator`, `GuestDataImporter` (`DefaultGuestDataImporter`), `AccountDataManager` (`DefaultAccountDataManager`), contratos de fotografia, código QR, OCR e compatibilidade, e `ResultWrapper` |
| `services/` | `cloud/` com `FirestoreSyncGateway`; `local/` com `AssetsContentParser` (incluindo o mapa estático `BUNDLED_VIDEOS` para `R.raw`), `LocalStoragePaths`, `PhoneContactsReader`, `PhotoStorage` (`copyPhotoFromGuest`, `deleteAll`, codificação/restauro de miniaturas) e `QrCodeGenerator`; `ocr/` com `CloudAiConfig`, `FirebaseGeminiBoxReader`, `FirebaseCompatibilityChecker` e `MlKitBoxOcrReader`; `reminders/` com `AlarmReminderScheduler`, `AlarmReceiver`, `DoseActionReceiver`, `BootReceiver` e `ReceiverWork` |
| `ui/` | Ecrãs e ViewModels por funcionalidade (`account/`, `contacts/`, `guides/`, `home/`, `medication/`, `questions/`, `settings/`) e módulos partilhados (`session/`, `navigation/`, `components/`, `theme/` e `util/`) |

[`VendanzaApp`](app/src/main/java/pt/upca/vendanzacare/VendanzaApp.kt) inicializa o Dagger Hilt, observa a sessão ativa, inicia ou termina a sincronização na nuvem e mantém os alarmes das tomas alinhados com as alterações locais da medicação. [`AppModule`](app/src/main/java/pt/upca/vendanzacare/AppModule.kt) fornece a base de dados Room, os DAOs, os repositórios, os clientes Firebase opcionais (com alternativas inativas seguras quando `google-services.json` não existe) e os adaptadores de serviços Android. [`MainActivity`](app/src/main/java/pt/upca/vendanzacare/MainActivity.kt) aloja o grafo de navegação Jetpack Compose, ativa o modo de taxa de atualização mais elevada do ecrã (incluindo `frameRateBoostOnTouchEnabled` em Android 15+) e limpa a cache de miniaturas em `onTrimMemory`.

Os ViewModels comunicam exclusivamente com contratos de `repositories/` e publicam estado através de `StateFlow`, recolhido com consciência de ciclo de vida em Compose. Os estados de operação usam `ResultWrapper` (`Loading`, `Success`, `Error(UiError)`), e a interface resolve textos através da interface `@Immutable AppStrings` (`PortugueseStrings` e `EnglishStrings`).

O compilador Compose lê [app/compose_compiler_config.conf](app/compose_compiler_config.conf) para marcar `pt.upca.vendanzacare.models.*`, `pt.upca.vendanzacare.domain.*` e `java.util.Locale` como estáveis, evitando recomposições desnecessárias quando os dados não mudam. Nas compilações de lançamento (`release`), o `androidx.profileinstaller` instala os Baseline Profiles incluídos no APK (`assets/dexopt/baseline.prof`) para pré-compilar percursos frequentes de arranque e deslocação.

## Modelo de privacidade e armazenamento

A aplicação funciona em dois modos independentes:

- Modo convidado (`local_guest`): todas as funcionalidades correm localmente no telemóvel, sem dependência de rede. `CloudSyncCoordinator` e `FirestoreSyncGateway` bloqueiam qualquer leitura ou escrita na nuvem para `local_guest`.
- Conta autenticada (opcional): a criação de conta exige a marcação explícita de consentimento ao abrigo do Artigo 9.º do RGPD (`AccountView.kt`). Com sessão iniciada, o Room continua a ser a fonte local offline-first no telemóvel e sincroniza bidirecionalmente com o Cloud Firestore (região europeia `eur3`), permitindo recuperar a lista em caso de troca ou perda do telemóvel.

| Armazenamento | Conteúdo e isolamento |
|---|---|
| Firebase Authentication | Autenticação por e-mail/palavra-passe e UID da sessão em cache |
| Cloud Firestore `users/{uid}` | Quatro campos obrigatórios de perfil (`nomeUtilizador`, `dataNascimento` em formato ISO, `email`, `createdAt` definido pelo servidor e imutável) e quatro definições opcionais (`language`, `textScale`, `selectedQuestions` até 50 itens e `cloudAiEnabled`) |
| Subcoleções Cloud Firestore em `users/{uid}/` | Documentos privados do próprio utilizador: `medications/{medId}` (até 24 horários em `times`, `endDate` opcional e miniatura Base64 `photoBase64` limitada a 150 000 caracteres nas regras), `doses/{doseDocId}` (janela deslizante de 14 dias) e `contacts/{contactId}` |
| Room `vendanzacare.db` (v2) | Tabelas `medicamentos` (com coluna `fimTratamento`), `tomas` e `contactos`. Todas as chaves primárias começam por `userId` e todas as consultas filtram pelo UID ativo |
| Ficheiros locais e `SharedPreferences` | Fotografias confirmadas em `files/fotos/<uid>/`, rascunhos de câmara em `cache/fotos/<uid>/` e preferências isoladas por UID |

`FirestoreSyncGateway` acompanha atualizações em tempo real com `callbackFlow`, `addSnapshotListener` e `awaitClose`. `RoomMedicationRepository`, `RoomContactRepository` e `RoomDoseRepository` utilizam cada um o seu `localMutex` para reconciliar snapshots do Firestore com o Room, libertando sempre o bloqueio antes das chamadas de rede. Os dois primeiros mantêm escritas em curso em `pendingSaves`, enquanto `RoomDoseRepository` contabiliza marcações e desmarcações pendentes em `pendingMarks` (por utilizador, dia e chave de toma) para evitar que um snapshot intermédio desfaça uma alteração em curso; após a sincronização inicial, remove também marcas locais eliminadas remotamente.

`PhotoStorage` comprime miniaturas até 480 px e 140 000 caracteres Base64 (abaixo do teto de 150 000 caracteres em [docs/firestore.rules](docs/firestore.rules)), calcula hashes de conteúdo para enviar apenas fotografias alteradas e descodifica miniaturas restauradas apenas quando faltam ou mudaram localmente. As regras de acesso estão versionadas em [docs/firestore.rules](docs/firestore.rules) e o backup automático do Android está desativado no manifesto (`android:allowBackup="false"`).

Quem começa em modo convidado pode importar de forma explícita e não destrutiva os registos locais para uma conta autenticada através de `DefaultGuestDataImporter`. A importação copia ficheiros JPEG verificados de `local_guest` via `PhotoStorage.copyPhotoFromGuest` sem recomprimir a imagem, evita duplicação de medicamentos e contactos por identificador e assinatura normalizada, remapeia as chaves das tomas dos últimos 14 dias para os identificadores de destino, funde `selectedQuestions` respeitando o limite de 50 entradas das regras do Firestore e mantém intactos todos os dados de `local_guest`.

Ao abrigo do Artigo 17.º do RGPD, `DefaultAccountDataManager` disponibiliza duas operações de eliminação:

- `deleteAllAccountData` (**Apagar todos os dados**): lê os registos no Firestore com `Source.SERVER` e apaga medicamentos, tomas e contactos em lotes até 400 documentos antes de limpar a base local, as fotografias guardadas e de rascunho, `selectedQuestions` e os lembretes. Mantém a conta, o perfil e a sessão ativos; se o servidor estiver inacessível, os dados locais ficam intactos.
- `deleteAccount` (**Apagar conta permanentemente**): reautentica primeiro o utilizador com a palavra-passe atual, apaga todos os dados na nuvem (incluindo o documento de perfil `users/{uid}`) e no telemóvel (tabelas Room, fotografias, preferências e lembretes) e elimina por fim a conta no Firebase Authentication.

Ambas as operações preservam na íntegra os dados de `local_guest`.

## Evolução do esquema Room

O Room mantém os nomes portugueses originais das tabelas e colunas (`medicamentos`, `tomas` e `contactos`), mapeados explicitamente com `@ColumnInfo` para propriedades Kotlin em inglês. A versão 2 adiciona a coluna `fimTratamento TEXT NOT NULL DEFAULT ''` através de `VendanzaDatabase.MIGRATION_1_2`, sem perda de registos existentes. Cada repositório invoca `DatabaseBootstrap.ensureMigrated` antes de ler dados, assegurando uma migração única por UID a partir de preferências antigas de versões iniciais.

## Fluxo de medicação, IA híbrida e verificações de segurança

O registo e a edição de medicação usam um assistente de três passos em `MedicationDetailView.kt` (`1. Foto`, `2. Dados` e `3. Horas`):

1. `1. Foto`: captura por câmara ou seleção na galeria aciona `OcrReaderViewModel` e avança para o passo seguinte, mantendo o preenchimento manual acessível num toque.
2. `2. Dados`: revisão e edição do nome, princípio ativo, dosagem, forma, dose e nota, com pré-visualização da fotografia, indicação da origem da leitura e leitura em voz alta. Leituras vazias nunca apagam texto já introduzido pelo utilizador. Em modo de edição, o utilizador pode guardar diretamente no passo 2 (**Guardar**) ou avançar para o passo 3 para ajustar horários.
3. `3. Horas`: atalhos por refeição (`08:00`, `13:00`, `20:00` e `22:00`), seletor manual de hora, gerador por intervalo fixo (`6/6 h`, `8/8 h`, `12/12 h` ou `24/24 h` a partir da primeira toma escolhida) e data limite opcional (`Sem limite`, 7, 10 ou 14 dias, ou data personalizada).

A leitura de embalagens e guias corre em modo híbrido (componente de IA detalhada em [ai/README.md](ai/README.md)):

- Com `cloudAiEnabled` ativo e Firebase configurado, `FirebaseGeminiBoxReader` chama o Firebase AI Logic (`firebase-ai`, `GenerativeBackend.googleAI()`, `gemini-3.5-flash-lite`) com temperatura `0`, limite de 12 segundos e esquema JSON fechado. O prompt extrai apenas texto visivelmente impresso, aplica uma guarda de oclusão (devolve o princípio ativo vazio se estiver coberto por etiqueta, dedo, sombra ou recorte, sem inferir a partir da marca comercial) e impede a invenção de doses ou horários. `MedicationRules.sanitizeGenericBrand` impede que logótipos de laboratórios genéricos (como Zentiva ou Generis) substituam o nome do medicamento, e `MedicationRules.formatBrandCasing` normaliza marcas impressas integralmente em minúsculas.
- Sem rede, com a opção desligada, em caso de timeout ou resultado vazio, `OcrReaderViewModel` recorre automaticamente ao `MlKitBoxOcrReader` local em conjunto com `domain/MedicationExtractor` (dicionário de 76 marcas portuguesas, correspondência de associações de princípios ativos, análise de unidades e formas, e extração de horários/duração impressos com guarda contra expressões `em SOS`).

Três ferramentas de segurança e adesão partilham os mesmos dados locais:

- Expiração de tratamentos: medicamentos com `today > endDate` deixam de agendar alarmes, saem do ecrã Início e passam para a secção de tratamentos terminados com eliminação confirmada.
- Verificação de compatibilidade e horários: com dois ou mais medicamentos ativos, `CompatibilitySanitizer` remove identidade pessoal, fotografias e notas livres antes de chamar `FirebaseCompatibilityChecker` (`gemini-3.5-flash-lite`). Além de princípios ativos repetidos e cuidados de horário, assinala interações de alto risco entre classes farmacológicas (como anticoagulantes orais com ISRS ou AINE), concluindo cada nota com um lembrete declarativo de confirmação com o médico ou o farmacêutico. Sem ligação ou com a opção desligada, usa o fallback local `MedicationRules.findOverlaps`, que compara princípios ativos e nomes normalizados.
- Cartão de urgência offline e adesão dos últimos 7 dias: `EmergencyCardFormatter` e `QrCodeGenerator` (`com.google.zxing:core`) geram um código QR offline (até 900 caracteres) e um resumo partilhável com a medicação ativa, os tratamentos terminados nos últimos 14 dias e o contacto principal. `AdherenceCalculator` calcula a adesão de 7 dias diretamente a partir da tabela `tomas`, iniciando a contagem no primeiro dia com toma registada dentro da janela (ou no próprio dia no primeiro dia de utilização), de modo a não penalizar dias anteriores sem registo.

## Lembretes e mudança de dia

`AlarmReminderScheduler` agenda lembretes para cada medicamento ativo não expirado e recua para alarmes inexatos se a permissão de alarme exato não estiver concedida. `BootReceiver` reagenda os alarmes após reinício do telemóvel, atualização da aplicação, alteração da hora/fuso horário ou mudança na permissão de alarmes exatos. `AlarmReceiver` valida o UID ativo, o estado de expiração e o registo de toma antes de notificar. `DoseActionReceiver` regista "Já tomei" ou adia 10 minutos, preservando o dia original da toma após a meia-noite. Todos os recetores executam trabalho em segundo plano com `goAsync()`.

`VendanzaCareApp` chama `MedicationViewModel.refreshDay()` no regresso ao primeiro plano e a cada 30 segundos, garantindo atualização imediata na mudança de dia ou de conta. Marcar ou desmarcar uma toma limpa automaticamente registos locais com mais de 14 dias.

## Guias, vídeos narrados e acessibilidade

Os 12 guias de saúde (52 secções) e as 17 perguntas de consulta (4 temas) estão disponíveis em português (`conteudo.json`, `perguntas.json`) e em inglês (`conteudo_en.json`, `perguntas_en.json`), acompanhados por `res/values-en/strings.xml` e seleção offline bilingue de voz em `TtsReader` (`pt-PT`, `en-GB` e `en-US`). `ContentRepository` e `GuidesViewModel` atualizam o conteúdo de forma reativa ao mudar de idioma.

Cada guia inclui um vídeo em movimento (`854x480`) em `res/raw/guia_<id>.mp4` (com suporte para substituição externa em `files/guias/`) e ficheiros WebVTT sincronizados um para um em `assets/subtitles/pt/` e `assets/subtitles/en/`. `AssetsContentParser` mantém o mapa estático `BUNDLED_VIDEOS` com referências diretas a `R.raw` para que a redução de recursos do R8 preserve os 12 vídeos na versão `release`. `GuideVideoPlayer` utiliza o `VideoView` nativo do Android (sem dependência do ExoPlayer), interrompe o TTS ao iniciar a reprodução e oferece barra de progresso Material 3 (`Slider`), saltos de `-10 s` e `+10 s`, controlos Pausa/Retomar e Repetir e legendas de alto contraste escaláveis até 200%.

A interface cumpre WCAG 2.1 AA com a fonte Atkinson Hyperlegible Next, áreas táteis de 56 dp nos controlos principais e três níveis de escala em `domain/TextScalePolicy.kt` (`Normal` `1,0x`, `Grande` `1,5x` e `Muito grande` `2,0x`). A barra inferior alterna automaticamente para uma grelha de duas colunas a partir de `1,5x`. O botão compacto **Ouvir** (`ListenButton.kt`, com altura visual de 38 dp dentro de um alvo tátil de `48 x 48 dp`) surge no cabeçalho dos ecrãs e dos diálogos (`DialogTitleRow` em `CompatibilityDialog`, `EmergencyCardDialog` e `ConsultationList`).

## Verificação

A partir da raiz do repositório:

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
```

As 15 suites de testes unitários JVM reúnem 93 testes:

- `ArchitectureBoundaryTest` valida as regras de dependência entre camadas da Clean Architecture.
- `AccountDataManagerTest` cobre as duas operações de eliminação do Artigo 17.º do RGPD e o isolamento do modo convidado.
- `CloudSyncTest` valida a reconciliação entre snapshots do Firestore e escritas locais pendentes (`pendingSaves` e `pendingMarks`).
- `GuestDataImporterTest` testa a importação explícita, a deduplicação, o remapeamento de tomas e a preservação dos dados de `local_guest`.
- `MedicationViewModelTest` valida mudanças de conta e de dia, recuperação após erro, limpeza de notificações e validação de datas.
- `ContentAssetsTest` garante a paridade PT/EN dos 12 guias (52 secções), 17 perguntas, recursos de strings, limites de tamanho dos 12 vídeos MP4 e sincronização das 24 pistas WebVTT.
- As restantes suites cobrem regras de domínio (`MedicationRulesTest`, `AlarmPolicyTest`, `AdherenceCalculatorTest`, `EmergencyCardFormatterTest`, `TextScalePolicyTest`), leitura OCR e compatibilidade (`MedicationExtractorTest`, `OcrReaderViewModelTest`, `CompatibilityCheckerTest`) e `ResultWrapperTest`.

Em dispositivo físico ou emulador, `LocalStorageTest` executa 4 testes instrumentados (OCR local ML Kit, migração legada para convidado, isolamento multiutilizador e migração SQLite real de Room v1 para v2) e `DualEngineAiBenchmarkTest` avalia 15 cenários comparando nuvem e leitura local offline. Consulte também [README.md](README.md), [ai/README.md](ai/README.md) e [docs/README.md](docs/README.md).
