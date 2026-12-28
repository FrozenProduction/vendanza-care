# VendanzaCare

Aplicação Android de literacia em saúde e segurança do doente, desenvolvida para os utentes e cuidadores da ULS de Barcelos/Esposende (ULSBE) no âmbito do Projeto 50+10 do 3.º ano de Engenharia de Sistemas Informáticos (EST/UPCA).

> "Tecnologia que traduz a saúde em clareza, capacitando o utente para um cuidado mais seguro."

O projeto liga três unidades curriculares no mesmo produto:

| Unidade curricular | Conteúdo neste repositório |
|---|---|
| Projeto Aplicado (PA) | [Documentação e regras do Firestore](docs/README.md) e [arquitetura](architecture.md) |
| Programação de Dispositivos Móveis (PDM) | Módulo Android [:app](app/src/main/java/pt/upca/vendanzacare/) (Kotlin, Jetpack Compose, Hilt, Room e Firebase) |
| Inteligência Artificial (IA) | Leitura híbrida de medicamentos, dicionário e produção de vídeos em [ai/](ai/README.md) |

## Contexto

No estudo de validação português do HLS-EU-PT, 61% dos inquiridos apresentam literacia em saúde problemática ou inadequada, acima da média europeia de 49,2%. O problema afeta sobretudo pessoas mais velhas e quem tem menos escolaridade. No quotidiano hospitalar e em casa, isso traduz-se em diagnósticos mal compreendidos, sinais de alarme ignorados e erros na toma da medicação.

O VendanzaCare foca-se no que o utente consegue controlar: explicar cuidados em linguagem simples, ler o conteúdo em voz alta e manter a lista de medicação pronta para mostrar numa consulta ou na urgência. Não faz diagnósticos, não substitui profissionais de saúde e não acede ao processo clínico. Funciona em complemento à app MyHSMM da ULS, que trata de marcações, pagamentos e documentos administrativos.

## Funcionalidades

- 12 guias de saúde adaptados de conteúdos da ULSBE, com leitura em voz alta offline (português e inglês) e vídeos ilustrados incluídos na aplicação com controlos de pausa, recuo/avanço de 10 segundos, barra de progresso e legendas sincronizadas.
- Registo de medicação em três passos: fotografia por câmara ou galeria com leitura automática, revisão e edição dos campos, e escolha de horários por refeições, intervalo fixo (6/6 h, 8/8 h, 12/12 h ou 24/24 h) e data limite opcional para tratamentos temporários.
- Leitura híbrida de caixas e guias de tratamento com Firebase AI Logic (`gemini-3.5-flash-lite`) quando existe ligação à internet e leitura local offline com ML Kit e extrator em Kotlin quando está sem rede ou com a opção desligada.
- Lembretes de toma com ações "Já tomei" e "Daqui a 10 min" na notificação, separação automática de tratamentos terminados e resumo visual da adesão dos últimos 7 dias.
- Cartão de urgência com código QR offline ampliável em ecrã inteiro e partilha de resumo em texto (medicação ativa, tratamentos terminados nos últimos 14 dias e contacto principal).
- Verificação de compatibilidade e horários da lista de medicação, que assinala princípios ativos repetidos, cuidados de horário e interações de maior risco entre classes de medicamentos (com fallback offline para deteção de princípio ativo repetido), sem envio de dados pessoais.
- Lista de 17 perguntas para levar à consulta, com pesquisa de respostas validadas.
- Atalhos para o 112, o SNS 24, o Centro de Informação Antivenenos e contactos pessoais, abrindo sempre o marcador do telemóvel para confirmação.
- Três níveis de tamanho de texto (Normal, Grande e Muito grande, até 200% de escala), tradução integral em português e inglês, modo convidado 100% local e conta Firebase opcional com consentimento explícito para sincronização e recuperação noutro telemóvel. Quem começa em modo convidado pode importar de forma explícita a medicação (com fotografias), as tomas dos últimos 14 dias, os contactos e as definições para a conta, sem apagar os dados do modo convidado.
- Com sessão iniciada, pode escolher **Apagar todos os dados** para apagar a medicação, as fotografias, as tomas, os contactos e as perguntas selecionadas na nuvem e no telemóvel, mantendo a conta e o perfil. Se preferir apagar definitivamente a conta e os respetivos dados, confirme a palavra-passe e escolha **Apagar conta**. Em ambos os casos, os dados do modo convidado ficam intactos.

## Estrutura do repositório

```text
app/               módulo Android :app (código Kotlin, recursos, vídeos, legendas e testes)
gradle/            catálogo de versões (libs.versions.toml) e Gradle wrapper
ai/                avaliação do extrator, conversor do dicionário e gerador de vídeos
docs/              contexto de saúde pública e regras de segurança do Firestore
architecture.md    arquitetura da aplicação, fluxos de dados e privacidade
```

O projeto pode ser aberto diretamente na raiz do repositório no Android Studio (`settings.gradle.kts` está na raiz).

## Compilação e testes

Requer JDK 21 e Android SDK Platform 37. A aplicação corre em Android 7.0 (API 24) ou superior.

A partir da raiz do repositório (no Windows PowerShell, use `.\gradlew.bat` em vez de `./gradlew`):

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
```

Este comando corre todos os testes unitários JVM e gera os APKs em `app/build/outputs/apk/`:

- `debug/app-debug.apk`: versão de desenvolvimento (inclui ML Kit, 12 vídeos dos guias e 24 ficheiros de legendas PT/EN).
- `release/app-release.apk` inclui os 12 vídeos dos guias e os Baseline Profiles, instalados pelo `profileinstaller`. O R8 otimiza o código desta versão.
- `androidTest/debug/app-debug-androidTest.apk`: testes instrumentados para dispositivo físico ou emulador.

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

Os testes JVM leem [ai/data/sample_eval.json](ai/data/sample_eval.json) e gravam `app/build/reports/ocr/predictions.json` para o avaliador Python em [ai/](ai/README.md).

## Modo convidado e configuração Firebase opcional

Um clone limpo compila e corre imediatamente sem credenciais Firebase. Todas as funcionalidades locais funcionam de imediato em `local_guest`: armazenamento Room, lembretes, leitura offline com ML Kit, deteção local de duplicações, cartão de urgência com código QR offline e os 12 vídeos dos guias com legendas PT/EN.

Para ativar contas opcionais, sincronização na nuvem e leitura assistida por IA no seu projeto Firebase:

1. Registe `pt.upca.vendanzacare` na Firebase Console e coloque o ficheiro `google-services.json` em `app/google-services.json` (ignorado no Git; modelo em [app/google-services.json.example](app/google-services.json.example)).
2. Ative **Authentication** (Email/Password), **Cloud Firestore** e **Firebase AI Logic** (Gemini Developer API).
3. Publique as regras de segurança de [docs/firestore.rules](docs/firestore.rules) no Cloud Firestore.
4. Volte a compilar a aplicação. O `app/build.gradle.kts` aplica o plugin Google Services automaticamente quando `app/google-services.json` existe.

Nenhuma chave de API Gemini fica em `local.properties` ou no código-fonte; os pedidos de IA autenticam através do Firebase AI Logic.

## Arquitetura resumida

A aplicação usa Clean Architecture com MVVM no módulo `:app`. Os modelos em `models/` e as regras em `domain/` são Kotlin puro, sem dependências Android ou Firebase. Os ViewModels em `ui/` consomem contratos de `repositories/` injetados com Dagger Hilt e publicam estado através de `StateFlow` e `ResultWrapper`. O armazenamento local usa Room (versão 2, com migração explícita `MIGRATION_1_2`) em `database/`, enquanto os serviços de sincronização, câmara, QR, leitura IA/OCR e alarmes vivem em `services/`.

Em modo convidado, todos os dados permanecem apenas no telemóvel. Com conta criada mediante consentimento explícito, o Firebase Authentication gere o acesso e o Cloud Firestore sincroniza o perfil, as definições, a medicação (com miniaturas comprimidas das caixas), as tomas dos últimos 14 dias e os contactos com a cache local em Room.

Mais detalhes em [architecture.md](architecture.md), [ai/README.md](ai/README.md) e [docs/README.md](docs/README.md).

## Equipa

- Diogo Pereira
- Bruno Paiva
- Tiago Fontes
- Guilherme Nogueira
