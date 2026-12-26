# Documentação do projeto

Esta pasta reúne o enquadramento de saúde pública, os limites clínicos e de privacidade da aplicação e as regras de segurança do Cloud Firestore.

## Ficheiros

- [Contexto e âmbito](contexto-e-ambito.md): dados de literacia em saúde (HLS-EU-PT e OMS), complementaridade face à app MyHSMM, limites clínicos e modelo de privacidade (modo convidado vs. conta com consentimento explícito na região UE `eur3`).
- [Regras de segurança do Firestore](firestore.rules): restringem cada utilizador autenticado ao seu próprio documento `users/{uid}` (4 campos obrigatórios de perfil e 4 definições opcionais) e às subcoleções privadas `medications`, `doses` e `contacts`, com validação de tipos, tamanhos, formato de datas ISO, limite de 150 000 caracteres para miniaturas Base64 e imutabilidade de `createdAt`.

Para detalhes técnicos e de compilação, consulte o [README principal](../README.md), a [arquitetura](../architecture.md), o [guia Android](../app/README.md) e a [documentação de IA](../ai/README.md).
