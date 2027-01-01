# Critérios de revisão editorial e IA — Guias, perguntas e leitura de embalagens

Guião de revisão dos conteúdos educativos bilingues e das salvaguardas de IA para a versão congelada `ab8ba27`, preparado como referência para a apresentação à ULSBE.

## Critérios de verificação

| ID | Área | Aspeto a verificar | Critério de aceitação | Referência |
|---|---|---|---|---|
| ED-01 | Linguagem PT-PT e EN | Rever os 12 guias (52 secções) em português europeu e inglês. | Frases curtas e diretas, sem jargão clínico desnecessário, sem diagnósticos nem substituição clínica. | [conteudo.json](../app/src/main/assets/conteudo.json), [conteudo_en.json](../app/src/main/assets/conteudo_en.json) |
| ED-02 | Listas de verificação *offline* | Conferir os itens e a reposição nos guias `cirurgia` (6 itens) e `quedas` (6 itens). | O progresso guarda-se localmente por utilizador sem internet e permite reposição completa. | [GuideChecklistCard.kt](../app/src/main/java/pt/upca/vendanzacare/ui/guides/detail/GuideChecklistCard.kt) |
| ED-03 | Questionários *offline* | Conferir as perguntas e explicações em `erros` (4 perguntas) e `prevencao` (5 perguntas). | Cada resposta apresenta explicação imediata sem rede e permite repetir o questionário. | [GuideQuizCard.kt](../app/src/main/java/pt/upca/vendanzacare/ui/guides/detail/GuideQuizCard.kt), [GuideQuizRules.kt](../app/src/main/java/pt/upca/vendanzacare/domain/GuideQuizRules.kt) |
| ED-04 | Perguntas e ditado opcional | Verificar as 17 perguntas (4 temas), a partilha da lista e o botão de ditado. | A partilha exporta as perguntas escolhidas; o ditado usa `RecognizerIntent` sem pedir permissão `RECORD_AUDIO`. | [perguntas.json](../app/src/main/assets/perguntas.json), [QuestionsView.kt](../app/src/main/java/pt/upca/vendanzacare/ui/questions/QuestionsView.kt) |
| ED-05 | Pesquisa sem respostas validadas | Pesquisar uma dúvida clínica em **Perguntas** sem respostas aprovadas pela ULSBE. | O `QuestionMatcher` abstém-se e encaminha para o médico, farmacêutico ou SNS 24. | [QuestionMatcher.kt](../app/src/main/java/pt/upca/vendanzacare/domain/QuestionMatcher.kt) |
| ED-06 | Abstenção e revisão no OCR | Conferir comportamento em texto ilegível, frações não suportadas (`1/4`), negações e `S.O.S.`. | Campos ambíguos ficam vazios e o Passo 2 exige sempre confirmação humana antes de guardar. | [MedicationExtractor.kt](../app/src/main/java/pt/upca/vendanzacare/domain/MedicationExtractor.kt), [eval_ocr.py](../ai/eval_ocr.py) |
| ED-07 | Aviso de compatibilidade e âmbito | Conferir o aviso clínico fixo e o enquadramento do dicionário (76 associações). | O aviso fixo surge sempre no diálogo; os testes sintéticos são distinguidos de caixas físicas reais e receitas manuscritas ficam excluídas. | [CompatibilityDialog.kt](../app/src/main/java/pt/upca/vendanzacare/ui/medication/CompatibilityDialog.kt), [medicamentos_pt.json](../app/src/main/assets/medicamentos_pt.json) |

## Testes automáticos associados

- Conteúdos, legendas WebVTT e questionários: [ContentAssetsTest.kt](../app/src/test/java/pt/upca/vendanzacare/ContentAssetsTest.kt) e [GuideQuizRulesTest.kt](../app/src/test/java/pt/upca/vendanzacare/GuideQuizRulesTest.kt).
- Regras de extração e sanitização de compatibilidade: [MedicationExtractorTest.kt](../app/src/test/java/pt/upca/vendanzacare/MedicationExtractorTest.kt) e [CompatibilitySanitizerTest.kt](../app/src/test/java/pt/upca/vendanzacare/CompatibilitySanitizerTest.kt).
