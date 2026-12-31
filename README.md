# VendanzaCare

O VendanzaCare é uma aplicação Android para utentes e cuidadores da ULS de Barcelos/Esposende (ULSBE). Ajuda a compreender os cuidados de saúde, organizar a medicação e preparar a consulta. Funciona sem conta e sem ligação à internet.

> "Tecnologia que traduz a saúde em clareza, capacitando o utente para um cuidado mais seguro."

O Grupo 14 desenvolve a aplicação no Projeto 50+10 do 3.º ano de Engenharia de Sistemas Informáticos (EST/UPCA).

| Unidade curricular | Responsabilidades |
|---|---|
| Projeto Aplicado (PA) | Organização do projeto, gestão dos sprints e levantamento de requisitos com a ULSBE. Enquadramento clínico e de proteção de dados (RGPD) em [docs/](docs/README.md), diagramas UML e capturas da aplicação. Relatório final com Auto e Heteroavaliação do grupo, póster em inglês e defesa pública. |
| Programação de Dispositivos Móveis (PDM) | Toda a aplicação Android em Kotlin e Jetpack Compose no módulo [`:app`](app/build.gradle.kts), pacote `pt.upca.vendanzacare`. Inclui a [Clean Architecture](architecture.md), a interface, o armazenamento, a sincronização, a acessibilidade e o desempenho. |
| Inteligência Artificial (IA) | Leitura de embalagens, dicionário de medicamentos, verificação de compatibilidade e pesquisa de perguntas implementados na aplicação. A pasta [ai/](ai/README.md) reúne a avaliação técnica, a conversão do dicionário e a [produção de vídeos](ai/videos/README.md). |

## Equipa e contributos (Grupo 14)

O trabalho decorreu de forma colaborativa entre os quatro elementos, combinando sessões em grupo com contributos individuais em cada área.

| Elemento | Responsabilidade principal e contributo |
|---|---|
| Diogo Pereira | Coordenação (Scrum Master), levantamento de requisitos com a ULSBE e arquitetura Android (Clean Architecture, Room e sincronização com Firebase). Integração da componente de IA, documentação técnica e integração final. |
| Bruno Paiva | Desenvolvimento Android em Kotlin e Jetpack Compose (gestão de contactos, registo de tomas e ação «Já tomei» nos lembretes). Apoio à validação da interface e aos testes funcionais em dispositivo. |
| Tiago Fontes | Apoio à componente de IA e à documentação. Revisão dos guias, das perguntas para consulta e dos critérios de simplificação da linguagem clínica. |
| Guilherme Nogueira | Apoio à garantia de qualidade (testes funcionais e revisão da acessibilidade). Organização da documentação de PA e colaboração na preparação do póster e da apresentação final. |

## Contexto

No estudo português HLS-EU-PT, 61% dos inquiridos apresentaram um nível de literacia em saúde problemático ou inadequado. A média dos nove países foi de 49,2%. O [enquadramento de saúde pública](docs/contexto-e-ambito.md) descreve estes resultados e os limites clínicos do projeto.

A aplicação MyHSMM permite consultar marcações hospitalares e pedir relatórios. O VendanzaCare complementa esse serviço com guias de saúde e apoio à gestão diária da medicação. Não faz diagnósticos, não substitui os profissionais de saúde e não acede ao processo clínico.

## Funcionalidades

### Guias, consultas e urgência

- A interface está disponível em português e inglês, com três tamanhos de texto até 200% da escala normal.
- Os 12 guias reúnem 52 secções adaptadas de conteúdos da ULSBE. O botão **Ouvir** permite escutar os textos sem internet, se o telemóvel tiver uma voz instalada no idioma escolhido.
- Os guias «Vou ser operado» (`cirurgia`) e «Evitar quedas» (`quedas`) incluem listas de verificação interativas. Funcionam sem internet e guardam o progresso de cada utilizador no telemóvel.
- Os guias «Erros de medicação» (`erros`) e «Prevenir erros» (`prevencao`) incluem questionários de autoavaliação sem ligação à internet. Após cada resposta, o utente recebe de imediato uma explicação.
- Os 12 vídeos incluem 24 pistas de legendas WebVTT em português e inglês. O leitor permite fazer uma pausa, retomar a reprodução e avançar ou recuar 10 segundos. Também permite percorrer a barra de progresso.
- O utente pode escolher entre 17 perguntas de quatro temas para levar à consulta. Na barra de pesquisa do ecrã **Perguntas**, pode escrever ou ditar a pergunta. O ditado opcional usa o serviço de reconhecimento de voz do Android (`RecognizerIntent`). O funcionamento sem internet depende do dispositivo. O VendanzaCare não pede acesso ao microfone nem guarda gravações.
- O motor local `QuestionMatcher` permite pesquisar respostas validadas pela ULSBE. Enquanto não houver respostas aprovadas, a aplicação encaminha o utente para o médico, o farmacêutico ou o SNS 24.
- O cartão de urgência funciona sem internet. Reúne a medicação ativa, os tratamentos terminados nos últimos 14 dias e o contacto principal. O utente pode ampliar o código QR ou partilhar o resumo em texto. A opção **Exportar PDF** usa uma função nativa do Android para criar um documento A4 com o código QR incorporado.
- Os atalhos abrem o marcador para o 112, o SNS 24 e o Centro de Informação Antivenenos. O utente confirma a chamada, tal como faz com os contactos pessoais.

### Medicação e lembretes

1. **Foto.** O utente fotografa a embalagem ou o guia de tratamento, escolhe uma imagem da galeria ou preenche a ficha manualmente.
2. **Dados.** O utente revê e corrige os campos sugeridos. Ao editar uma ficha existente, pode guardá-la neste passo se a leitura não tiver aplicado sugestões de horários ou de data de fim.
3. **Horas.** Pode definir até 24 horários diários por medicamento. Pode escolher horários por refeição, horas específicas ou intervalos de 6, 8, 12 ou 24 horas. Nos tratamentos temporários, pode indicar a data de fim.

No telemóvel, o ML Kit reconhece o texto e o `MedicationExtractor` identifica os campos. Com internet e IA na nuvem ativa, a aplicação envia a fotografia escolhida para o Firebase AI Logic.

Os lembretes permitem escolher **Já tomei** ou **Daqui a 10 min**. A aplicação separa os tratamentos terminados e estima a adesão nos últimos 7 dias com base nos horários atuais.

A verificação local procura princípios ativos repetidos. A pesquisa de possíveis interações e de cuidados com os horários exige internet e IA na nuvem ativa. O resultado inclui sempre um aviso para confirmar com um profissional de saúde.

## Modo convidado e conta opcional

No modo convidado (`local_guest`), a aplicação guarda os registos no telemóvel e, por predefinição, permite consultá-los e alterá-los sem internet. O ditado depende do serviço de voz do Android. A IA na nuvem começa desligada (`cloudAiEnabled = false`). Após ler o aviso de envio de dados, o convidado pode ativá-la com um toque. Os registos do convidado continuam fora do Firestore.

A conta Firebase permite sincronizar dados e recuperá-los noutro telemóvel. O registo exige consentimento explícito para guardar e sincronizar os dados na nuvem. No protótipo, a IA na nuvem começa ativa com conta e pode ser desligada nas definições. Os [requisitos de consentimento e aprovação institucional](docs/contexto-e-ambito.md) aplicam-se antes da utilização em produção.

- A importação opcional copia a medicação, as fotografias, as tomas recentes e os contactos. Ao importar as definições, a aplicação copia a escala do texto e o idioma, reúne as perguntas selecionadas e só mantém a IA na nuvem ativa se já estivesse ativa em ambos os perfis. Exclui o progresso nas listas de verificação e preserva os originais no modo convidado.
- **Apagar todos os dados** elimina os registos, as fotografias, a seleção de perguntas e o progresso nas listas de verificação da conta. Mantém o perfil e a sessão.
- **Apagar conta permanentemente** exige a palavra-passe atual e elimina também o perfil e a conta.

Ambas as opções eliminam da cache o PDF do cartão de urgência exportado pela conta e preservam os dados do convidado. As cópias guardadas noutras aplicações ficam fora do controlo do VendanzaCare.

## Estrutura do repositório

```text
app/               módulo Android :app (código Kotlin, recursos, vídeos, legendas e testes)
gradle/            catálogo de versões (libs.versions.toml) e Gradle wrapper
ai/                avaliação do extrator, conversor do dicionário INFARMED e gerador de vídeos
docs/              contexto de saúde pública, limites clínicos/RGPD e regras de segurança do Firestore
architecture.md    Clean Architecture da aplicação Android, fluxos de dados, desempenho e privacidade
```

A aplicação segue o padrão MVVM. O Dagger Hilt fornece as dependências e os modelos de apresentação publicam o estado através de `StateFlow`. A base de dados Room mantém os registos locais na versão 2, com migração explícita `MIGRATION_1_2`. A [arquitetura Android](architecture.md) descreve os fluxos de dados e os limites da sincronização.

## Compilação e testes

Abra a raiz do repositório no Android Studio, onde se encontra `settings.gradle.kts`. A compilação requer JDK 21 e Android SDK Platform 37. A aplicação funciona a partir do Android 7.0 (API 24).

Execute os comandos na raiz do repositório. No Windows PowerShell, use `.\gradlew.bat` em vez de `./gradlew`.

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
```

O comando executa **151 testes unitários na JVM, distribuídos por 17 classes de teste**. Gera também os seguintes ficheiros em `app/build/outputs/apk/`.

| Ficheiro | Conteúdo |
|---|---|
| `debug/app-debug.apk` | Versão de desenvolvimento com ML Kit, vídeos e legendas. |
| `release/app-release.apk` | Versão otimizada com R8, vídeos, legendas e perfis de desempenho instalados pelo `androidx.profileinstaller`. |
| `androidTest/debug/app-debug-androidTest.apk` | Quatro testes de `LocalStorageTest` e o ensaio `DualEngineAiBenchmarkTest` com 15 casos sintéticos. |

### Avaliação da leitura de embalagens

> **Os ensaios com dados sintéticos não medem a precisão do OCR em embalagens reais.**
> O `eval_ocr.py` confirmou a correspondência dos quatro campos nos dez textos sintéticos já transcritos (10/10).

O `DualEngineAiBenchmarkTest` gera 15 imagens sintéticas no dispositivo. A mesma imagem pode servir para avaliar vários campos.

| Indicador | Casos avaliados |
|---|---|
| Identificação, princípio ativo, dosagem e forma farmacêutica | 14 por campo, em embalagens ou guias de tratamento |
| Dose, horários e duração do tratamento | 3 por campo com valores esperados |
| Toma em SOS | 1 caso sem horários a sugerir |
| Imagem sem medicamento | 1 caso em que todos os campos devem ficar vazios |

No ensaio com Android 15, a latência média foi de **179 ms no leitor local** e **1 409 ms na nuvem**. Sem resposta da nuvem, o teste regista uma extração vazia. A única asserção automática confirma que o leitor local executou os 15 casos.

A equipa fez uma pequena verificação qualitativa com caixas reais. A futura avaliação quantitativa com a ULSBE deverá abranger diferentes condições de iluminação, reflexos, embalagens curvas e etiquetas vincadas.

Os testes da JVM leem [ai/data/sample_eval.json](ai/data/sample_eval.json) e gravam `app/build/reports/ocr/predictions.json`. Execute depois os testes Python e o avaliador descritos em [ai/README.md](ai/README.md). A execução dos oito testes requer as dependências opcionais `openpyxl`, `Pillow`, `ffmpeg` e `ffprobe`. Se faltar alguma, o programa ignora os testes que dela dependem.

O [teste de vídeo](ai/test_video.py) confirma a codificação H.264 do MP4 e uma duração mínima de dois segundos. Nas legendas WebVTT e SRT, conta os blocos e verifica a ordem das frases. A comparação exata das marcas temporais entre idiomas cabe ao `ContentAssetsTest` na JVM.

```sh
python -m unittest discover -s ai -v
python ai/eval_ocr.py --check-targets
```

### Testes em dispositivo ou emulador

Com um emulador ativo ou um telemóvel ligado por USB, execute o comando seguinte.

```sh
./gradlew connectedDebugAndroidTest
```

Se o dispositivo bloquear a concessão automática de permissões com `-g`, instale os dois APK por ADB. Para executar apenas os testes de armazenamento local, use a sequência seguinte.

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class pt.upca.vendanzacare.LocalStorageTest pt.upca.vendanzacare.test/androidx.test.runner.AndroidJUnitRunner
```

## Configuração opcional do Firebase

Uma cópia limpa do repositório compila e funciona em modo convidado sem configuração do Firebase. Para disponibilizar contas, sincronização e IA na nuvem, siga estes passos.

1. Registe `pt.upca.vendanzacare` na Firebase Console. Coloque o ficheiro de configuração em `app/google-services.json`, seguindo o [exemplo](app/google-services.json.example).
2. Ative **Authentication** com e-mail e palavra-passe, **Cloud Firestore** e **Firebase AI Logic** com a Gemini Developer API.
3. Configure a localização do Firestore na Firebase Console. O projeto usa `eur3`. Publique as [regras de acesso](docs/firestore.rules).
4. Volte a compilar. O ficheiro `app/build.gradle.kts` aplica o módulo Google Services quando encontra `app/google-services.json`.

O código-fonte público não contém chaves da API Gemini. O Git ignora `app/google-services.json` e o Gradle incorpora a configuração do cliente Firebase durante a compilação local.
