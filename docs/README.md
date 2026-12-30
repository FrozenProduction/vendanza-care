# Documentação de contexto e dados (PA)

Em Projeto Aplicado (PA), a equipa definiu os requisitos com a ULS de Barcelos/Esposende (ULSBE). O documento [Contexto e âmbito](contexto-e-ambito.md) descreve as necessidades dos utentes, os limites clínicos e a proteção de dados.

## Acesso ao Cloud Firestore

As [regras do Firestore](firestore.rules) limitam o acesso de cada utilizador autenticado ao seu perfil e às respetivas subcoleções. O modo convidado funciona localmente, sem sincronização com o Firestore.

| Dados | Restrições principais |
|---|---|
| Perfil `users/{uid}` | Quatro campos obrigatórios e quatro definições opcionais. O servidor fixa `createdAt` na criação. A lista `selectedQuestions` admite até 50 itens. |
| Medicação (`medications`) | Até 24 horários em `times`, data de fim opcional em `endDate` e até 150 000 caracteres em `photoBase64`. |
| Tomas (`doses`) | Cada registo inclui o dia (`day`) e a chave da toma (`doseKey`). |
| Contactos (`contacts`) | O nome admite até 120 caracteres e o número de telefone até 40. |

As expressões regulares de `firestore.rules` verificam o formato ISO `YYYY-MM-DD` e os intervalos do mês e do dia. A aplicação confirma se a data existe no calendário, incluindo nos anos bissextos.

A equipa configurou a localização europeia `eur3` do Cloud Firestore na Firebase Console. O ficheiro `firestore.rules` controla o acesso aos dados e não define a localização da base de dados.

Consulte também o [README principal](../README.md), a [arquitetura Android (PDM)](../architecture.md) e a [documentação de Inteligência Artificial (IA)](../ai/README.md).
