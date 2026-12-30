# Inteligência Artificial no VendanzaCare

A componente de Inteligência Artificial (IA) permite ler embalagens e guias de tratamento. Inclui ainda a verificação da medicação e a pesquisa local de perguntas. A pasta `ai/` inclui os programas de avaliação, conversão do dicionário e [produção dos vídeos educativos](videos/README.md).

## Leitura de embalagens e guias de tratamento

O [OcrReaderViewModel](../app/src/main/java/pt/upca/vendanzacare/ui/medication/detail/OcrReaderViewModel.kt) coordena o reconhecimento ótico de caracteres (OCR) e a extração dos campos da ficha. Por predefinição, o modo convidado funciona 100% no telemóvel e sem internet (`cloudAiEnabled = false`). Após ler o aviso, o convidado pode ativar a IA na nuvem com um toque. No protótipo, a opção está ativa por predefinição nas contas autenticadas.

### Leitura local

O [MlKitBoxOcrReader](../app/src/main/java/pt/upca/vendanzacare/services/ocr/MlKitBoxOcrReader.kt) usa o reconhecedor de texto latino do ML Kit incluído no APK. A aplicação recorre a este leitor quando não há rede ou a IA na nuvem está desativada. Também tenta a leitura local se o serviço falhar, exceder o tempo limite ou não identificar o medicamento.

O [MedicationExtractor](../app/src/main/java/pt/upca/vendanzacare/domain/MedicationExtractor.kt) normaliza acentos e compara o texto com o dicionário local. Usa a distância de Levenshtein com um limiar de semelhança de 0,75. A partir da marca, pode sugerir o princípio ativo, mesmo quando este não é legível na embalagem.

O extrator reconhece formas farmacêuticas, dosagens simples ou compostas (`mg`, `mcg`, `ml`, `UI`, `g`) e a duração indicada. Para interpretar as instruções de toma, aplica as seguintes regras.

- Trata cada fração como uma unidade. Reconhece `1/2` e nunca interpreta o `4` de `1/4` como quatro comprimidos. Deixa a dose em branco perante frações não reconhecidas ou intervalos ambíguos.
- Filtra instruções negativas ao extrair notas e horários por refeição. «Não tomar em jejum» não gera uma indicação de jejum nem um alarme matinal.
- Dá prioridade às horas impressas. Em `12/12h às 09h e 21h`, sugere as 09:00 e as 21:00. Se o número de horas distintas não corresponder ao intervalo, não sugere horários.
- Normaliza `S.O.S.` e `S. O. S.`. As indicações de toma em SOS ou «se necessário» não geram alarmes diários.
- Ignora horas isoladas sem instrução de toma, como a hora de impressão em `Impresso 14:30`.

### Leitura na nuvem

A leitura na nuvem requer a opção ativa, ligação à internet e Firebase configurado. O [FirebaseGeminiBoxReader](../app/src/main/java/pt/upca/vendanzacare/services/ocr/FirebaseGeminiBoxReader.kt) envia a fotografia escolhida para o Firebase AI Logic. A imagem pode incluir dados pessoais visíveis na etiqueta.

O leitor usa `firebase-ai` com o modelo `gemini-3.5-flash-lite`, temperatura `0` e um limite de 12 segundos. O esquema JSON prevê marca, princípio ativo, dosagem, forma, dose, horários, duração e nota. As instruções pedem ao modelo que transcreva apenas texto legível, sem deduzir a posologia. Se uma etiqueta, sombra, dedo ou recorte ocultar o princípio ativo, o modelo deve deixar o campo vazio. A marca, por si só, não basta para preencher esse campo na leitura visual.

O código Kotlin rejeita nomes isolados de laboratórios (`MedicationRules.sanitizeGenericBrand`) e uniformiza as maiúsculas das marcas (`MedicationRules.formatBrandCasing`). Uma leitura vazia preserva os campos já preenchidos. O utente revê os dados antes de guardar a ficha.

O código-fonte público não contém nenhuma chave da API Gemini. O Git ignora `app/google-services.json`. O Gradle só incorpora a configuração do cliente Firebase durante a compilação local, se o ficheiro existir.

## Verificação de compatibilidade

Com pelo menos dois medicamentos ativos, o utente pode pedir uma verificação da lista. O [CompatibilitySanitizer](../app/src/main/java/pt/upca/vendanzacare/domain/CompatibilitySanitizer.kt) exclui os campos do perfil, as fotografias e as notas de texto livre. O pedido inclui o princípio ativo ou nome do medicamento, a dosagem, a forma farmacêutica e os horários. O filtro não procura dados pessoais introduzidos nos campos editáveis da medicação.

- **No telemóvel**, `MedicationRules.findOverlaps` compara nomes e princípios ativos normalizados para detetar possíveis duplicações. Se não encontrar duplicações, a aplicação esclarece que **a pesquisa de interações exige internet e IA na nuvem ativa**.
- **Na nuvem**, o [FirebaseCompatibilityChecker](../app/src/main/java/pt/upca/vendanzacare/services/ocr/FirebaseCompatibilityChecker.kt) procura também possíveis interações de maior risco e cuidados a ter com os horários. A aplicação acrescenta os avisos locais de duplicação que faltem na resposta.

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

> **Os resultados de 10/10 e 15/15 não medem a precisão do OCR em caixas físicas de medicamentos.**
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

Dos oito testes Python, sete verificam as métricas e a conversão do dicionário em [test_ia.py](test_ia.py). O oitavo, em [test_video.py](test_video.py), verifica a codificação MP4 e as marcas temporais das legendas WebVTT e SRT. O teste de vídeo requer Pillow, `ffmpeg` e `ffprobe`.

### Ensaio experimental em dispositivo

O [DualEngineAiBenchmarkTest.kt](../app/src/androidTest/java/pt/upca/vendanzacare/DualEngineAiBenchmarkTest.kt) gera 15 imagens sintéticas e compara os leitores local e remoto. O conjunto inclui seis genéricos, quatro marcas sem etiqueta de farmácia e duas com etiqueta. Os restantes casos são um guia de tratamento, uma indicação de toma em SOS e uma imagem sem medicamento.

| Leitor | Resultado registado num ensaio com Android 15 | Tempo médio por caso |
|---|---|---|
| ML Kit e `MedicationExtractor` | 15/15 | 179 ms |
| Firebase AI Logic | 15/15 | 1 409 ms |

Nesse ensaio, nenhum leitor confundiu um nome isolado de laboratório com a marca. A asserção automática confirma apenas que o leitor local executou todos os casos. O teste regista os resultados por campo e a latência, sem impor um limiar de acerto. A comparação com o leitor remoto requer Firebase configurado e ligação à internet.
