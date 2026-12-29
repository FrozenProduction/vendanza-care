# Inteligência Artificial no VendanzaCare

A componente de Inteligência Artificial (IA) do VendanzaCare reúne a leitura híbrida de embalagens e guias de tratamento, o dicionário INFARMED de marcas portuguesas, a verificação de compatibilidade da medicação sem envio de dados pessoais, a correspondência local de perguntas validadas, os utilitários de avaliação técnica em `ai/` e o pipeline de vídeos educativos em [ai/videos/](videos/README.md).

## Arquitetura híbrida na aplicação Android

A leitura de embalagens e guias de tratamento funciona em dois níveis, coordenados por [OcrReaderViewModel](../app/src/main/java/pt/upca/vendanzacare/ui/medication/detail/OcrReaderViewModel.kt):

1. Leitura assistida na nuvem ([FirebaseGeminiBoxReader](../app/src/main/java/pt/upca/vendanzacare/services/ocr/FirebaseGeminiBoxReader.kt)): quando a opção está ativa nas Definições e existe ligação à internet, a imagem da caixa ou etiqueta de farmácia é enviada através do Firebase AI Logic (`firebase-ai`, modelo `gemini-3.5-flash-lite`, temperatura `0`, limite de 12 segundos e esquema JSON fechado). O modelo devolve apenas texto visivelmente impresso (marca, princípio ativo, dosagem, forma, dose, horários sugeridos, duração em dias e nota), nunca inventa posologias e aplica uma guarda de oclusão: se uma etiqueta de farmácia, dedo, sombra ou recorte tapar o princípio ativo, devolve esse campo vazio sem inferir a substância a partir da marca comercial. O pós-processamento em Kotlin rejeita nomes isolados de laboratórios genéricos (`MedicationRules.sanitizeGenericBrand`) e normaliza marcas impressas em minúsculas (`MedicationRules.formatBrandCasing`). Nenhuma chave de API fica guardada no código ou no APK.
2. Fallback automático offline ([MlKitBoxOcrReader](../app/src/main/java/pt/upca/vendanzacare/services/ocr/MlKitBoxOcrReader.kt) + [MedicationExtractor](../app/src/main/java/pt/upca/vendanzacare/domain/MedicationExtractor.kt)): sem ligação à rede, com a leitura na nuvem desligada ou perante erro ou timeout, a aplicação corre o reconhecedor latino do ML Kit incluído no APK e aplica o extrator em Kotlin. O extrator normaliza acentos, identifica marcas e princípios ativos com distância de Levenshtein (limiar `0,75`), reconhece genéricos portugueses (filtrando laboratórios isolados como Zentiva ou Generis com `MedicationRules.sanitizeGenericBrand`), lê dosagens simples ou compostas (`mg`, `mcg`, `ml`, `UI`, `g`), formas farmacêuticas, horários impressos e duração do tratamento, ignorando expressões `em SOS` para não criar alarmes diários indevidos.

Os campos lidos nunca substituem o que o utilizador já escreveu manualmente quando uma leitura nova devolve vazio, e a ficha só é gravada após revisão no assistente de três passos (`1. Foto`, `2. Dados` e `3. Horas`).

### Verificação de compatibilidade sem dados pessoais

Quando existem dois ou mais medicamentos ativos na lista, o utilizador pode iniciar uma verificação de compatibilidade e horários. O [CompatibilitySanitizer](../app/src/main/java/pt/upca/vendanzacare/domain/CompatibilitySanitizer.kt) remove todos os dados pessoais (nome, data de nascimento, e-mail, fotografias e notas livres) e envia ao [FirebaseCompatibilityChecker](../app/src/main/java/pt/upca/vendanzacare/services/ocr/FirebaseCompatibilityChecker.kt) apenas os princípios ativos (ou nomes dos medicamentos), dosagens, formas e horários.

Além de princípios ativos repetidos e cuidados de horário, a verificação na nuvem (`gemini-3.5-flash-lite`) assinala interações bem estabelecidas de alto risco entre classes farmacológicas, como anticoagulantes orais em conjunto com ISRS ou AINE. Cada nota mantém linguagem não diagnóstica e termina com um aviso declarativo para confirmar com o médico ou o farmacêutico, sem colocar perguntas abertas ao utilizador no diálogo informativo. Sem rede ou com a leitura na nuvem desligada, a aplicação recorre localmente a `MedicationRules.findOverlaps`, que compara princípios ativos e nomes normalizados.

### Correspondência local de perguntas validadas

O [QuestionMatcher](../app/src/main/java/pt/upca/vendanzacare/domain/QuestionMatcher.kt) compara a pergunta escrita pelo utilizador com a base local de perguntas validadas em português e inglês através de similaridade de Jaccard sobre palavras normalizadas (limiar `0,85`, mínimo de 2 palavras e validação estrita de qualificadores e números). Só apresenta resposta quando existe uma única correspondência validada pela ULSBE acima do limiar; caso contrário, encaminha para o médico, farmacêutico ou SNS 24.

## Dicionário português de medicamentos (INFARMED)

O ficheiro [medicamentos_pt.json](../app/src/main/assets/medicamentos_pt.json) reúne 76 marcas comerciais portuguesas usadas no protótipo para mapear marcas para princípios ativos (DCI). Para atualizar o dicionário a partir de uma exportação oficial do INFARMED (Infomed), o script [build_infomed_dict.py](build_infomed_dict.py) aceita ficheiros CSV UTF-8 ou XLSX:

```sh
python ai/build_infomed_dict.py exportacao.csv
python ai/build_infomed_dict.py exportacao.xlsx --brand-column Nome --substance-column DCI --output revisao.json
```

O conversor normaliza cabeçalhos, agrupa duplicados e descarta nomes ambíguos associados a composições diferentes. Antes de qualquer utilização clínica com doentes, o mapeamento de marcas tem de ser validado pela ULSBE.

## Avaliação reproduzível

### 1. Extrator offline (JVM + Python)

A partir da raiz do repositório (no Windows PowerShell, use `.\gradlew.bat` em vez de `./gradlew`):

```sh
./gradlew testDebugUnitTest
python -m unittest discover -s ai
python ai/eval_ocr.py --check-targets
```

O conjunto de testes Python em `ai/` executa 8 testes distribuídos por [test_ia.py](test_ia.py) (validação das métricas do avaliador OCR e conversão CSV/XLSX do dicionário INFARMED) e [test_video.py](test_video.py) (codificação MP4 e coerência temporal de legendas WebVTT/SRT).

Do lado Android, [MedicationExtractorTest.kt](../app/src/test/java/pt/upca/vendanzacare/MedicationExtractorTest.kt) corre o extrator sobre os 10 casos sintéticos de [data/sample_eval.json](data/sample_eval.json) e grava `app/build/reports/ocr/predictions.json`. O script [eval_ocr.py](eval_ocr.py) verifica todas as metas globais e por tipo (`caixa` e `guia`) e termina com código de erro se alguma meta falhar:

| Métrica | Meta | Resultado atual (10 casos) |
|---|---|---|
| Exact Match (4 campos base) | Registo por tipo | 100% (10/10) |
| Acerto do princípio ativo | >= 90% | 100% |
| Acerto da dosagem impressa | >= 85% | 100% |
| Taxa de falsos positivos | <= 3% | 0,0% |
| Taxa de valores errados | <= 3% | 0,0% |

### 2. Benchmark comparativo em dispositivo físico (15 casos)

O teste instrumentado [DualEngineAiBenchmarkTest.kt](../app/src/androidTest/java/pt/upca/vendanzacare/DualEngineAiBenchmarkTest.kt) compara lado a lado o leitor na nuvem (`gemini-3.5-flash-lite`) e o leitor offline (ML Kit + `MedicationExtractor`) em 15 cenários sintéticos realistas em português:

- 6 genéricos `MG` (incluindo a associação `875 mg + 125 mg`);
- 4 marcas comerciais sem etiqueta (incluindo dosagem em `50 microgramas` / `50 mcg`);
- 2 marcas comerciais com etiqueta de farmácia (`12/12h` durante 10 dias e `8 em 8 horas` durante 7 dias);
- 1 guia de tratamento (`em jejum`, 14 dias);
- 1 caso `em SOS` (abstenção de alarmes);
- 1 imagem sem medicamento (abstenção total).

Num ensaio em dispositivo físico com Android 15, ambos os motores obtiveram 100% de acerto nos 15 casos (0 erros de laboratório isolado como marca), com latência média de 1 409 ms na nuvem e 179 ms offline.

Para o pipeline de produção dos vídeos educativos dos guias, consulte [ai/videos/README.md](videos/README.md).
