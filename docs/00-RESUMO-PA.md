# Projeto 50+10 — resumo do enunciado

Os PDFs do docente e os dois textos de leitura obrigatória não estão neste repositório, por serem material
de terceiros. Ficam com as notas do projeto, fora daqui. Este ficheiro resume o que cada um diz.

O âmbito descrito é o do enunciado original. A [análise do PA03](PA03-funcionalidades-e-conflitos.md)
regista as escolhas da equipa. A [arquitetura](../architecture.md) descreve a implementação atual.

- PA00, apresentação: regras e avaliação da UC.
- PA01, apresentação do projeto: tema e equipas.
- PA02, iniciação: a proposta de sistema (abaixo).
- Plano de Ação Global para a Segurança do Doente 2021-2030, da OMS.
- Estudo de validação do HLS-EU-PT, sobre literacia em saúde.
- MyHSMM, a app que a ULS já tem.

## Tema

Literacia e segurança do doente, com a ULSBE (Barcelos/Esposende). Um problema real com um parceiro real:
uma aplicação para os utentes da ULS que os ajude a participar nos cuidados de forma informada e segura.

Porque importa, nas palavras do PA01:

1. Diagnósticos mal compreendidos levam a tratamentos atrasados e a ansiedade.
2. Sinais de alarme ignorados atrasam a resposta a complicações.
3. A má adesão à medicação produz doses erradas e abandonos.
4. A baixa literacia digital e em saúde expõe mais as pessoas a erros.
5. O envolvimento do doente é um dos pilares da OMS para a segurança clínica.

## Um produto, três UC

- Projeto Aplicado: gestão, requisitos com a ULS, arquitetura e coordenação.
- PDM: a aplicação, com interface, usabilidade e acessibilidade.
- IA: simplificar a linguagem clínica, personalizar e ajudar à compreensão.

A mesma equipa de quatro pessoas nas três.

## Avaliação (PA00)

- Nota da UC: 10% metodologia e plano, 25% relatório, 25% apresentação pública, 40% trabalho nas UC
  envolvidas.
- Mínimo de 8,0 em todas as componentes. Não há entregas tardias nem época de recurso: é avaliação
  contínua e acaba com as aulas.
- Nota final do 50+10: 85% da avaliação da UC e 15% do método 50+10.
- Bloco 50+10: 14 a 19 de dezembro de 2026 e 5 a 9 de janeiro de 2027, nos horários de PA e PDM.
- Júri do 50+10: 60% pitch, 30% cartaz, 10% gestão de tempo.
- Obrigatório para quem está inscrito em todas as UC envolvidas. A defesa é na semana pedagógica
  complementar, com todos os elementos presentes.

## PA02 — proposta de sistema

O primeiro entregável estruturado. Seis blocos, em português:

1. Identificação do problema: que problema concreto de literacia ou segurança, quem é mais afetado entre os
   utentes da ULSBE e em que momento do percurso (antes da consulta, no internamento, na alta, na
   medicação em casa).
2. Utilizadores e contexto de uso: doente, família ou cuidador; que limites de literacia moldam a
   interface; onde e quando a app é usada.
3. Proposta de funcionalidades: duas ou três funcionalidades principais, como a app comunica informação de
   saúde de forma simples (linguagem, imagens, vídeo, áudio) e que acompanhamento ou lembrete responde ao
   conceito de dano evitável da OMS.
4. Ligação ao enquadramento teórico: que dimensão do HLS-EU-PT a proposta trabalha (cuidados de saúde,
   prevenção da doença, promoção da saúde) e a que objetivos estratégicos do Plano de Ação Global se liga.
5. Viabilidade e integração com as outras UC: que dados a app precisa e de onde vêm, que parte pode
   envolver IA e que dificuldades técnicas se preveem.
6. Para o parceiro hospitalar: que informação e validação pedir à ULSBE para confirmar que o problema é
   real e prioritário.

## Números das leituras obrigatórias

HLS-EU-PT, estudo de validação portuguesa:

- 61% dos inquiridos têm literacia em saúde problemática ou inadequada, contra 49,2% na média de nove
  países europeus.
- A dimensão mais fraca é a promoção da saúde (60,2% problemática ou inadequada). Só 44,2% chegam a
  suficiente ou excelente na dimensão dos cuidados de saúde.
- Os grupos mais vulneráveis são os idosos, quem tem menos escolaridade e quem está desempregado.

Plano de Ação Global para a Segurança do Doente 2021-2030:

- Visão: "um mundo em que ninguém sofra dano nos cuidados de saúde".
- Um em cada dez doentes sofre um evento adverso em cuidados hospitalares nos países de rendimento alto;
  nos países de rendimento médio e baixo são 134 milhões de eventos por ano, com 2,6 milhões de mortes.
- Tem sete objetivos estratégicos. O quarto, "envolver e capacitar doentes e famílias", é o que se liga
  diretamente a este projeto.

## A app que a ULS já tem: MyHSMM

Captura da página de notícias da ULSBE sobre a app MyHSMM, publicada em fevereiro de 2021 e atualizada em
abril de 2025. Foi desenvolvida pela SPMS, é gratuita e está na App Store, no Google Play e no app.gov.pt.
Vale a pena conhecê-la antes de propor seja o que for.

O que faz: consultas, exames e cirurgias com notificações e marcações, taxas moderadoras em dívida,
histórico de atos médicos, pedido de relatórios e resultados, inquéritos de satisfação, reclamações e
sugestões, notícias do hospital, tempos de espera na urgência, farmácias de serviço, lista de profissionais,
informação de serviços, GPS até ao hospital e as páginas de direitos e deveres do utente.

Chegou a acrescentar check-in automático nos quiosques de admissão, notificações por SMS, partilha de
documentos pela Chave Móvel Digital, pagamentos por MB WAY e referência, e acompanhamento de um familiar na
urgência.

O MyHSMM é administrativo e transacional: agenda, pagamentos e documentos. Não explica diagnósticos, não
assinala sinais de alarme e não apoia a toma da medicação. É exatamente aí que o VendanzaCare entra, como
camada de literacia e complemento, não como concorrente. É também a resposta à pergunta "porque não usar a
app que já existe" no pitch.
