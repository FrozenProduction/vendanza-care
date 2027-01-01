# Critérios de verificação — Acessibilidade (200%), modo sem rede e privacidade

Guião de garantia de qualidade para a versão congelada `ab8ba27`, cobrindo WCAG 2.1 AA (texto até 200%), utilização *offline* e limpeza de dados segundo o RGPD.

## Casos de verificação

| ID | Área | Procedimento | Critério de aceitação | Referência |
|---|---|---|---|---|
| QA-01 | Escalas de texto (WCAG 1.4.4) | Percorrer todas as 9 rotas em **Normal (100%)**, **Grande (150%)** e **Muito grande (200%)**, em PT e EN. | Sem cortes ou sobreposições de texto essencial; ecrãs e formulários mantêm deslocamento vertical utilizável. | [TextScalePolicy.kt](../app/src/main/java/pt/upca/vendanzacare/domain/TextScalePolicy.kt), [Screen.kt](../app/src/main/java/pt/upca/vendanzacare/ui/navigation/Screen.kt) |
| QA-02 | Navegação adaptativa e alvos | Confirmar barra inferior, botão **Ouvir** / **Listen** e controlos de vídeo a 150% e 200%. | A partir de 150%, a barra inferior passa para 2 colunas e os alvos táteis mantêm dimensão mínima acessível (≥ 48 dp). | [BottomNavBar.kt](../app/src/main/java/pt/upca/vendanzacare/ui/navigation/BottomNavBar.kt) |
| QA-03 | Vídeos, legendas e TTS *offline* | Em modo de avião, abrir vídeos dos guias com legendas PT/EN, saltos de 10 s e leitura em voz alta. | Os 12 MP4 e as 24 pistas WebVTT funcionam sem rede; o TTS acompanha o idioma escolhido quando há voz instalada. | [GuideVideoPlayer.kt](../app/src/main/java/pt/upca/vendanzacare/ui/guides/detail/GuideVideoPlayer.kt), [TtsReader.kt](../app/src/main/java/pt/upca/vendanzacare/ui/util/TtsReader.kt) |
| QA-04 | Cartão de urgência e PDF A4 | Em modo de avião, abrir o cartão de urgência, ampliar o código QR e tocar em **Exportar PDF**. | Abre sem rede com medicação e contactos carregados e gera um PDF ISO A4 legível com QR incorporado. | [EmergencyCardDialog.kt](../app/src/main/java/pt/upca/vendanzacare/ui/components/EmergencyCardDialog.kt), [EmergencyCardPdfGenerator.kt](../app/src/main/java/pt/upca/vendanzacare/services/local/EmergencyCardPdfGenerator.kt) |
| QA-05 | Modo convidado (`local_guest`) | Abrir em modo convidado e verificar definições de sincronização e IA na nuvem. | Os dados ficam apenas no dispositivo e a IA na nuvem começa desligada (`cloudAiEnabled = false`). | [contexto-e-ambito.md](contexto-e-ambito.md), [firestore.rules](firestore.rules) |
| QA-06 | Eliminação RGPD (Art. 17.º) | Verificar **Apagar todos os dados** e **Apagar conta permanentemente** (com palavra-passe) após exportar PDF. | Dados da conta, listas de verificação e PDF em cache são limpos sem afetar o perfil `local_guest`. | [AccountDataManager.kt](../app/src/main/java/pt/upca/vendanzacare/repositories/AccountDataManager.kt) |

## Testes automáticos associados

- Escalas de texto, formatação do cartão e eliminação de conta validados na JVM por [TextScalePolicyTest.kt](../app/src/test/java/pt/upca/vendanzacare/TextScalePolicyTest.kt), [EmergencyCardFormatterTest.kt](../app/src/test/java/pt/upca/vendanzacare/EmergencyCardFormatterTest.kt) e [AccountDataManagerTest.kt](../app/src/test/java/pt/upca/vendanzacare/AccountDataManagerTest.kt).
