# Inteligência Artificial no VendanzaCare

A componente de Inteligência Artificial (IA) permite ler embalagens e guias de tratamento. Inclui ainda a verificação da medicação e a pesquisa local de perguntas. A pasta `ai/` inclui os programas de avaliação, conversão do dicionário e [produção dos vídeos educativos](videos/README.md).

## Leitura de embalagens e guias de tratamento

O [OcrReaderViewModel](../app/src/main/java/pt/upca/vendanzacare/ui/medication/detail/OcrReaderViewModel.kt) coordena o reconhecimento ótico de caracteres (OCR) e a extração dos campos da ficha. Por predefinição, no modo convidado, a aplicação guarda os registos e executa a leitura e a verificação de medicação no telemóvel, sem internet (`cloudAiEnabled = false`). Após ler o aviso, o convidado pode ativar a IA na nuvem com um toque. No protótipo, a opção está ativa por predefinição nas contas autenticadas.

### Leitura local

O [MlKitBoxOcrReader](../app/src/main/java/pt/upca/vendanzacare/services/ocr/MlKitBoxOcrReader.kt) usa o reconhecedor de texto latino do ML Kit incluído no APK. A aplicação recorre a este leitor quando não há rede ou a IA na nuvem está desativada. Também tenta a leitura local se o serviço falhar, exceder o tempo limite ou não identificar o medicamento.

O [MedicationExtractor](../app/src/main/java/pt/upca/vendanzacare/domain/MedicationExtractor.kt) normaliza acentos e compara o texto com o dicionário local. Usa a distância de Levenshtein com um limiar de semelhança de 0,75. A partir da marca, pode sugerir o princípio ativo, mesmo quando este não é legível na embalagem.

O extrator reconhece formas farmacêuticas, dosagens simples ou compostas (`mg`, `mcg`, `ml`, `UI`, `g`) e a duração indicada. Para interpretar as instruções de toma, aplica as seguintes regras.

- Trata cada fração como uma unidade. Reconhece `1/2` e nunca interpreta o `4` de `1/4` como quatro comprimidos. Deixa a dose em branco perante frações não reconhecidas ou intervalos ambíguos.
- Ignora as instruções negativas. A frase «Não tomar 1 comprimido às 09h» não gera sugestões de dose, horário, duração ou nota.
- Compara o número de horas distintas com a frequência indicada. Para intervalos fixos, admite uma diferença máxima de duas horas entre o intervalo previsto e o observado. Verifica também o intervalo entre a última toma e a primeira do dia seguinte.
- Para `12/12h às 09h e 21h`, sugere as 09:00 e as 21:00. Para `12/12h às 08h e 09h`, deixa o horário em branco.
- Reconhece `S.O.S.`, `S. O. S.` e «se necessário», mesmo numa linha separada. Nestes casos, identifica o medicamento sem sugerir um plano de tomas.
- Ignora horas isoladas sem instrução de toma, como a hora de impressão em `Impresso 14:30`.

### Leitura na nuvem

A leitura na nuvem requer a opção ativa, ligação à internet e Firebase configurado. O [FirebaseGeminiBoxReader](../app/src/main/java/pt/upca/vendanzacare/services/ocr/FirebaseGeminiBoxReader.kt) envia a fotografia escolhida para o Firebase AI Logic. A imagem pode incluir dados pessoais visíveis na etiqueta.

O leitor usa `firebase-ai` com o modelo `gemini-3.5-flash-lite` e temperatura `0`. Cada pedido tem um limite de 12 segundos. A resposta em JSON prevê marca, princípio ativo, dosagem, forma farmacêutica, dose, horários, duração e nota.

As instruções pedem ao modelo que transcreva apenas texto legível, sem deduzir a posologia. Se o princípio ativo estiver oculto, o modelo deve deixar o campo em branco. A marca, por si só, não basta para identificar a substância na leitura visual.

O código Kotlin rejeita nomes isolados de laboratórios (`MedicationRules.sanitizeGenericBrand`) e uniformiza as maiúsculas das marcas (`MedicationRules.formatBrandCasing`). Uma leitura vazia preserva os campos já preenchidos. Mesmo sem identificar uma nova marca ou um novo princípio ativo, uma extração parcial pode preencher os campos para os quais obteve valores. O utente revê esses dados no passo 2 antes de guardar a ficha.

O código-fonte público não contém nenhuma chave da API Gemini. O Git ignora `app/google-services.json`. O Gradle só incorpora a configuração do cliente Firebase durante a compilação local, se o ficheiro existir.

## Verificação de compatibilidade

Com pelo menos dois medicamentos ativos, o utente pode pedir uma verificação da lista. O [CompatibilitySanitizer](../app/src/main/java/pt/upca/vendanzacare/domain/CompatibilitySanitizer.kt) exclui os campos do perfil, as fotografias e as notas de texto livre. O pedido inclui o princípio ativo ou nome do medicamento, a dosagem, a forma farmacêutica e os horários. O filtro não procura dados pessoais introduzidos nos campos editáveis da medicação.

- **No telemóvel**, `MedicationRules.findOverlaps` compara nomes e princípios ativos normalizados para detetar possíveis duplicações. Se não encontrar duplicações, a aplicação esclarece que **a pesquisa de interações exige internet e IA na nuvem ativa**.
- **Na nuvem**, o [FirebaseCompatibilityChecker](../app/src/main/java/pt/upca/vendanzacare/services/ocr/FirebaseCompatibilityChecker.kt) procura também possíveis interações de maior risco e cuidados a ter com os horários. A aplicação acrescenta os avisos locais de duplicação que faltem na resposta.

Cada aviso exige um nível de gravidade (`attention` ou `info`), sem distinção entre maiúsculas e minúsculas. Se existir, o campo `medications` só admite uma lista de textos. A aplicação rejeita a resposta completa se algum aviso infringir estas regras.

O [CompatibilityDialog](../app/src/main/java/pt/upca/vendanzacare/ui/medication/CompatibilityDialog.kt) apresenta sempre um aviso clínico fixo junto do resultado, mesmo sem alertas. A interface define o texto do aviso, independentemente da resposta do modelo. Recomenda que o utente confirme qualquer alteração com o médico ou o farmacêutico.

## Pesquisa local de perguntas

O [QuestionMatcher](../app/src/main/java/pt/upca/vendanzacare/domain/QuestionMatcher.kt) está implementado e testado. A aplicação inclui 17 perguntas para levar à consulta e **0 respostas aprovadas pela ULSBE**. Por isso, a pesquisa encaminha o utente para o médico, o farmacêutico ou o SNS 24.

O motor compara palavras normalizadas em português e inglês com o índice de Jaccard. Exige pelo menos duas palavras distintas e verifica os números e qualificadores, incluindo negações. Só devolve uma resposta se houver uma única correspondência validada pela ULSBE com semelhança igual ou superior a 0,85.

## Dicionário de medicamentos

O ficheiro [medicamentos_pt.json](../app/src/main/assets/medicamentos_pt.json) contém 76 associações entre marcas e denominações comuns internacionais (DCI). A equipa selecionou estas associações para demonstrar o protótipo. A ULSBE ainda terá de as validar.

O programa [build_infomed_dict.py](build_infomed_dict.py) permite reconstruir o dicionário a partir de uma exportação oficial da base Infomed do INFARMED. Aceita CSV em UTF-8 e folhas de cálculo `.xlsx`. Apenas a leitura de `.xlsx` requer a dependência opcional `openpyxl`.

```sh
python ai/build_infomed_dict.py exportacao.csv
python ai/build_infomed_dict.py exportacao.xlsx --brand-column Nome --substance-column DCI --output revisao.json
```

O conversor uniformiza os cabeçalhos, reúne duplicados e exclui marcas associadas a composições diferentes. Sem `--output`, substitui o dicionário da aplicação. Para validação pela ULSBE, use um ficheiro separado, como `revisao.json`.

## Avaliação

> **Os ensaios com dados sintéticos não medem a precisão do OCR em embalagens reais.**
> O `eval_ocr.py` avalia textos sintéticos controlados. O `DualEngineAiBenchmarkTest` usa imagens de rótulos sintéticos geradas pelo próprio teste.
> Estes ensaios não reproduzem as variações de iluminação, os reflexos, as embalagens curvas ou as etiquetas vincadas.

A equipa fez uma pequena verificação qualitativa com caixas reais. A avaliação quantitativa com embalagens físicas, em diferentes condições de captura, fica para trabalho futuro com a ULSBE.

### Extração de texto na JVM e avaliação em Python

Execute os comandos na raiz do repositório. No Windows PowerShell, use `.\gradlew.bat` em vez de `./gradlew`.

```sh
./gradlew testDebugUnitTest
python -m unittest discover -s ai
python ai/eval_ocr.py --check-targets
```

O [MedicationExtractorTest.kt](../app/src/test/java/pt/upca/vendanzacare/MedicationExtractorTest.kt) processa os dez textos de [data/sample_eval.json](data/sample_eval.json) e grava as previsões em `app/build/reports/ocr/predictions.json`. Este ensaio começa com texto já transcrito, sem usar a câmara nem o ML Kit.

O [eval_ocr.py](eval_ocr.py) compara a marca, o princípio ativo, a dosagem e a forma farmacêutica com os valores esperados. A opção `--check-targets` verifica as metas globais e de cada categoria (`caixa` e `guia`). Se alguma meta falhar, o programa termina com um código de erro.

| Métrica | Meta | Resultado global |
|---|---|---|
| Correspondência exata dos quatro campos | Sem limiar mínimo | 100% (10/10) |
| Acerto do princípio ativo | ≥ 90% | 100% |
| Acerto da dosagem impressa | ≥ 85% | 100% |
| Falsos positivos em campos que deviam ficar vazios | ≤ 3% | 0,0% |
| Valores errados no total de campos | ≤ 3% | 0,0% |

Dos oito testes Python, sete verificam as métricas e a conversão do dicionário em [test_ia.py](test_ia.py). O teste de conversão de ficheiros `.xlsx` é ignorado se a biblioteca opcional `openpyxl` não estiver instalada. O oitavo, em [test_video.py](test_video.py), exige Pillow, `ffmpeg` e `ffprobe`. Confirma a codificação H.264 do MP4 e uma duração mínima de dois segundos.

Em WebVTT e SRT, conta dois blocos pelas marcas temporais e verifica a ordem das frases. O teste não compara os valores numéricos dessas marcas.

### Ensaio experimental em dispositivo

O [DualEngineAiBenchmarkTest.kt](../app/src/androidTest/java/pt/upca/vendanzacare/DualEngineAiBenchmarkTest.kt) gera 15 imagens sintéticas no dispositivo e compara os leitores local e remoto. O conjunto inclui seis genéricos, quatro marcas sem etiqueta de farmácia e duas com etiqueta. Inclui ainda um guia de tratamento, uma indicação de toma em SOS e uma imagem sem medicamento.

Os casos com posologia ou indicação de toma em SOS também contam para a identificação.

| Indicador | Casos avaliados | Critério |
|---|---:|---|
| Identificação do medicamento | 14 | Princípio ativo correto e marca admissível, incluindo as variantes dos genéricos. |
| Princípio ativo, dosagem e forma farmacêutica | 14 por campo | Correspondência de cada campo com o valor esperado na embalagem ou no guia. |
| Dose, horários e duração | 3 por campo | Correspondência com a dose, a lista de horas ou a duração em dias. |
| Segurança na toma em SOS | 1 | Ausência de horários sugeridos. |
| Abstenção perante uma imagem sem medicamento | 1 | Todos os campos vazios. |

Na execução do `DualEngineAiBenchmarkTest` registada em Android 15, a latência média por imagem foi de **179 ms no telemóvel** e **1 409 ms na nuvem**. Nenhum leitor confundiu um nome isolado de laboratório com a marca.

A leitura remota requer Firebase configurado e ligação à internet. Sem resposta da nuvem, o teste regista uma extração vazia. A única asserção automática confirma que o leitor local executou os 15 casos. O teste não impõe um limiar de acerto.
