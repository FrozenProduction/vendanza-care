# app — a aplicação Android (PDM)

Kotlin com Jetpack Compose, um módulo (`:app`), com conta opcional. O projeto Gradle está dentro de `app/` porque a
raiz do repositório é um monorepo de três UC.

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

## Construir sem o Android Studio

```bash
cd app
./gradlew assembleDebug testDebugUnitTest
```

O APK fica em `app/build/outputs/apk/debug/`. O `local.properties`, que guarda o caminho do SDK desta
máquina, é local e não entra no repositório; o Android Studio cria o seu ao abrir o projeto.

## Onde está o quê

| Caminho | O que é |
|---|---|
| `app/src/main/assets/conteudo.json` | os 12 guias. Editar aqui, não no código |
| `app/src/main/assets/perguntas.json` | as perguntas para levar à consulta |
| `res/font/` | Atkinson Hyperlegible Next, quatro pesos estáticos, licença OFL |
| `res/mipmap-*` | o ícone da app, versão clara |
| `res/drawable-nodpi/marca_*.png`, `res/drawable-*/ic_stat_marca.png` | a marca dentro da app: logótipo horizontal no Início, vertical em Sobre e o símbolo de uma cor na notificação. São os únicos ficheiros tirados do pacote de marca, que continua fora do repositório |
| `ui/Textos.kt` | todas as frases da interface, em português e inglês. O conteúdo dos guias não está aqui |
| `dominio/Regras.kt` | as decisões: próxima toma, horas válidas, princípios ativos, chave de uma toma. Sem Android, testado |
| `dados/` | leitura do JSON, a medicação, as tomas marcadas, os contactos e as fotografias das caixas |
| `lembretes/` | alarmes, notificação da toma e os botões "Já tomei" e "Daqui a 10 min" |
| `ui/ecras/` | um ficheiro por ecrã |
| `ui/componentes/` | as peças visuais partilhadas: botões, cartões, faixa do 112, botão Ouvir, ícones |

## Dados e acessibilidade

Os dados clínicos ficam no espaço local por utilizador. A fotografia ainda por confirmar fica na cache privada e a confirmada em `files/fotos/<uid>/`. As regras de extração excluem cópias de segurança. As tomas marcadas guardam-se 14 dias. A app mostra listas e perguntas no próprio telefone durante a consulta.

O formulário permite corrigir e ouvir o texto reconhecido antes de guardar. Os ecrãs usam alvos de pelo menos 56 dp e oferecem uma escala até 200%. Os protótipos de conteúdo aguardam validação pela ULSBE. Consulte a [arquitetura](../architecture.md) e a [avaliação da IA](../ai/README.md).
