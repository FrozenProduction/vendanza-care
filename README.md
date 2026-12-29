# VendanzaCare

Aplicação Android de literacia em saúde e segurança do doente, desenvolvida para os utentes e cuidadores da ULS de Barcelos/Esposende (ULSBE) no âmbito do Projeto 50+10 do 3.º ano de Engenharia de Sistemas Informáticos (EST/UPCA).

> "Tecnologia que traduz a saúde em clareza, capacitando o utente para um cuidado mais seguro."

O projeto reúne três unidades curriculares num único produto:

| Unidade curricular | Responsabilidade neste repositório |
|---|---|
| Projeto Aplicado (PA) | Organização geral do projeto, levantamento de requisitos com a ULSBE, enquadramento clínico e de privacidade/RGPD, documentação de contexto e regras de dados ([docs/README.md](docs/README.md), [docs/contexto-e-ambito.md](docs/contexto-e-ambito.md) e [docs/firestore.rules](docs/firestore.rules)), modelação UML/ER, relatório final, poster e defesa pública |
| Programação de Dispositivos Móveis (PDM) | Aplicação Android nativa em Kotlin e Jetpack Compose no módulo [:app](app/src/main/java/pt/upca/vendanzacare/) e respetiva Clean Architecture ([architecture.md](architecture.md)): MVVM com `StateFlow`, Dagger Hilt, repositórios desacoplados com múltiplas fontes de dados, Room v2, sincronização Firebase, acessibilidade WCAG 2.1 AA e otimização de desempenho |
| Inteligência Artificial (IA) | Componente de IA integrada na aplicação e na pasta [ai/](ai/README.md): leitura híbrida de embalagens via Firebase AI Logic (`gemini-3.5-flash-lite`) com guarda de oclusão e fallback offline (ML Kit e `MedicationExtractor`), dicionário INFARMED (`medicamentos_pt.json`), verificação de compatibilidade sem dados pessoais com alertas de interações de alto risco, correspondência local de perguntas (`QuestionMatcher`), avaliação técnica (`eval_ocr.py` e benchmark em dispositivo) e pipeline de vídeos educativos ([ai/videos/](ai/videos/README.md)) |

## Contexto

No estudo de validação português do HLS-EU-PT, 61% dos inquiridos apresentam literacia em saúde problemática ou inadequada, acima da média europeia de 49,2%. O problema afeta sobretudo pessoas mais velhas e quem tem menos escolaridade. No hospital e em casa, isso traduz-se em diagnósticos mal compreendidos, sinais de alarme ignorados e erros na toma da medicação.

O VendanzaCare concentra-se no que o utente consegue gerir no dia a dia: explicar cuidados em linguagem simples, ler o conteúdo em voz alta e manter a lista de medicação pronta para mostrar numa consulta ou na urgência. Não faz diagnósticos, não substitui profissionais de saúde e não acede ao processo clínico. Funciona em complemento à aplicação MyHSMM da ULSBE, dedicada a marcações, pagamentos e documentos administrativos.

## Funcionalidades

- 12 guias de saúde (52 secções) adaptados de conteúdos da ULSBE, com leitura em voz alta offline (português e inglês) através do botão compacto **Ouvir**, e 12 vídeos ilustrados incluídos na aplicação com controlos de pausa, recuo/avanço de 10 segundos, barra de progresso e 24 ficheiros de legendas WebVTT sincronizadas (PT e EN).
- Registo de medicação em três passos (`1. Foto`, `2. Dados` e `3. Horas`): fotografia por câmara ou galeria com leitura automática, revisão e edição dos campos (com gravação direta no passo 2 quando se edita um medicamento existente) e definição de horários por refeições, intervalo fixo (`6/6 h`, `8/8 h`, `12/12 h` ou `24/24 h`) e data limite opcional para tratamentos temporários.
- Leitura híbrida de caixas e guias de tratamento com Firebase AI Logic (`gemini-3.5-flash-lite`, com guarda de oclusão) quando existe ligação à internet e leitura local offline com ML Kit e extrator em Kotlin quando o telemóvel está sem rede ou com a opção desligada.
- Lembretes de toma com ações "Já tomei" e "Daqui a 10 min" na notificação, separação automática de tratamentos terminados e resumo visual da adesão dos últimos 7 dias.
- Cartão de urgência com código QR offline ampliável em ecrã inteiro e partilha de resumo em texto (medicação ativa, tratamentos terminados nos últimos 14 dias e contacto principal).
- Verificação de compatibilidade e horários da lista de medicação, que assinala princípios ativos repetidos, cuidados de horário e interações de maior risco entre classes farmacológicas (com fallback offline para deteção local de princípio ativo repetido e fecho declarativo de confirmação clínica), sem envio de dados pessoais.
- Lista de 17 perguntas organizadas por 4 temas para levar à consulta, com pesquisa local de respostas validadas (`QuestionMatcher`).
- Atalhos para o 112, o SNS 24, o Centro de Informação Antivenenos e contactos pessoais, abrindo sempre o marcador do telemóvel para confirmação.
- Três níveis de tamanho de texto (Normal, Grande e Muito grande, até 200% de escala), tradução integral em português e inglês, modo convidado 100% local e conta Firebase opcional com consentimento explícito (Artigo 9.º do RGPD) para sincronização e recuperação noutro telemóvel. Quem começa em modo convidado pode importar de forma explícita a medicação (com fotografias), as tomas dos últimos 14 dias, os contactos e as definições para a conta, sem apagar os dados do modo convidado.
- Com sessão iniciada, o utilizador pode escolher **Apagar todos os dados** para remover a medicação, as fotografias, as tomas, os contactos e as perguntas selecionadas na nuvem e no telemóvel, mantendo a conta e o perfil ativos. Para eliminar definitivamente a conta e todos os respetivos dados (Artigo 17.º do RGPD), basta escolher **Apagar conta permanentemente** e confirmar com a palavra-passe atual. Em ambos os casos, os dados do modo convidado permanecem intactos.

## Estrutura do repositório

```text
app/               módulo Android :app (código Kotlin, recursos, vídeos, legendas e testes)
gradle/            catálogo de versões (libs.versions.toml) e Gradle wrapper
ai/                avaliação do extrator, conversor do dicionário INFARMED e gerador de vídeos
docs/              contexto de saúde pública, limites clínicos/RGPD e regras de segurança do Firestore
architecture.md    Clean Architecture da aplicação Android, fluxos de dados, desempenho e privacidade
```

O projeto pode ser aberto diretamente na raiz do repositório no Android Studio (`settings.gradle.kts` encontra-se na raiz).

## Compilação e testes

A compilação requer JDK 21 e Android SDK Platform 37. A aplicação corre em Android 7.0 (API 24) ou superior.

A partir da raiz do repositório (no Windows PowerShell, use `.\gradlew.bat` em vez de `./gradlew`):

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
```

Este comando executa as 15 suites de testes unitários JVM (93 testes) e gera os APKs em `app/build/outputs/apk/`:

- `debug/app-debug.apk`: versão de desenvolvimento com ML Kit, 12 vídeos dos guias e 24 ficheiros de legendas PT/EN.
- `release/app-release.apk` (68,21 MiB): versão otimizada com R8, incluindo os 12 vídeos dos guias (preservados pelo mapa estático `BUNDLED_VIDEOS`), os 24 ficheiros WebVTT e os Baseline Profiles instalados pelo `androidx.profileinstaller`.
- `androidTest/debug/app-debug-androidTest.apk`: testes instrumentados (`LocalStorageTest` com 4 testes e `DualEngineAiBenchmarkTest` com 15 casos) para dispositivo físico ou emulador.

Para correr os testes instrumentados num telemóvel ligado por USB:

```sh
./gradlew connectedDebugAndroidTest
```

Em dispositivos que bloqueiam a concessão automática de permissões com `-g` durante a instalação ADB (como MIUI/HyperOS), instale ambos os APKs com `adb install -r` e execute o runner diretamente:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class pt.upca.vendanzacare.LocalStorageTest pt.upca.vendanzacare.test/androidx.test.runner.AndroidJUnitRunner
```

Os testes JVM leem [ai/data/sample_eval.json](ai/data/sample_eval.json) e gravam `app/build/reports/ocr/predictions.json` para o avaliador Python (`eval_ocr.py --check-targets`, 10/10) e para o conjunto de 8 testes Python em [ai/](ai/README.md).

## Modo convidado e configuração Firebase opcional

Um clone limpo compila e corre sem credenciais Firebase. Todas as funcionalidades locais ficam disponíveis de imediato em `local_guest`: base de dados Room, lembretes, leitura offline com ML Kit, deteção local de duplicações, cartão de urgência com código QR offline e os 12 vídeos dos guias com legendas PT/EN.

Para ativar contas opcionais, sincronização na nuvem e leitura assistida por IA no seu projeto Firebase:

1. Registe `pt.upca.vendanzacare` na Firebase Console e coloque o ficheiro `google-services.json` em `app/google-services.json` (ignorado no Git; modelo em [app/google-services.json.example](app/google-services.json.example)).
2. Ative **Authentication** (Email/Password), **Cloud Firestore** e **Firebase AI Logic** (Gemini Developer API).
3. Publique as regras de segurança de [docs/firestore.rules](docs/firestore.rules) no Cloud Firestore.
4. Volte a compilar a aplicação. O ficheiro `app/build.gradle.kts` aplica o plugin Google Services automaticamente quando `app/google-services.json` existe.

Nenhuma chave de API Gemini fica guardada em `local.properties` ou no código-fonte; os pedidos de IA autenticam através do Firebase AI Logic.

## Arquitetura resumida

A aplicação segue Clean Architecture com MVVM no módulo `:app`. Os modelos em `models/` e as regras em `domain/` são escritos em Kotlin puro, sem dependências Android ou Firebase. Os ViewModels em `ui/` comunicam apenas com contratos de `repositories/` injetados com Dagger Hilt e publicam estado através de `StateFlow` e `ResultWrapper`. O armazenamento local usa Room (versão 2, com migração explícita `MIGRATION_1_2`) em `database/`, enquanto os serviços de sincronização, câmara, código QR, leitura IA/OCR e alarmes vivem em `services/`.

Em modo convidado, todos os dados permanecem apenas no telemóvel. Com conta criada mediante consentimento explícito, o Firebase Authentication gere o acesso e o Cloud Firestore sincroniza o perfil, as definições, a medicação (com miniaturas comprimidas das caixas), as tomas dos últimos 14 dias e os contactos com a cache local em Room.

Detalhes completos em [architecture.md](architecture.md), [ai/README.md](ai/README.md) e [docs/README.md](docs/README.md).

## Equipa

- Diogo Pereira
- Bruno Paiva
- Tiago Fontes
- Guilherme Nogueira
