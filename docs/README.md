# docs — os documentos que escrevemos

**Fica aqui** o trabalho do grupo: a proposta de sistema, os requisitos recolhidos com a ULSBE, notas de
reuniões, o relatório intercalar e final, o cartaz e o material do pitch.

**Não fica aqui:**

- os PDFs das aulas, que são material de terceiros e ficam fora do repositório;
- o Plano de Ação Global da OMS e o artigo do HLS-EU-PT, que não são nossos para redistribuir;
- dados pessoais e de gestão da equipa (números de aluno, contactos do docente).

**Ficheiros:**

- `00-RESUMO-PA.md` — resumo de trabalho do enunciado: regras e avaliação da UC, o que a proposta do PA02
  pede, os números dos dois textos de leitura obrigatória e a nota sobre o MyHSMM, a app que a ULS já tem.
- `PA03-funcionalidades-e-conflitos.md` — o que entra na app, o que fica de fora e porquê, lido contra o
  enunciado do PA03, mais a componente de IA e as perguntas para a ULSBE.
- `HANDOFF-SESSION-2.md` — o handoff técnico da sessão 2: as alterações que os diagramas e o relatório têm de
  representar, os símbolos por área e a verificação de 2026-12-03 e 2026-12-04. É a base do capítulo 3 e do
  Anexo A do relatório de sprint.
- `firestore.rules` — as regras publicadas na base Firestore. Permitem ao titular obter o próprio documento
  `users/{uid}`, validam o conjunto exato dos quatro campos, o tipo, o e-mail do token e a imutabilidade de
  `createdAt`. Nenhuma coleção clínica tem permissões.

A app, a arquitetura e o módulo de IA estão fora desta pasta: [app](../app/README.md),
[architecture.md](../architecture.md) e [ai](../ai/README.md).
