# Arquitetura VendanzaCare

Projeto 50+10 · ULS Barcelos/Esposende · Grupo 14 · EST/UPCA

## 1. Âmbito

O protótipo Android corresponde às entregas de PDM e IA. Integra doze guias, perguntas para a consulta, contactos, medicação com fotografia privada, avisos de sobreposição e lembretes. Os requisitos de 2026-10-26 e o feedback da Sprint 1 sustentam as decisões abaixo. Os textos educativos aguardam validação pela ULSBE.

## 2. Identidade e privacidade

A pessoa pode usar a aplicação como convidado desde a primeira abertura. O primeiro acesso por e-mail e o registo exigem internet. O Firebase Auth mantém uma sessão já iniciada quando a ligação se perde. A perda de rede conserva o mesmo UID.

| Destino | Dados | Motivo |
|---|---|---|
| Firebase Authentication | E-mail e palavra-passe entregues ao SDK durante a autenticação | Autenticar e obter o UID. A aplicação não guarda a palavra-passe |
| Firestore, documento `users/{uid}` | `nomeUtilizador`, `dataNascimento` ISO, `email`, `createdAt` Timestamp do servidor | Apresentar dois identificadores da pessoa na lista mostrada ao profissional. A dupla identificação responde ao feedback §2 |
| Armazenamento privado por UID | Medicamentos, dosagem e forma, fotografias, notas, horários, tomas, contactos, perguntas escolhidas, idioma, escala | Consultar no próprio telemóvel. O convidado tem o identificador reservado `local_guest` |

As regras permitem obter o próprio documento, validam o conjunto exato de campos, o tipo, o e-mail do token e a imutabilidade de `createdAt`. As coleções clínicas e a listagem de perfis não têm permissões. A cache persistente do Firestore só contém perfis. A cópia de segurança e a transferência de dados da aplicação estão desativadas. A aplicação mostra a lista ao profissional no ecrã, com leitura em voz alta.

## 3. Contexto do sistema

```text
Utente → Compose → ui/vm (StateFlow) → dominio (regras e interfaces) → dados → Room + preferências por UID
Utente → Compose → ui/vm SessaoViewModel → dados/auth → Firebase Auth e users/{uid}
Câmara/galeria → Fotos → ML Kit incluído → ExtratorMedicamento → revisão → confirmação → Room
Android → ArranqueReceiver → AlarmManager → AlarmeReceiver → notificação → TomaReceiver → Room
INFARMED → exportação autorizada → conversor Python → dicionário distribuído no APK
Guias educativos → produção editorial no computador → MP4 e legendas → reprodução local
```

O 112, o SNS 24 e os contactos abrem o marcador do sistema. O utilizador decide iniciar a chamada. Backoffice, PWA, iOS e indicadores populacionais continuam fora desta entrega.

## 4. Camadas e dependências

| Pacote ou pasta | Responsabilidade |
|---|---|
| `dominio/` | Kotlin/JVM puro, sem Android, androidx, Firebase, Room ou Hilt. Modelos, regras, `Calendario`, política de alarmes, pesquisa por tokens, extração de campos, `ResultWrapper` e `EstadoUi`. As interfaces de repositório (`MedicamentoRepositorio`, `TomaRepositorio`, `ContactoRepositorio`, `PreferenciasRepositorio`, `ConteudoRepositorio`) vivem em `dominio/repositorios/` |
| `dados/` | Implementações das origens de dados. `dados/bd/` tem entidades, DAO, `VendanzaDatabase` e migração (`ArranqueDados`, encapsulada nos repositórios Room); `dados/repositorios/` liga Room, SharedPreferences e Assets (`AssetsConteudoRepositorio`) às interfaces do domínio |
| `dados/auth/` | `AuthRepository`, implementações Firebase e convidado, perfil e sessão observável |
| `ia/` Android | Reconhecimento latino ML Kit v2 sobre uma fotografia local. Entrega linhas com texto, confiança e retângulo |
| `AppModule.kt` | Módulo único Dagger Hilt (`@Module @InstallIn(SingletonComponent::class)`): base de dados e DAOs, todos os repositórios, `AuthRepository` e o leitor OCR com o dicionário |
| `ui/vm/` | ViewModels `@HiltViewModel` (`SessaoViewModel`, `ContaViewModel`, `MedicacaoViewModel`, `ContactosViewModel`, `GuiasViewModel`, `LeitorViewModel`) com `StateFlow` + `ResultWrapper` / `EstadoUi`. Nenhum ecrã lê dados ou chama `AuthRepository` diretamente |
| `lembretes/` | AlarmManager, identidade dos pedidos e notificações, receção de eventos do sistema |
| `ui/` | Compose, navegação, TTS local, apresentação dos dados e confirmação explícita. Recolhe o estado com `collectAsStateWithLifecycle` |
| `ai/` | Conversão INFOMED, avaliação de previsões e produção audiovisual dos guias |

A dependência aponta sempre para dentro: `ui/` conhece `ui/vm/` e `dominio/`; `dados/` implementa `dominio/`; `dominio/` não conhece ninguém. O grafo de injeção nasce em `VendanzaApp` (`@HiltAndroidApp`); `MainActivity` é `@AndroidEntryPoint`. Apenas as implementações de autenticação e de base de dados conhecem os SDK respetivos. O domínio compila e é testado sem Android.

## 5. Persistência, migração e mudança de pessoa

A medicação, as tomas e os contactos vivem na base Room `vendanzacare.db` (versão 1), em três tabelas. Cada entidade tem `userId` na chave primária e cada consulta filtra por `userId`, pelo que o convidado e uma conta no mesmo aparelho nunca partilham linhas. Todas as operações são `suspend` ou devolvem `Flow`, executadas fora da linha principal. A tabela de tomas conserva 14 dias.

Os quatro ficheiros de preferências recebem o sufixo do UID e guardam apenas escala de texto, idioma, perguntas escolhidas e o nome do convidado. As imagens ficam em `files/fotos/<uid>/`.

`MigracaoBd.migrar` copia o JSON anterior para Room uma vez por pessoa, grava primeiro e só depois limpa as chaves antigas, e marca a conclusão para não repetir. `ArranqueDados` garante que a migração terminou antes da primeira leitura de qualquer ecrã. `EspacoLocal.migrar` continua a atribuir registos sem proprietário ao convidado e a copiar fotografias, confirmando cada escrita antes de limpar a origem.

A raiz de navegação é recriada por UID para eliminar formulários, seleção e estado da pessoa anterior. O registo de alarmes conserva os identificadores a cancelar, incluindo adiamentos. Os receivers conferem o UID e a existência do medicamento/hora antes de mostrar ou marcar uma toma; como `onReceive` não pode esperar por uma corrotina, leem a base de forma bloqueante através de `AcessoDireto`, com `runBlocking(Dispatchers.IO)` sobre uma tabela com poucas linhas.

## 6. Navegação e acessibilidade

| Rota | Percurso |
|---|---|
| `inicio` | Próxima toma, registos do dia, contactos, perguntas e guias |
| `guias` → `modulo/{id}` | Guia por secções, leitura e vídeo local opcional |
| `medicacao` → `medicamento/{id}` | Lista da pessoa e avisos. `novo` abre uma ficha vazia. A fotografia preenche apenas um rascunho |
| `perguntas` | Seleção para mostrar na consulta e pesquisa local |
| `contactos` | Números nacionais e agenda da pessoa |
| `definicoes` → `conta` | Escala, idioma, entrar, registar, completar o perfil e terminar sessão |

## 7. Conteúdo e vídeo

Os JSON anteriores continuam legíveis. Uma pergunta só participa na pesquisa livre quando `validadaULSBE` é verdadeira e contém uma `resposta` editorial. Um resultado devolve esse texto integral. As perguntas para levar à consulta continuam selecionáveis sem resposta. Jaccard compara conjuntos de palavras normalizadas com um limiar de 0,85 e exige um único candidato. Sem correspondência, o ecrã diz «Não tenho essa informação. Fale com o seu médico ou ligue para o SNS 24.»

`Modulo.video` é opcional. O objeto contém `ficheiro`, `url`, `duracaoSegundos` e `legendas`. O controlo local procura um MP4 com legendas gravadas na pasta de guias da instalação. O URL é metadado editorial. O pipeline em `ai/videos/` gera H.264, SRT e VTT fora do APK, a partir de texto público, com a voz `pt-PT-RaquelNeural` do edge-tts a −15% e o texto desenhado com a fonte Atkinson sobre 960 × 540.

## 8. OCR e confirmação

O modelo latino vem no APK. A normalização do texto, o reconhecimento de marcas e princípios ativos e a identificação de uma dosagem e forma impressas decorrem no aparelho. O limiar inicial é 0,75. A ficha apresenta valores vazios quando faltam indícios ou há mais de um medicamento. A dosagem impressa, por exemplo em mg, tem um campo próprio. A quantidade a tomar e as horas só podem ser introduzidas pela pessoa. O repositório só recebe a ficha após «Confirmar e guardar». A metodologia e as metas de avaliação estão no [módulo IA](ai/README.md).

## 9. Contrato de acessibilidade

Kotlin e Jetpack Compose, Android 7 (API 24) ou superior. A versão mínima mantém suporte aos aparelhos antigos descritos pela ULSBE. Os alvos da aplicação têm pelo menos 56 dp. A fonte Atkinson segue a escala do sistema e permite selecionar 1,0 / 1,3 / 1,6 / 2,0 nas definições. Com texto grande, os cartões passam a uma coluna e os quatro separadores distribuem-se por duas linhas em ecrãs estreitos. «Ouvir» usa uma voz portuguesa instalada no dispositivo. O texto clínico e a palavra-passe nunca são enviados a um serviço de voz.

## 10. Lembretes

Cada par medicamento/hora tem um alarme diário do UID ativo. A aplicação rearma a lista ao abrir e após alterações. Ao disparar, um alarme diário arma apenas a ocorrência seguinte desse medicamento. A política usa `setExactAndAllowWhileIdle` quando disponível. Na API 31+ consulta `canScheduleExactAlarms()` e recorre a `setAndAllowWhileIdle` se o acesso for recusado ou revogado durante a chamada. Um alarme aproximado pode chegar depois da hora indicada.

`ArranqueReceiver` trata arranque, atualização da aplicação, mudança de hora/fuso e concessão de acesso a alarmes exatos. «Daqui a 10 min» mantém o dia original para uma toma que atravessa a meia-noite. O Android 13+ pede permissão para mostrar notificações.

## 11. Decisões

| # | Decisão | Razão | Alternativa rejeitada |
|---|---|---|---|
| D1 | Só a app Android é construída agora | A PDM avalia a app; backoffice, PWA e painel de indicadores são um segundo produto, com servidor, art. 28.º do RGPD e alojamento na UE | Um backend fino "para depois": peso morto e uma superfície de ataque sem dono |
| D2 | Conta opcional e isolamento por UID | O nome e a data de nascimento permitem confirmar a identidade na consulta. Só o perfil usa Firestore. A utilização clínica continua disponível offline e em modo convidado | Sincronização de medicação, tomas, contactos, fotografias ou perguntas |
| D3 | Conteúdo num JSON empacotado, lido com `org.json` | Zero dependências, um ficheiro para editar, e um backoffice pode gerar a mesma estrutura | Room com base de dados semeada (mais pesado para dados imutáveis), configuração remota (rede) |
| D4 | `SharedPreferences` só para preferências de interface | Escala, idioma, perguntas e nome do convidado são valores soltos, sem consultas nem relações | Room para preferências: um esquema para quatro valores |
| D4a | Room para medicação, tomas e contactos | As três tabelas têm consultas por pessoa, observação por `Flow` e uma migração com ordem e repetição seguras. `userId` na chave primária torna o isolamento uma regra do SQL, não uma convenção do código | Manter JSON em `SharedPreferences`: sem consultas, sem observação e uma migração manual por cada campo novo |
| D4b | Dagger Hilt para injeção, com KSP | ViewModels, repositórios e a base de dados são construídos num grafo único e testável. O código de injeção é gerado em compilação, sem reflexão em tempo de execução | Service locator manual: ordem de inicialização implícita e mais difícil de substituir em teste |
| D5 | `android.speech.tts.TextToSpeech` para o áudio | No dispositivo, offline, gratuito, com voz portuguesa local quando instalada | Ficheiros de áudio gravados, que a ULSBE ainda não forneceu; uma chamada a um serviço de voz na nuvem quebra a D2 |
| D6 | Pacote `pt.upca.vendanzacare` | O código é entregue à ULSBE; `example` num `applicationId` entregue está mal, e `upca` acompanha a mudança de nome da instituição em 2026 | `pt.ipca.vendanzacare` (nome antigo), `upca.example.*` (convenção de exercício de aula) |
| D7 | Conjunto de ícones próprio, sem biblioteca | Cerca de 35 ícones desenhados na mesma grelha de 24 dp com o mesmo traço de 2 dp, como `ImageVector`. Cada um representa o seu assunto e custam poucos KB de código. Substituiu o `material-icons-core`, cujos 49 glifos obrigavam a substituições erradas ("Falar" era um envelope, "Evitar infeções" uma seta circular) | `material-icons-extended`: cerca de 1 MB, e os glifos cheios da Material continuam a parecer um modelo |
| D8 | Um só módulo, `:app` | Um produto, um build | Módulos `:core` e `:feature`: cerimónia sem segundo consumidor |
| D9 | Material 3 com cor dinâmica desligada | As cores da marca têm significado (azul é informação, turquesa é cuidado); uma paleta tirada do papel de parede estragaria o contraste da faixa do 112 | Cor dinâmica ligada |
| D10 | Só tema claro | O contraste foi medido numa paleta. Uma paleta escura que ninguém testou é pior do que não ter tema escuro, e o conteúdo médico lê-se em corredores de hospital com muita luz | Um esquema escuro gerado automaticamente; só com uma paleta medida |
| D11 | Uma só arte, o ícone claro | Decisão do grupo (26/10/2026): sem variante azul-escura, sem glifo turquesa. O cabeçalho e o ícone mostram o mesmo ficheiro, por isso a app não se afasta da identidade | Guardar um glifo para o cabeçalho: dois logótipos na mesma app é o que faz parecer inconsistente |
| D12 | Atkinson Hyperlegible Next na interface | Escolhida pelo grupo. Foi desenhada pelo Braille Institute para baixa visão: `1`, `l` e `I` e `0` e `O` têm formas distintas, o que importa num ecrã de doses ("1 comprimido", "100 mg"). Quatro pesos estáticos, 46 KB cada, porque os eixos variáveis são ignorados abaixo da API 26 | Nunito em todo o lado (quente, mas `l`, `I` e `1` quase iguais); Figtree (bonita, mesmo problema); Lexend (larga, custa uma linha por parágrafo a 1,6×) |
| D13 | "Ajuda" passou a "Definições", e os contactos de urgência não foram atrás | O nome e a data de nascimento fazem a lista dizer a quem pertence, e tamanho de texto e idioma são definições. O 112 e o SNS 24 ficam no Início, a um toque de onde a pessoa aterra | Manter Ajuda como quinto separador: cinco separadores a 1,6× não cabem |
| D14 | O idioma muda a interface, não o conteúdo | Os 12 guias são texto de saúde de protótipo em português europeu, a aguardar validação pela ULSBE; inventar uma versão inglesa é um documento clínico novo, não uma tradução. Quem fala inglês navega a app e recebe o conteúdo quando a ULSBE assinar uma tradução | Traduzir tudo já: ninguém consegue validar 1 250 palavras de conselhos de saúde numa segunda língua antes da defesa |
| D15 | Linguagem visual editorial com superfícies agrupadas (revisões de novembro e dezembro de 2026) | Fundo areia com folhas agrupadas (`FolhaAgrupada`) e divisórias finas, raios contidos (8–18 dp) e uma silhueta própria por separador: painel diário com gradiente da próxima toma e faixa 112 destacada a vermelho no Início; cabeçalho azul-noite (`#0B1A2B`) e quatro tons semânticos com barra lateral de cor e ícones quadrados arredondados (`IconeEmQuadrado`) em Guias e no guia aberto (leitura contínua em folha branca); cabeçalho clínico branco e barra lateral de estado em Medicação; listas agrupadas em Definições. As horas tocam-se em vez de se escreverem (Manhã 08:00, Almoço 13:00, Jantar 20:00, Deitar 22:00, mais um relógio para o resto). O aviso de sobreposição surge em destaque âmbar com barra lateral no próprio medicamento. "Ouvir" passa a "Parar" enquanto lê e adapta o contraste sobre cabeçalhos escuros | Repetir cartões brancos flutuantes idênticos em todos os ecrãs (perda de hierarquia e âncoras de cor) ou manter o campo de hora em texto livre (aceitava cinco grafias e gerava erros difíceis de corrigir) |
| D16 | Câmara do sistema, cópia privada e OCR local | A caixa ou a linha da guia de tratamento pode preencher uma ficha que a pessoa confirma. O modelo latino acompanha a instalação | Reconhecimento remoto ou criação automática de horários |
| D17 | Do pacote de marca entram quatro ficheiros derivados, o pacote não | A regra do próprio pacote mantém-no fora do repositório público. A app leva o logótipo horizontal (reconstruído com transparência a partir dos originais), o vertical (sobre cartão branco, onde o fundo branco não se vê) e o símbolo de uma cor na notificação, em cinco densidades. O nome passou a ser imagem, por isso o Nunito deixou de ir dentro da app (menos 120 KB) | Recompôr "VendanzaCare" em texto: afasta-se do logótipo (era todo azul, e a marca tem "Care" em turquesa) |
| D18 | Uma família de botões com base saliente | `BaseBotao` serve quatro tipos: principal, secundário, contorno e grande. O principal assenta numa base 3 dp mais escura e desce até ela quando é premido; tudo encolhe 3% sob o dedo; desativado mantém 5,7:1 em vez dos 38% de opacidade da Material; os botões que abrem um ecrã terminam em ›; as ações destrutivas são contornos vermelhos. Os botões planos são os que os utilizadores mais velhos menos reconhecem como tocáveis | Os botões por omissão da Material: corretos, mas planos, e o rótulo desativado falha o contraste |
| D19 | "Aprender" passou a "Guias" e "médico" a "profissionais de saúde" | Feedback da apresentação. "Aprender" dizia o que a pessoa faz, não o que ali está; o separador é Guias e o ecrã Guias de saúde. "Médico" deixava de fora o enfermeiro e o farmacêutico, que respondem a maior parte destas perguntas | "Saúde" (vago ao lado de "Medicação"), "Conselhos" (não cabe em quatro separadores a 1,15×) |
| D20 | Contactos de urgência: os nacionais fixos, os locais acrescentados pela pessoa | Pedido na apresentação ("bombeiros, etc."). O 112 já chega aos bombeiros, ao INEM e à polícia; o SNS 24 e o Centro de Informação Antivenenos (800 250 250, a chamada depois de tomar demasiado de um medicamento) são nacionais. A linha dos bombeiros muda de terra para terra, por isso a app não inventa um número: a pessoa acrescenta-o, escrito ou escolhido nos contactos do telemóvel, sem permissão de leitura da agenda | Uma lista de números locais dentro da app: precisa de uma fonte que a ULSBE garanta e de alguém que a mantenha atualizada |
| D21 | A app só regista uma toma quando a pessoa o diz | O visto significa que alguém tocou em "Já tomei", na notificação, no cartão do Início ou na lista, e tocar outra vez desmarca. Um conjunto de chaves por dia, 14 dias guardados, nunca partilhado. É uma ajuda de memória, não um registo de adesão | Histórico e gráficos de adesão: um registo clínico com outro nome, fora do âmbito da v1 |

## 12. Validação e trabalho pendente

A conta Firebase foi ensaiada num Xiaomi com Android 15 (API 35) contra um projeto real: o registo criou `users/{uid}` com os quatro campos previstos e a sessão e o perfil mantiveram-se ao cortar a rede, sem falhas. O pipeline de vídeo também foi ensaiado a sério em Windows, com a voz `pt-PT-RaquelNeural` a −15%: o guia `identificacao` produziu um MP4 de 71,0 s e 0,57 MB, com SRT e VTT.

A ULSBE terá de rever o conteúdo, a proveniência do dicionário e os ensaios com fotografias autorizadas de caixas e guias eletrónicas reais. O conjunto sintético mede o parser. O plano de aceitação exige pelo menos 90% de acerto no princípio ativo, 85% na dosagem e até 3% de falsos positivos por campo. A avaliação com pessoas, TalkBack e a declaração de acessibilidade continuam a ser entregas próprias. A validação editorial e a revisão de pronúncia, pausas, contraste e legendas precedem a distribuição de vídeos.

## 13. Construir e testar

Abrir a pasta `app/` no Android Studio. O repositório público constrói a variante convidado com o mesmo OCR incluído. A configuração opcional de contas está no [guia Android](app/README.md). O build em linha de comando funciona a partir da raiz `app/`.

Kotlin 2.2.10 com AGP 9 (compilador Kotlin integrado), KSP 2.2.10-2.0.2 para Room 2.8.5 e Hilt 2.59.2, Compose e `hilt-navigation-compose` 1.4.0. O KSP registra fontes geradas pelo DSL `kotlin.sourceSets`, pelo que `gradle.properties` define `android.disallowKotlinSourceSets=false` — a exceção documentada para o AGP 9 com processadores de anotações.

```sh
cd app
./gradlew testDebugUnitTest assembleDebug
cd ..
python -m unittest discover -s ai
python ai/eval_ocr.py --check-targets
```

Os testes JVM cobrem as regras de domínio, a política de alarmes, a extração e o contrato `EstadoUi`. A verificação de que `dominio/` continua puro faz-se com uma pesquisa de importações:

```sh
grep -rnE "^import (android|androidx|firebase|dagger|com\.google)" app/app/src/main/java/pt/upca/vendanzacare/dominio/ || echo "dominio puro"
```
