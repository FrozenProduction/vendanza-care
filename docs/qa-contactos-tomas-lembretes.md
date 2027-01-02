# Critérios de verificação — Contactos, tomas e lembretes

Guião de aceitação para a versão congelada `ab8ba27`, cobrindo os fluxos dependentes do sistema Android que complementam os testes unitários na JVM.

## Casos de verificação

| ID | Área | Procedimento | Critério de aceitação | Referência |
|---|---|---|---|---|
| CT-01 | Atalhos nacionais | Abrir **Contactos** e tocar em **112**, **SNS 24** e **CIAV**. | Abre o marcador do sistema (`ACTION_DIAL`) com o número preenchido, sem iniciar chamada automática. | [ContactsView.kt](../app/src/main/java/pt/upca/vendanzacare/ui/contacts/ContactsView.kt), [DialerUtils.kt](../app/src/main/java/pt/upca/vendanzacare/ui/util/DialerUtils.kt) |
| CT-02 | Contactos pessoais | Em modo convidado (`local_guest`), criar, editar e eliminar um contacto e reabrir a aplicação. | As alterações persistem localmente no Room e respeitam os limites de validação. | [ContactsViewModel.kt](../app/src/main/java/pt/upca/vendanzacare/ui/contacts/ContactsViewModel.kt) |
| CT-03 | Importação da agenda | Usar a opção de importar contacto a partir da agenda do telemóvel. | Nome e telefone são preenchidos automaticamente no formulário. | [PhoneContactsReader.kt](../app/src/main/java/pt/upca/vendanzacare/services/local/PhoneContactsReader.kt) |
| CT-04 | Registo e anulação de tomas | Em **Início**, confirmar uma toma de hoje, verificar o resumo de 7 dias em **Medicação** e desfazer. | O estado atualiza de imediato, a adesão de 7 dias reflete o registo e o desfazer repõe o pendente. | [HomeView.kt](../app/src/main/java/pt/upca/vendanzacare/ui/home/HomeView.kt), [AdherenceStrip.kt](../app/src/main/java/pt/upca/vendanzacare/ui/medication/AdherenceStrip.kt) |
| CT-05 | Tratamentos terminados | Registar um medicamento com data de fim anterior ao dia atual. | Passa para a secção de tratamentos terminados e não gera tomas pendentes hoje. | [MedicationListView.kt](../app/src/main/java/pt/upca/vendanzacare/ui/medication/MedicationListView.kt) |
| CT-06 | Ação «Já tomei» | Na notificação de lembrete, confirmar nome, dose e tocar em **Já tomei**. | A toma é gravada no Room, a notificação fecha-se e **Início** mostra a toma marcada. | [DoseActionReceiver.kt](../app/src/main/java/pt/upca/vendanzacare/services/reminders/DoseActionReceiver.kt) |
| CT-07 | Adiamento «Daqui a 10 min» | Tocar em **Daqui a 10 min** numa notificação (incluindo perto da meia-noite). | A toma mantém-se pendente e o novo lembrete preserva o dia original (`EXTRA_DAY`). | [AlarmReminderScheduler.kt](../app/src/main/java/pt/upca/vendanzacare/services/reminders/AlarmReminderScheduler.kt) |
| CT-08 | Reinício e fuso horário | Reiniciar o dispositivo ou mudar de fuso horário com medicação ativa. | Os lembretes ativos são reagendados automaticamente após o arranque. | [BootReceiver.kt](../app/src/main/java/pt/upca/vendanzacare/services/reminders/BootReceiver.kt) |

## Testes automáticos associados

- Regras de adesão e agendamento cobertas na JVM por [AdherenceCalculatorTest.kt](../app/src/test/java/pt/upca/vendanzacare/AdherenceCalculatorTest.kt) e [AlarmPolicyTest.kt](../app/src/test/java/pt/upca/vendanzacare/AlarmPolicyTest.kt).
