# VendanzaCare

O VendanzaCare é uma aplicação Android para utentes e cuidadores da ULS de Barcelos/Esposende (ULSBE). Ajuda a compreender os cuidados de saúde, organizar a medicação e preparar a consulta. Funciona sem conta e sem ligação à internet.

> "Tecnologia que traduz a saúde em clareza, capacitando o utente para um cuidado mais seguro."

O Grupo 14 desenvolve a aplicação no Projeto 50+10 do 3.º ano de Engenharia de Sistemas Informáticos (EST/UPCA).

| Unidade curricular | Responsabilidades |
|---|---|
| Projeto Aplicado (PA) | Organização do projeto, gestão dos sprints e levantamento de requisitos com a ULSBE. Enquadramento clínico e de proteção de dados (RGPD) em [docs/](docs/README.md) e diagramas UML e ER. Relatório final com Auto e Heteroavaliação do grupo, póster em inglês e defesa pública. |
| Programação de Dispositivos Móveis (PDM) | Toda a aplicação Android em Kotlin e Jetpack Compose no módulo [`:app`](app/src/main/java/pt/upca/vendanzacare/), pacote `pt.upca.vendanzacare`. Inclui a [Clean Architecture](architecture.md), a interface, o armazenamento, a sincronização, a acessibilidade e o desempenho. |
| Inteligência Artificial (IA) | Leitura de embalagens, dicionário de medicamentos, verificação de compatibilidade e pesquisa de perguntas implementados na aplicação. A pasta [ai/](ai/README.md) reúne a avaliação técnica, a conversão do dicionário e a [produção de vídeos](ai/videos/README.md). |

## Equipa e contributos (Grupo 14)

O trabalho decorreu de forma colaborativa entre os quatro elementos, combinando sessões de desenvolvimento e revisão em grupo com contribuições individuais no repositório.

| Elemento | Papel e áreas de contributo |
|---|---|
| Diogo Pereira | Scrum Master e coordenação do projeto; levantamento de requisitos com a ULSBE, arquitetura Android (Clean Architecture, Room e sincronização Firebase), integração da componente de IA, documentação técnica e integração final. |
| Bruno Paiva | Desenvolvimento Android em Kotlin e Jetpack Compose (gestão de contactos, registo de tomas e ação «Já tomei» nos lembretes), apoio à validação de interface e testes funcionais em dispositivo. |
| Tiago Fontes | Apoio à componente de IA, revisão de conteúdos em linguagem clara (guias de saúde, perguntas para consulta e critérios de simplificação clínica) e apoio à documentação. |
| Guilherme Nogueira | Apoio à garantia de qualidade (testes funcionais e revisão de acessibilidade), organização documental de PA e apoio à preparação do póster e da apresentação final. |

## Contexto

No estudo português HLS-EU-PT, 61% dos inquiridos apresentaram um nível de literacia em saúde problemático ou inadequado. A média dos nove países foi de 49,2%. O [enquadramento de saúde pública](docs/contexto-e-ambito.md) descreve estes resultados e os limites clínicos do projeto.

A aplicação MyHSMM permite consultar marcações hospitalares e pedir relatórios. O VendanzaCare complementa esse serviço com guias de saúde e apoio à gestão diária da medicação. Não faz diagnósticos, não substitui os profissionais de saúde e não acede ao processo clínico.

## Funcionalidades

### Guias, consultas e urgência

- A interface está disponível em português e inglês, com três tamanhos de texto até 200% da escala normal.
- Os 12 guias reúnem 52 secções adaptadas de conteúdos da ULSBE. O botão **Ouvir** permite escutar os textos em português ou inglês sem ligação à internet.
- Os 12 vídeos incluem 24 pistas de legendas WebVTT em português e inglês. O leitor permite pausar, retomar, avançar ou recuar 10 segundos e percorrer a barra de progresso.
- O utente pode escolher entre 17 perguntas de quatro temas para levar à consulta. O motor local `QuestionMatcher` está preparado para pesquisar respostas validadas pela ULSBE. A aplicação ainda não inclui respostas aprovadas e encaminha o utente para o médico, o farmacêutico ou o SNS 24.
- O cartão de urgência inclui um código QR ampliável, disponível sem internet. O resumo partilhável reúne a medicação ativa, os tratamentos terminados nos últimos 14 dias e o contacto principal.
- Os atalhos abrem o marcador para o 112, o SNS 24 e o Centro de Informação Antivenenos. O utente confirma a chamada, tal como faz com os contactos pessoais.

### Medicação e lembretes

1. **Foto.** O utente fotografa a embalagem ou o guia de tratamento, escolhe uma imagem da galeria ou preenche a ficha manualmente.
2. **Dados.** O utente revê e corrige os campos sugeridos. Ao editar uma ficha existente, pode guardá-la neste passo.
3. **Horas.** Pode escolher horários por refeição, horas específicas ou intervalos de 6, 8, 12 ou 24 horas. Nos tratamentos temporários, pode indicar a data de fim.

No telemóvel, o ML Kit reconhece o texto e o `MedicationExtractor` identifica os campos. Com internet e IA na nuvem ativa, a aplicação envia a fotografia escolhida para o Firebase AI Logic.

Os lembretes permitem escolher **Já tomei** ou **Daqui a 10 min**. A aplicação separa os tratamentos terminados e estima a adesão nos últimos 7 dias com base nos horários atuais.

A verificação local procura princípios ativos repetidos. A pesquisa de possíveis interações e de cuidados com os horários exige internet e IA na nuvem ativa. O resultado inclui sempre um aviso para confirmar com um profissional de saúde.

## Modo convidado e conta opcional

Por predefinição, o modo convidado (`local_guest`) é **100% local e funciona sem internet**. A IA na nuvem começa desligada (`cloudAiEnabled = false`). Após ler o aviso de envio de dados, o convidado pode ativá-la com um toque. Os registos do convidado continuam fora do Firestore.

A conta Firebase permite sincronizar dados e recuperá-los noutro telemóvel. O registo exige consentimento explícito. No protótipo, a IA na nuvem está ativa por predefinição com conta e pode ser desligada nas definições. Os [requisitos de consentimento e aprovação institucional](docs/contexto-e-ambito.md) aplicam-se antes da utilização em produção.

- A importação opcional copia a medicação, as fotografias, as tomas recentes, os contactos e as definições. Os originais ficam no modo convidado.
- **Apagar todos os dados** elimina os registos, as fotografias e as perguntas selecionadas da conta. Mantém o perfil e a sessão.
- **Apagar conta permanentemente** exige a palavra-passe atual e elimina também o perfil e a conta. Ambas as opções preservam os dados do convidado.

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

O comando executa **120 testes unitários na JVM, distribuídos por 15 classes de teste**. Gera também os seguintes ficheiros em `app/build/outputs/apk/`.

| Ficheiro | Conteúdo |
|---|---|
| `debug/app-debug.apk` | Versão de desenvolvimento com ML Kit, vídeos e legendas. |
| `release/app-release.apk` | Versão otimizada com R8, vídeos, legendas e perfis de desempenho instalados pelo `androidx.profileinstaller`. |
| `androidTest/debug/app-debug-androidTest.apk` | Quatro testes de `LocalStorageTest` e o ensaio `DualEngineAiBenchmarkTest` com 15 casos sintéticos. |

### Avaliação da leitura de embalagens

> **Os resultados de 10/10 e 15/15 não medem a precisão do OCR em caixas físicas de medicamentos.**
> O `eval_ocr.py` verifica a extração a partir de dez textos sintéticos controlados. O `DualEngineAiBenchmarkTest` obteve 15/15 num ensaio experimental em dispositivo com rótulos sintéticos. A asserção automática verifica apenas a execução dos casos locais.

A equipa fez uma pequena verificação qualitativa com caixas reais. A futura avaliação quantitativa com a ULSBE deverá abranger diferentes condições de iluminação, reflexos, embalagens curvas e etiquetas vincadas.

Os testes da JVM leem [ai/data/sample_eval.json](ai/data/sample_eval.json) e gravam `app/build/reports/ocr/predictions.json`. Execute depois os oito testes Python e o avaliador descritos em [ai/README.md](ai/README.md).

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
