# Proposta de sistema: o que entra, o que fica de fora e porquê

Este documento regista a proposta do PA03, revista depois da primeira apresentação. As tabelas descrevem
essa fase do projeto. A [arquitetura atual](../architecture.md) e as [etapas de desenvolvimento](../README.md#estado)
documentam a evolução do protótipo.

## O que o enunciado pede

A proposta de sistema segue seis blocos: problema, utilizadores e contexto, duas ou três funcionalidades
principais, viabilidade e dados, componente de IA e perguntas para a ULSBE.

O enunciado traz dois exemplos de propostas de outras equipas, para mostrar o formato: uma app de adesão à
medicação na alta e uma app de preparação para consultas e exames. São dois problemas diferentes do nosso.
Servem de inspiração, não são uma lista de funcionalidades a copiar.

## As três funcionalidades da v1

| Funcionalidade | Protótipo à data da proposta | Trabalho então previsto |
|---|---|---|
| Literacia: explicar em linguagem simples | 12 guias, 52 secções, cerca de 1 250 palavras, com leitura em voz alta | ilustrações e áudios da ULSBE |
| Medicação: a lista que a pessoa leva a tudo | lista no telemóvel, fotografia da caixa, horas de toma, aviso de princípio ativo repetido, lembretes com "Já tomei" | partilha em imagem ou PDF, alarme com som e luz |
| Segurança: saber o que fazer primeiro | sinais de alarme nos guias, faixa do 112 em todos os ecrãs, contactos de urgência e os da própria pessoa, perguntas para a consulta | número do Gabinete do Cidadão, que a ULSBE não indicou |

Estas três funcionalidades respondem ao ponto 3 do enunciado. As restantes dependiam de conteúdos,
infraestrutura ou decisões da ULSBE, como se descreve abaixo.

## O que fica de fora, e a razão

1. **Servidor.** Alerta ao cuidador, chat com o profissional de serviço, painel de indicadores e backoffice
   exigem um servidor, um acordo de subcontratação (art. 28.º do RGPD) e alojamento na União Europeia. A v1
   existe sem nada disso, e é isso que a torna lançável.
2. **Conteúdo que não temos.** Vídeo por medicamento, ilustrações e áudios têm de ser produzidos e
   validados pela ULSBE. Código para conteúdo que não existe é trabalho perdido.
3. **Âmbito.** O enunciado pede duas ou três funcionalidades principais. Acrescentar um calendário semanal,
   uma checklist por exame e uma contagem decrescente diluía as três que resolvem o problema.
4. **Conselho clínico.** Verificação de interações medicamentosas, ajuste de doses e respostas a sintomas
   ficam fora, sempre. A app encaminha para o SNS 24, o 112 ou o profissional.

## Função a função, contra os exemplos

| Do enunciado | Entra? | Onde está ou porque não |
|---|---|---|
| Calendário visual da medicação | não | A lista com horas e o cartão da próxima toma cobrem o uso real. Uma vista semanal acrescenta densidade a quem lê com esforço |
| Lembretes de toma | sim | AlarmManager, com notificação e os botões "Já tomei" e "Daqui a 10 min" |
| Vídeo curto por medicamento | não | É conteúdo, não código. Depende da ULSBE |
| Alerta ao cuidador quando falha uma toma | não | Exige servidor e o contacto de outra pessoa. Contra a regra de não recolher dados |
| Checklist por consulta ou exame | não | As instruções-padrão teriam de vir da ULSBE e mudam por serviço. Sem fonte, seria conteúdo inventado |
| Linguagem simples com áudio | sim | TextToSpeech em pt-PT, no dispositivo, offline |
| Contagem decrescente até uma data | não | O lembrete já cobre a hora da toma; a contagem serve exames, que não estão na v1 |
| Assistente de dúvidas | não | A proposta previa apenas respostas escritas e validadas previamente |

## A componente de IA

A proposta estabeleceu dois requisitos para a leitura de embalagens e guias. A fotografia é processada
no telemóvel e a pessoa revê as sugestões antes de guardar a ficha.

Na implementação atual, o [leitor de OCR](../app/app/src/main/java/pt/upca/vendanzacare/services/ocr/MlKitBoxOcrReader.kt)
reconhece o texto. O [extrator de medicamentos](../app/app/src/main/java/pt/upca/vendanzacare/domain/MedicationExtractor.kt)
procura a marca, o princípio ativo, a dosagem impressa e a forma farmacêutica. A pessoa introduz a quantidade
a tomar e os horários. A [avaliação do extrator](../ai/README.md) usa transcrições sintéticas.

A [pesquisa de perguntas](../app/app/src/main/java/pt/upca/vendanzacare/domain/QuestionMatcher.kt)
aceita texto livre e só apresenta uma resposta quando há uma única correspondência suficientemente
próxima com resposta validada pela ULSBE. As 17 perguntas incluídas podem ser selecionadas para a
consulta. Ainda não têm respostas validadas.

## Perguntas para a ULSBE

Respondidas pelo documento de requisitos de 26/10/2026:

- Plataformas: Android e iOS, com alternativa web/PWA. Confirmado.
- Conteúdos: fornecidos e validados pela ULSBE, adaptados pela equipa. Confirmado.
- Dados pessoais: o requisito inicial excluía a recolha de dados pessoais e de saúde.
- Acessibilidade: DL 83/2018, com declaração. Confirmado.

**Evolução do protótipo.** A versão Android guarda medicação, tomas, contactos e fotografias no
dispositivo. A conta opcional usa Firebase Authentication e um [perfil no Firestore](firestore.rules).
Esta distinção deve ser considerada na revisão dos requisitos com a ULSBE.

Em aberto à data da proposta:

1. Canal e responsável do chat com o profissional de serviço. Sem isso, é um botão que não leva a lado
   nenhum.
2. Número do Gabinete do Cidadão, para o contacto num toque.
3. Versões mínimas de Android e iOS. A app assume Android 7.0 até a ULSBE dizer outra coisa.
4. Quem entrega a versão web, o backoffice e o painel de indicadores, e em que trimestre.
5. Quem assina a tabela de marcas para princípios ativos antes de qualquer teste com doentes.
