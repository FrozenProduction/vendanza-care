# Documentação de contexto e dados (PA)

Esta pasta reúne a documentação produzida no âmbito de Projeto Aplicado (PA): enquadramento de saúde pública, requisitos definidos com a ULS de Barcelos/Esposende (ULSBE), limites clínicos, modelo de privacidade/RGPD e regras de segurança do Cloud Firestore.

## Ficheiros

- [Contexto e âmbito](contexto-e-ambito.md): dados de literacia em saúde (HLS-EU-PT e OMS), complementaridade face à aplicação MyHSMM, âmbito funcional, limites clínicos e modelo de privacidade (modo convidado local, conta opcional com consentimento explícito na região europeia `eur3`, importação não destrutiva e eliminação ao abrigo do Artigo 17.º do RGPD).
- [Regras de segurança do Firestore](firestore.rules): restringem cada utilizador autenticado ao seu próprio documento `users/{uid}` (4 campos obrigatórios de perfil com `createdAt` imutável, 4 definições opcionais incluindo `selectedQuestions` até 50 itens e permissão `allow delete: if owner()`) e às subcoleções privadas `medications` (até 24 horários em `times`, `endDate` opcional em formato ISO e `photoBase64` até 150 000 caracteres), `doses` e `contacts`, validando tipos, comprimentos e formatos de data.

Consulte também o [README principal](../README.md), a [arquitetura Android (PDM)](../architecture.md) e a [documentação de Inteligência Artificial (IA)](../ai/README.md).
