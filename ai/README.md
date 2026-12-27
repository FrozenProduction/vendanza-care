# IA no VendanzaCare

A componente de inteligência artificial da aplicação combina leitura assistida na nuvem (opcional) com processamento local offline no telemóvel. Os scripts Python desta pasta gerem a conversão do dicionário de medicamentos, a avaliação do extrator e a produção dos vídeos educativos dos guias.

## Arquitetura híbrida na aplicação Android

A leitura de embalagens e guias de tratamento funciona em dois níveis, coordenados pelo [OcrReaderViewModel](../app/src/main/java/pt/upca/vendanzacare/ui/medication/detail/OcrReaderViewModel.kt):

1. Leitura assistida na nuvem ([FirebaseGeminiBoxReader](../app/src/main/java/pt/upca/vendanzacare/services/ocr/FirebaseGeminiBoxReader.kt)): quando o utilizador mantém a opção ligada nas Definições e há internet, a imagem da caixa ou etiqueta de farmácia é enviada através do Firebase AI Logic (`firebase-ai`, modelo `gemini-3.5-flash-lite`, temperatura `0`, limite de 12 segundos e esquema JSON fechado). O modelo devolve apenas texto visivelmente impresso (marca, princípio ativo, dosagem, forma, dose, horários sugeridos, duração em dias e nota), não inventa posologias e devolve vazio se uma etiqueta de farmácia ou sombra tapar o princípio ativo, sem tentar adivinhar a partir da marca comercial. O pós-processamento em Kotlin normaliza também marcas estilizadas totalmente em minúsculas (`MedicationRules.formatBrandCasing`). Não existe nenhuma chave de API guardada no código ou no APK.
2. Fallback automático offline ([MlKitBoxOcrReader](../app/src/main/java/pt/upca/vendanzacare/services/ocr/MlKitBoxOcrReader.kt) + [MedicationExtractor](../app/src/main/java/pt/upca/vendanzacare/domain/MedicationExtractor.kt)): se o telemóvel estiver sem rede, se a opção na nuvem estiver desligada ou se ocorrer erro ou timeout, a aplicação corre o modelo latino do ML Kit incluído no APK e aplica o extrator em Kotlin. O extrator normaliza acentos, identifica marcas e princípios ativos através de distância de Levenshtein (limiar `0,75`), reconhece medicamentos genéricos portugueses (rejeitando nomes isolados de laboratórios como Zentiva ou Generis através de `MedicationRules.sanitizeGenericBrand`), lê dosagens compostas (`mg`, `mcg`, `ml`, `UI`, `g`), formas farmacêuticas, horários impressos e duração do tratamento, ignorando expressões "em SOS" para nunca criar alarmes diários indevidos.

Os campos sugeridos nunca substituem o que o utilizador já escreveu manualmente quando uma nova leitura vem vazia, e a ficha só é gravada depois de revista no assistente de três passos.

### Verificação inteligente da lista de medicação

Quando existem dois ou mais medicamentos ativos na lista, o utilizador pode pedir uma verificação de compatibilidade e horários. O [CompatibilitySanitizer](../app/src/main/java/pt/upca/vendanzacare/domain/CompatibilitySanitizer.kt) remove todos os dados pessoais (nome, data de nascimento, e-mail, fotografias e notas livres) e envia ao [FirebaseCompatibilityChecker](../app/src/main/java/pt/upca/vendanzacare/services/ocr/FirebaseCompatibilityChecker.kt) apenas os princípios ativos, dosagens, formas e horários. Além de princípios ativos repetidos e cuidados de horário, a verificação na nuvem assinala interações bem estabelecidas de maior risco entre classes farmacológicas (como anticoagulantes orais em conjunto com ISRS ou AINE), mantendo uma linguagem não diagnóstica e o aviso obrigatório de confirmação com o médico ou o farmacêutico. Sem ligação ou com a leitura na nuvem desligada, a aplicação recorre localmente a `MedicationRules.findOverlaps`, que deteta duplicações pelo princípio ativo e pelo nome normalizado.

### Pesquisa de perguntas validadas

O [QuestionMatcher](../app/src/main/java/pt/upca/vendanzacare/domain/QuestionMatcher.kt) compara a pergunta escrita pelo utilizador com a base de perguntas validadas (em português e inglês) e só apresenta resposta quando existe uma correspondência única acima do limiar. Caso contrário, encaminha para o médico, farmacêutico ou SNS 24.

## Dicionário português de medicamentos

O ficheiro [medicamentos_pt.json](../app/src/main/assets/medicamentos_pt.json) reúne 76 marcas comerciais de referência usadas no protótipo para mapear marcas para princípios ativos (DCI). Para atualizar o dicionário a partir de uma exportação oficial do INFARMED (Infomed), o script [build_infomed_dict.py](build_infomed_dict.py) aceita ficheiros CSV UTF-8 ou XLSX:

```sh
python ai/build_infomed_dict.py exportacao.csv
python ai/build_infomed_dict.py exportacao.xlsx --brand-column Nome --substance-column DCI --output revisao.json
```

O conversor normaliza cabeçalhos, agrupa duplicados e descarta nomes ambíguos com composições diferentes. Antes de qualquer uso clínico com doentes, o mapeamento de marcas deve ser validado pela ULSBE.

## Avaliação reproduzível

### 1. Extrator offline (JVM + Python)

A partir da raiz do repositório (no Windows, substitua `./gradlew` por `.\gradlew.bat`):

```sh
./gradlew testDebugUnitTest
python -m unittest discover -s ai
python ai/eval_ocr.py --check-targets
```

O teste [MedicationExtractorTest.kt](../app/src/test/java/pt/upca/vendanzacare/MedicationExtractorTest.kt) corre o extrator sobre os 10 casos sintéticos de [data/sample_eval.json](data/sample_eval.json) e grava `app/build/reports/ocr/predictions.json`. O script [eval_ocr.py](eval_ocr.py) verifica todas as métricas e termina com erro se alguma meta falhar:

| Métrica | Meta | Resultado atual (10 casos) |
|---|---|---|
| Exact Match (4 campos base) | Registo por tipo | 100% (10/10) |
| Acerto do princípio ativo | >= 90% | 100% |
| Acerto da dosagem impressa | >= 85% | 100% |
| Taxa de falsos positivos | <= 3% | 0,0% |
| Taxa de valores errados | <= 3% | 0,0% |

### 2. Benchmark comparativo em dispositivo físico (15 casos)

O teste instrumentado [DualEngineAiBenchmarkTest.kt](../app/src/androidTest/java/pt/upca/vendanzacare/DualEngineAiBenchmarkTest.kt) avalia lado a lado o leitor na nuvem (`gemini-3.5-flash-lite`) e o leitor offline (ML Kit + `MedicationExtractor`) em 15 cenários realistas em português: 6 genéricos `MG` (incluindo associação `875 mg + 125 mg`), 5 marcas comerciais (incluindo dosagem em microgramas), 2 etiquetas de farmácia (`12/12h` 10 dias e `8/8h` 7 dias), 1 guia de tratamento (`em jejum`, 14 dias), 1 caso `em SOS` (abstenção de alarmes) e 1 imagem sem medicamento (abstenção total).

Num ensaio em dispositivo físico Android 15 (Xiaomi 12 Pro), ambos os motores obtiveram 100% de acerto nos 15 casos (0 erros de laboratório isolado como marca), com latência média de 1 409 ms na nuvem e 179 ms offline.

Para a produção de vídeos educativos dos guias, consulte [ai/videos/README.md](videos/README.md).
