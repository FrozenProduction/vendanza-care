# app — a aplicação Android (PDM)

Kotlin com Jetpack Compose, um módulo (`:app`), com conta opcional. O projeto Gradle está dentro de `app/` porque a
raiz do repositório é um monorepo de três UC.

A organização é Clean Architecture com MVVM. `dominio/` é Kotlin puro e não importa Android, Room, Firebase
nem Hilt, pelo que as regras e o extrator são testados em JVM. `dados/` implementa as interfaces do domínio
com Android Room e os adaptadores Firebase. `ui/vm/` expõe `StateFlow<EstadoUi>` e os ecrãs Compose recolhem o
estado com `collectAsStateWithLifecycle`. O Dagger Hilt, com KSP, constrói o grafo a partir de `VendanzaApp`.

A arquitetura e as decisões estão em `../architecture.md`. Vale a pena ler antes de mexer.

## Abrir no Android Studio

*File → Open* → a pasta `vendanza-care/app`, a que tem o `settings.gradle.kts`. Não abrir a raiz.

| Definição | Valor |
|---|---|
| `namespace` / `applicationId` | `pt.upca.vendanzacare` |
| `minSdk` | 24 (Android 7.0) |
| `compileSdk` / `targetSdk` | 37 |
| Versões | AGP 9.4.1, Kotlin 2.2.10, Gradle 9.6.0, Compose BOM 2026.02.01 |

## Configurar uma conta de teste

O build público arranca como convidado. Para ativar contas, registar a aplicação Android com o identificador `pt.upca.vendanzacare` num projeto Firebase, ativar o fornecedor E-mail/Palavra-passe em Authentication e criar a base Firestore. Publicar o conteúdo de [firestore.rules](../docs/firestore.rules) no separador Regras da base antes do primeiro registo.

Descarregar o ficheiro de configuração dessa aplicação para `app/google-services.json`, ao lado do Gradle do módulo. A partir da raiz do repositório, o caminho completo é `app/app/google-services.json`. O [exemplo](app/google-services.json.example) só ilustra a estrutura. Compilar de novo. O Gradle aplica o plugin Google Services quando encontra o ficheiro real, que está excluído do Git. A cache persistente do Firestore conserva o perfil do próprio UID e o Firebase Auth recupera a sessão após reiniciar sem internet.

O percurso completo foi ensaiado num Xiaomi com Android 15. O registo criou `users/{uid}` com exatamente `nomeUtilizador`, `dataNascimento`, `email` e `createdAt`, as regras aceitaram a escrita e a aplicação reteve a conta e o perfil ao perder a rede, sem falhas. A configuração usada nesse ensaio não entra no repositório.

## Construir sem o Android Studio

```bash
cd app
./gradlew assembleDebug testDebugUnitTest
```

O APK fica em `app/build/outputs/apk/debug/`. O `local.properties`, que guarda o caminho do SDK desta
máquina, é local e não entra no repositório; o Android Studio cria o seu ao abrir o projeto.

## Onde está o quê

A organização segue Clean Architecture com MVVM: o domínio não conhece Android, e cada camada só conhece a de
dentro. A dependência aponta sempre para o domínio.

| Caminho | O que é |
|---|---|
| `app/src/main/assets/conteudo.json` | os 12 guias. Editar aqui, não no código |
| `app/src/main/assets/perguntas.json` | as perguntas para levar à consulta |
| `dominio/` | Kotlin puro, sem Android, Room, Firebase ou Hilt: modelos, `Regras.kt`, `Calendario.kt`, `ExtratorMedicamento.kt`, `Perguntar.kt`, `PoliticaAlarmes.kt` e `EstadoUi`. As interfaces de repositório estão em `dominio/repositorios/` |
| `dados/` | implementações das origens de dados: `dados/bd/` com as entidades, os DAO, a base Room e a migração; `dados/repositorios/` liga Room e SharedPreferences às interfaces do domínio; aqui ficam também o JSON dos guias, as fotografias e o `EspacoLocal` |
| `dados/auth/` | a conta: `AuthRepository` com a implementação Firebase e a de convidado, o perfil e a sessão observável |
| `ia/` | `LeitorCaixaOcr.kt`, o ML Kit latino sobre a fotografia local |
| `di/` | módulos Dagger Hilt: base de dados e DAO, repositórios, conta e o leitor OCR com o dicionário |
| `ui/vm/` | ViewModels `@HiltViewModel` com `StateFlow<EstadoUi>`. Nenhum ecrã lê dados diretamente |
| `ui/` | Compose, navegação, TTS local e os ecrãs, que recolhem o estado com `collectAsStateWithLifecycle` |
| `lembretes/` | alarmes, notificação da toma e os botões "Já tomei" e "Daqui a 10 min" |
| `res/font/` | Atkinson Hyperlegible Next, quatro pesos estáticos, licença OFL |
| `res/mipmap-*` | o ícone da app, versão clara |
| `res/drawable-nodpi/marca_*.png`, `res/drawable-*/ic_stat_marca.png` | a marca dentro da app: logótipo horizontal no Início, vertical em Sobre e o símbolo de uma cor na notificação. São os únicos ficheiros tirados do pacote de marca, que continua fora do repositório |
| `ui/Textos.kt` | todas as frases da interface, em português e inglês. O conteúdo dos guias não está aqui |
| `ui/tema/` | paleta da marca e tokens semânticos (`Cor.kt`), formas editoriais e escala até 200% (`Tema.kt`) e tipografia Atkinson (`Tipo.kt`) |
| `ui/ecras/` | um ficheiro por ecrã, com silhueta própria nos quatro separadores principais |
| `ui/componentes/` | as peças visuais partilhadas: botões com relevo, folhas agrupadas (`FolhaAgrupada`), barras laterais de acento, faixa vermelha do 112, alertas âmbar, botão Ouvir e conjunto próprio de ícones |

O `VendanzaApp` é o `@HiltAndroidApp` e a raiz do grafo. A `MainActivity` é `@AndroidEntryPoint`. Só as
implementações de autenticação e de base de dados conhecem os SDK respetivos.

## Dados e acessibilidade

Os dados clínicos ficam no espaço local por utilizador, numa base Android Room (`vendanzacare.db`, três
tabelas) com `userId` na chave primária de cada entidade, pelo que o convidado e uma conta no mesmo aparelho
nunca partilham linhas. A fotografia ainda por confirmar fica na cache privada e a confirmada em
`files/fotos/<uid>/`. As regras de extração excluem cópias de segurança. As tomas marcadas guardam-se 14 dias.
A app mostra listas e perguntas no próprio telefone durante a consulta.

O formulário permite corrigir e ouvir o texto reconhecido antes de guardar. Os ecrãs usam alvos de pelo menos 56 dp e oferecem uma escala até 200%. Os protótipos de conteúdo aguardam validação pela ULSBE. Consulte a [arquitetura](../architecture.md) e a [avaliação da IA](../ai/README.md).
