# IA no dispositivo

O código Android divide-se entre o [leitor do ML Kit](../app/app/src/main/java/pt/upca/vendanzacare/services/ocr/MlKitBoxOcrReader.kt),
o [extrator em Kotlin](../app/app/src/main/java/pt/upca/vendanzacare/domain/MedicationExtractor.kt) e o
[ViewModel de leitura](../app/app/src/main/java/pt/upca/vendanzacare/ui/medication/detail/OcrReaderViewModel.kt).
Os programas Python desta pasta preparam o dicionário, avaliam os resultados e geram vídeos dos guias.

A fotografia de uma caixa ou de uma linha da guia de tratamento da receita eletrónica entra por câmara ou galeria. A aplicação guarda uma cópia privada por utilizador. O modelo latino incluído no APK devolve blocos e linhas com coordenadas e confiança. `MlKitBoxOcrReader.read` conserva o retângulo e usa a menor confiança entre as palavras da linha. O reconhecimento funciona desde a primeira utilização sem descarregar o modelo. [ML Kit Text Recognition v2](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)

`MedicationExtractor.extract` normaliza acentos e maiúsculas, junta os tokens de marcas compostas e compara o texto com marcas e substâncias do dicionário. A distância de Levenshtein admite até dois erros em palavras suficientemente longas. O menor valor entre confiança visual e semelhança lexical, numa escala de 0 a 1, determina a aceitação do nome. O limiar configurável começa em **0,75**. O valor é um indicador de seleção, sem calibração probabilística.

A dosagem impressa admite mg, ml, mcg, g e UI. As unidades e as formas têm de aparecer no texto. O extrator aceita a linha identificada e, em condições restritas, a linha imediatamente seguinte. Identidades concorrentes, concentrações compostas ou instruções de administração levam à abstenção. Os campos **dosagem impressa** e **toma indicada pela pessoa** são distintos. A pessoa ouve, corrige e confirma antes da gravação da ficha. As horas e a quantidade a tomar são introduzidas manualmente. A transcrição integral fica em memória.

## Privacidade e funcionamento sem rede

O modelo incluído evita enviar fotografias de receitas, texto ou resultados para uma API de visão e elimina o custo por leitura. Isto reduz a exposição de dados pessoais no contexto do RGPD e permite usar a aplicação com ligação instável. O SDK pode enviar métricas técnicas de utilização e desempenho. A única coleção Firestore da aplicação é o perfil da conta, com os quatro campos `nomeUtilizador`, `dataNascimento`, `email` e `createdAt`; nenhum resultado de OCR é escrito nessa coleção. O módulo de produção de vídeos usa exclusivamente texto educativo. [Privacidade do ML Kit](https://developers.google.com/ml-kit/terms) · [Produção de vídeos](videos/README.md)

## Dicionário português

A fonte de referência para atualização é o **INFARMED — Infomed**. A semente incluída em `app/app/src/main/assets/medicamentos_pt.json` deriva da tabela manual do protótipo. A sua proveniência é distinta de uma exportação oficial. As marcas e as variantes comerciais exigem revisão pela ULSBE. A consulta pública não atribui por si só licença para redistribuir a base. O INFARMED disponibiliza um processo de cedência. [Pesquisa de medicamentos](https://www.infarmed.pt/web/infarmed/servicos-on-line/pesquisa-do-medicamento) · [Cedência da base de dados](https://www.infarmed.pt/web/infarmed/profissionais-de-saude/prescricao-e-dispensa/cedencia-de-base-de-dados-de-medicamentos)

1. Obter uma exportação autorizada, registar a data, versão e condições de utilização e confirmar a permissão de distribuir o derivado. Guardar a exportação fora do repositório público.
2. Usar CSV UTF-8 ou a folha ativa de um XLSX. Cada linha contém o nome do medicamento e a lista completa das substâncias, separadas por `+` ou `;`. Adaptar os nomes das colunas com `--brand-column` e `--substance-column`. Para XLSX instalar `openpyxl`.
3. O conversor normaliza cabeçalhos, consolida duplicados e exclui marcas com composições divergentes. Rever a diferença do JSON, executar os testes e documentar a revisão da ULSBE antes da distribuição.

```sh
python ai/build_infomed_dict.py exportacao.csv
python ai/build_infomed_dict.py exportacao.xlsx --brand-column Nome --substance-column DCI --output revisao.json
```

## Avaliação reproduzível

Para executar os oito testes, instale `openpyxl`, as [dependências de vídeo](videos/requirements.txt),
o FFmpeg com libx264 e o ffprobe. O ensaio de vídeo usa áudio de teste gerado localmente.
No Windows, substitua `./gradlew` por `.\gradlew.bat`.

A partir da raiz, execute o [teste do extrator Kotlin](../app/app/src/test/java/pt/upca/vendanzacare/MedicationExtractorTest.kt). O teste lê o dicionário empacotado e escreve uma previsão por ID em `app/app/build/reports/ocr/predictions.json`. O [avaliador Python](eval_ocr.py) compara este ficheiro com os [rótulos de referência](data/sample_eval.json). As dez transcrições sintéticas incluem caixas, guias, ruído, baixa confiança, instruções e documentos com duas linhas de medicamentos.

```sh
cd app
./gradlew testDebugUnitTest
cd ..
python -m unittest discover -s ai
python ai/eval_ocr.py --check-targets
```

| Medida | Denominador | Meta |
|---|---|---|
| Exact Match | Documentos com os quatro campos iguais ao rótulo / documentos | Comunicar por tipo de documento |
| Acerto do princípio ativo | Valores corretos / princípios rotulados não vazios | ≥ 90% |
| Acerto da dosagem impressa | Valores corretos / dosagens rotuladas não vazias | ≥ 85% |
| Taxa de campos vazios | Previsões vazias / total de campos | Comunicar junto dos erros |
| Taxa de falsos positivos | Campos preenchidos quando deviam ficar vazios / campos rotulados vazios | ≤ 3% |
| Taxa de valores errados | Todos os preenchimentos incorretos / total de campos | ≤ 3% |

Uma abstenção perante um valor conhecido conta como falha de acerto. O programa apresenta as contagens de erros, os denominadores, as métricas globais e os resultados por tipo de documento. Com `--check-targets`, um incumprimento em qualquer grupo termina com código 1.

Para avaliar o percurso completo, recolher localmente previsões do leitor Android em fotografias autorizadas e desidentificadas de caixas **e guias reais**. Usar os mesmos quatro campos por ID e executar `python ai/eval_ocr.py --truth rotulos.json --predictions leituras.json --check-targets` a partir da raiz. Manter os dados reais fora do Git. A calibração do limiar e o ensaio final devem usar conjuntos distintos. As transcrições sintéticas verificam a extração de campos e não medem a qualidade ótica da câmara, a precisão clínica ou o desempenho em receita manuscrita.
