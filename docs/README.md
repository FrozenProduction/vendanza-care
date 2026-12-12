# Documentação do projeto

Esta pasta reúne a análise do enunciado de Projeto Aplicado, as decisões de âmbito da proposta e as
regras de acesso ao perfil da conta. O relatório e os materiais de apresentação são entregues à parte.

## Material excluído

- os PDFs das aulas, que são material de terceiros e ficam fora do repositório;
- o Plano de Ação Global da OMS e o artigo do HLS-EU-PT, que não são nossos para redistribuir;
- dados pessoais e de gestão da equipa (números de aluno, contactos do docente).

## Ficheiros

- [Resumo de PA](00-RESUMO-PA.md) — regras e avaliação da UC, o que a proposta do PA02
  pede, os números dos dois textos de leitura obrigatória e a nota sobre o MyHSMM, a app que a ULS já tem.
- [Funcionalidades e conflitos](PA03-funcionalidades-e-conflitos.md) — o que entra na app e porquê, segundo o
  enunciado do PA03, mais a componente de IA e as perguntas para a ULSBE.
- [Regras do Firestore](firestore.rules) — permitem ao titular obter o próprio documento
  `users/{uid}`, validam o conjunto exato dos quatro campos, o tipo, o e-mail do token e a imutabilidade de
  `createdAt`. Nenhuma coleção clínica tem permissões.

Consulte também as [instruções de compilação](../app/README.md), a [arquitetura](../architecture.md)
e a [avaliação do OCR](../ai/README.md).
