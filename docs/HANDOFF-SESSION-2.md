# Handoff para a sessão 2 — VendanzaCare

Projeto 50+10 · ULSBE · Grupo 14 · 2026-12-03

## Alterações para os diagramas e o relatório

| Área | Alteração a representar |
|---|---|
| Contexto e classes | Acrescentar Firebase Auth e Firestore apenas na fronteira da conta. Auth recebe e-mail e palavra-passe. O único documento é `users/{uid}`, com `nomeUtilizador`, `dataNascimento` ISO, `email` e `createdAt` Timestamp. Nome e data permitem a dupla identificação na consulta |
| Sequência de autenticação | Definições → Conta → entrar ou registar → sessão por UID. Sem configuração, o convidado funciona logo. Uma sessão autenticada existente continua offline. O perfil incompleto pode ser corrigido na Conta |
| Mudança de pessoa | O UID identifica quatro ficheiros de preferências e uma pasta de fotografias. `local_guest` recebe os dados antigos sem proprietário. A troca recria a navegação, cancela alarmes e notificações anteriores e agenda os da pessoa ativa |
| Sequência de medicação | Câmara/galeria → rascunho privado → OCR local → campos editáveis → ouvir e rever → confirmar → gravação local. A dosagem impressa é independente da quantidade prescrita e das horas |
| IA | Desenhar ML Kit e o extrator dentro do telefone. O computador recebe uma exportação autorizada do INFARMED para atualizar o dicionário. O APK inclui uma semente manual de demonstração. O pipeline de avaliação usa as previsões do mesmo extrator Kotlin |
| Alarmes | Em API 31+, verificar permissão. Se o acesso faltar ou for revogado durante a chamada, agendar alarme aproximado. Arranque, atualização, mudança de hora/fuso e concessão da permissão rearmam o UID ativo |
| Perguntar | Pesquisa local por Jaccard ≥ 0,85, com um único resultado, qualificadores compatíveis e resposta validada pela ULSBE. O catálogo atual contém perguntas para a consulta. Enquanto aguardam validação, a pesquisa apresenta a mensagem de encaminhamento |
| Guias | `Modulo.video` é anulável. O primeiro guia tem metadados de demonstração. Reprodução de MP4 local com legendas gravadas. A geração editorial com edge-tts, Pillow e FFmpeg ocorre fora do APK. O guia de identificação já foi gerado com a voz real |
| Interface | Nove rotas, incluindo `conta` com estados de entrada, registo e perfil. Alvos de 56 dp, voz portuguesa local, escala até 200%, quatro separadores em duas linhas nos ecrãs estreitos e formulários adaptados. Medicação e perguntas são mostradas no aparelho ao profissional |

## Classes, operações e constantes

Prefixo dos pacotes Android e JVM: `pt.upca.vendanzacare`. Os pacotes novos são `dados.auth` e `ia`.

| Área | Símbolos relevantes para os diagramas |
|---|---|
| Conta | `Conta`, `AuthRepository`, `FirebaseAuthRepository`, `OfflineGuestAuthRepository`. API `obter`, `entrar`, `registar`, `guardarPerfil`, `sair`, estado `conta` e disponibilidade `permiteLogin`. Internos Firebase `basica`, `escreverPerfil`, `mensagem` |
| Disco | `EspacoLocal.preferencias`, `pastaFotos`, `migrar`, `migrarFotos`, `CONVIDADO = "local_guest"`, `MIGRACAO`. O adaptador `LocalFotos` usa a miniatura do UID ativo na interface. `ContactosStore.lerTelefone` lê a linha escolhida na agenda do sistema. Os construtores de `MedicacaoStore`, `RegistoTomas`, `ContactosStore`, `Preferencias` e `Fotos` recebem `userId`. `Fotos.rascunhos` e `confirmar` separam a captura temporária da imagem guardada |
| Leitura | `LeitorCaixaOcr.ler`, `CaixaTexto`, `LinhaOcr`, `CampoExtraido`, `Extracao`, `ExtratorMedicamento.extrair`, `LIMIAR_OCR = 0.75`. Internos `Alias`, `Acerto`, `vizinhas`, `unico`, `chave`, `distancia`. `Dicionario.Catalogo` e `Dicionario.carregar`. `Medicamento` ganha `principioAtivo`, `dosagem`, `forma` |
| Perguntas e guias | `Perguntar.procurar`, `LIMIAR = 0.85`, `SEM_RESPOSTA`, funções locais `tokens` e `qualificadores`. `Pergunta.validadaULSBE` e `resposta`. `VideoGuia(ficheiro, url, duracaoSegundos, legendas)` e `Modulo.video`; leitura de campos opcionais com a função local `campo` e resolução do vídeo em `Conteudo.ficheiroVideo` |
| Alarmes | `PoliticaAlarmes.aoEventoDeSistema`, `programar`, `proximo`; `Lembretes.ativo`, `armar`, `programar`, `pedidoAdiado`, `EXTRA_UID`. `reagendar(context, userId, medicamentos)`. Os três receivers verificam o evento ou a identidade antes de agir |
| Compose | `Ecra.Conta`, `EcraConta`, `dataIso`, `AppDaPessoa`, `ListaParaConsulta`, `VideoDoGuia`, `EcraMedicamento.guardarConfirmado` (função local), `rememberTomas(userId)`. `ESCALA_MAXIMA = 2.0f` em Tipo.kt e `ALVO = 56.dp` |
| Python | `build_infomed_dict.py`: `normalise`, `rows`, `build`, `main`, `ASSET`. `eval_ocr.py`: `normalise`, `evaluate`, `main`, `ROOT`, `FIELDS`. `generate_guide_video.py`: `font`, `wrap`, `slides`, `paint`, `run`, `duration`, `clock`, `captions`, `narrate`, `generate`, `main`. Voz `VOICE = "pt-PT-RaquelNeural"`, velocidade `RATE = "-15%"`, dimensões `WIDTH` e `HEIGHT`, paleta `INK`, `PAPER` e `BLUE` |
| Testes JVM novos | `ExtracaoTest` com `avaliarTranscricoesComOExtratorDaAplicacao`, `naoAssociaDosagemDeOutraColuna`, `perguntarExigeValidacaoERecusaEmpates` e `recusaIntervalosEMisturasIncompletas`. `PoliticaAlarmesTest` com `avancaParaAmanhaDepoisDaHora`, `eventosDoSistemaRearmamApenasOsEsperados`, `permissaoEFallback` e o auxiliar `executar` |
| Testes Android novos | `LeituraLocalTest.leImagensSinteticasDeCaixaEGuia`, `migracaoPreservaFotoEEntregaApenasAoConvidado` e `separaListasTomasContactosPerguntasEFotografias`. O contexto de ensaio redefine `getFilesDir` e `getSharedPreferences` |
| Testes Python novos | `DictionaryTests` cobre `test_ambiguous_names_excluded`, `test_csv_export_with_bom`, `test_invalid_export_preserves_original` e `test_xlsx_with_configurable_headers`. `EvaluationTests` tem `setUp`, `test_all_fields_and_case_ids_are_required`, `test_denominators` e `test_exact_match_includes_correct_abstention`. `VideoTests.test_mp4_and_caption_times_with_local_test_audio` usa o auxiliar `local_audio` |

## Verificação

| Verificação | Evidência |
|---|---|
| Android | `testDebugUnitTest` passou 30/30 testes JVM. `assembleDebug` e `assembleDebugAndroidTest` concluíram com sucesso. O build público usa `minSdk 24` e dispensa o JSON real do Firebase |
| Ensaios Android em modo de avião | 3/3 testes de instrumentação passaram. O ML Kit incluído reconheceu o princípio ativo e a dosagem em duas imagens sintéticas, uma caixa e uma guia. As outras provas verificaram o isolamento por UID e a migração de dados e fotografia antigos para o convidado |
| Regras Firestore | 16/16 verificações passaram no emulador local do projeto de demonstração. Incluem acesso do titular, recusa a terceiros e visitantes, lista de chaves exata e imutabilidade de createdAt |
| Interface a 200% | Emulador API 37. A preferência de convidado ficou guardada a 2.0. Os quatro rótulos ficaram inteiramente visíveis em duas linhas e o guia «Saber quem é» abriu com texto ampliado. Capturas em `app/app/build/reports/accessibility/`. A imagem do emulador não tinha voz portuguesa local |
| Python | 8 testes passaram, incluindo CSV com BOM, XLSX, campos em falta, denominadores e abstenções. O ensaio de vídeo usou áudio sintético local e verificou o MP4 H.264, SRT e WebVTT |
| Avaliação Kotlin → Python | Dez transcrições sintéticas, cinco de caixas e cinco de guias. Exact Match 10/10, princípio ativo 7/7, dosagem 6/6, campos vazios 16/40 (40%), falsos preenchimentos 0/16 e valores errados 0/40. Ambos os grupos passam as metas do ensaio sintético |
| Versões | Firebase BOM 34.1.0, Google Services 4.5.0 e ML Kit latino incluído 16.0.1. O BOM 35.1.0 foi ensaiado e substituído por incompatibilidade dos metadados com o compilador Kotlin do projeto |
| Privacidade | Verificações estáticas do domínio, da interface e das exclusões Git. Configuração real do Firebase e binários de vídeo excluídos. O perfil é o único documento Firestore escrito pela app |
| Firebase em direto | Xiaomi com Android 15 (API 35) e o projeto real configurado. O registo criou `users/{uid}` com apenas `createdAt`, `dataNascimento`, `email` e `nomeUtilizador`. As regras aceitaram a escrita e a sessão e o perfil mantiveram-se ao cortar a rede, sem falhas |
| edge-tts em direto | Windows, com `pt-PT-RaquelNeural` a −15%. O guia `identificacao` gerou `identificacao.mp4` com 71,0 s e 0,57 MB, mais o SRT e o VTT. `ffprobe` confirmou duração e dimensão |
| Correções de execução após o refactor | `android:name=".VendanzaApp"` no `AndroidManifest.xml`, `LocalLeitor provides leitor` reposto em `Navegacao.kt`, `Dispatchers.IO` em `AcessoDireto.kt` e a pasta temporária do gerador de vídeo resolvida para Windows |

A precisão com fotografias reais de caixas e guias, a revisão clínica dos conteúdos e os testes com utilizadores continuam pendentes de validação pela ULSBE. A publicação das regras no projeto Firebase e a revisão da pronúncia, das pausas, do contraste e das legendas do vídeo continuam a ser trabalho de fecho antes da distribuição.

## Ficheiros exatos

26 ficheiros criados e 39 modificados. Caminhos relativos à raiz de `vendanza-care`. Em cada linha, juntar o diretório ao nome do ficheiro.

### Criados

| Diretório | Ficheiros |
|---|---|
| `ai` | `build_infomed_dict.py`, `eval_ocr.py`, `test_ia.py`, `test_video.py` |
| `ai/data` | `sample_eval.json` |
| `ai/videos` | `README.md`, `generate_guide_video.py`, `requirements.txt` |
| `app/app` | `google-services.json.example` |
| `app/app/src/androidTest/java/pt/upca/vendanzacare` | `LeituraLocalTest.kt` |
| `app/app/src/main/assets` | `medicamentos_pt.json` |
| `app/app/src/main/java/pt/upca/vendanzacare/dados` | `EspacoLocal.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/dados/auth` | `AuthRepository.kt`, `FirebaseAuthRepository.kt`, `OfflineGuestAuthRepository.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/dominio` | `ExtratorMedicamento.kt`, `Perguntar.kt`, `PoliticaAlarmes.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/ia` | `LeitorCaixaOcr.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/ui/componentes` | `ListaParaConsulta.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/ui/ecras` | `EcraConta.kt`, `VideoDoGuia.kt` |
| `app/app/src/test/java/pt/upca/vendanzacare` | `ExtracaoTest.kt`, `PoliticaAlarmesTest.kt` |
| `docs` | `HANDOFF-SESSION-2.md`, `firestore.rules` |

### Modificados

| Diretório | Ficheiros |
|---|---|
| `.` | `.gitignore`, `README.md`, `architecture.md` |
| `ai` | `README.md` |
| `app` | `README.md` |
| `app/app` | `build.gradle.kts` |
| `app/app/src/main` | `AndroidManifest.xml` |
| `app/app/src/main/assets` | `conteudo.json` |
| `app/app/src/main/java/pt/upca/vendanzacare/dados` | `ContactosStore.kt`, `Conteudo.kt`, `Fotos.kt`, `MedicacaoStore.kt`, `Preferencias.kt`, `RegistoTomas.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/dominio` | `Dicionario.kt`, `Modelos.kt`, `Regras.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/lembretes` | `AlarmeReceiver.kt`, `ArranqueReceiver.kt`, `Lembretes.kt`, `TomaReceiver.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/ui` | `Leitor.kt`, `Navegacao.kt`, `Textos.kt`, `Tomas.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/ui/componentes` | `Comuns.kt`, `Foto.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/ui/ecras` | `EcraContactos.kt`, `EcraDefinicoes.kt`, `EcraInicio.kt`, `EcraMedicacao.kt`, `EcraMedicamento.kt`, `EcraModulo.kt`, `EcraModulos.kt`, `EcraPerguntas.kt` |
| `app/app/src/main/java/pt/upca/vendanzacare/ui/tema` | `Tema.kt`, `Tipo.kt` |
| `app/app/src/main/res/xml` | `caminhos_fotos.xml` |
| `app/gradle` | `libs.versions.toml` |
