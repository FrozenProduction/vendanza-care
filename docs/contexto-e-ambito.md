# Contexto e âmbito do VendanzaCare

Este documento resume o problema de literacia em saúde que motivou o VendanzaCare, a sua relação com a aplicação hospitalar existente e os limites clínicos e de privacidade adotados no desenvolvimento.

## Enquadramento em saúde pública

O desenho da aplicação parte de dois documentos de referência.

No estudo de validação português do HLS-EU-PT, 61% dos inquiridos apresentam literacia em saúde problemática ou inadequada, contra 49,2% na média de nove países europeus. A promoção da saúde é a dimensão mais fraca (60,2% problemática ou inadequada) e apenas 44,2% atingem nível suficiente ou excelente nos cuidados de saúde. Os grupos mais expostos são os idosos, as pessoas com menor escolaridade e quem se encontra desempregado.

No Plano de Ação Global para a Segurança do Doente 2021-2030 da OMS, estima-se que cerca de 1 em cada 10 doentes sofre um evento adverso em cuidados hospitalares nos países de rendimento alto. O quarto objetivo estratégico ("envolver e capacitar doentes e famílias") orienta diretamente o foco da aplicação na participação informada do utente.

Na prática clínica e em casa, a baixa literacia traduz-se em diagnósticos mal compreendidos, sinais de alarme desvalorizados e erros na toma da medicação.

## Complementaridade face à app MyHSMM

A ULS de Barcelos/Esposende já disponibiliza a aplicação MyHSMM (desenvolvida pela SPMS) para a vertente administrativa e transacional: marcações de consultas e exames, taxas moderadoras, check-in, pedido de relatórios, tempos de espera na urgência e farmácias de serviço.

O VendanzaCare não substitui nem replica o MyHSMM. É uma camada complementar dedicada à literacia e à segurança do doente: explica cuidados em linguagem simples com áudio e vídeo legendado, ajuda a organizar a medicação diária e facilita a comunicação com médicos, enfermeiros e farmacêuticos.

## Âmbito funcional e limites clínicos

| Área | Incluído na aplicação | Fora do âmbito (por segurança clínica) |
| --- | --- | --- |
| Literacia e prevenção | 12 guias de saúde com leitura TTS offline (PT/EN) e 12 vídeos ilustrados com legendas sincronizadas | Diagnóstico clínico ou resposta automática a sintomas |
| Medicação e adesão | Assistente em 3 passos com leitura híbrida (IA na nuvem + ML Kit offline), intervalos fixos, data limite de tratamento, lembretes, resumo de 7 dias e aviso de princípio ativo repetido | Alteração de posologia, prescrição ou recomendação para suspender medicamentos |
| Preparação de consultas e urgência | Cartão de urgência com código QR offline ampliável, partilha de resumo, 17 perguntas para levar à consulta e atalhos para 112, SNS 24 e Centro Antivenenos | Integração direta com o processo clínico eletrónico (SPMS) ou chat clínico em tempo real |
| Verificação de compatibilidade | Alertas informativos de duplicação de princípio ativo, cuidados de horário e interações de maior risco entre classes farmacológicas (com fallback offline e aviso obrigatório para falar com o médico ou farmacêutico) | Parecer médico ou farmacêutico vinculativo |

Os conteúdos educativos e o dicionário de marcas comerciais destinam-se a validação clínica pela ULSBE antes de qualquer distribuição alargada a utentes.

## Privacidade e proteção de dados (RGPD)

A aplicação separa o uso local do uso com conta.

Em modo convidado, todas as funcionalidades de literacia, medicação, alarmes, cartão QR e leitura ML Kit correm sem internet e sem qualquer envio de dados para a nuvem.

Com conta opcional, o registo exige consentimento explícito (Artigo 9.º do RGPD) para guardar e sincronizar o perfil, a lista de medicação (com miniaturas comprimidas das caixas), as tomas dos últimos 14 dias, os contactos e as definições no Cloud Firestore (região europeia `eur3`). Quem inicia a utilização em modo convidado pode depois importar de forma explícita a medicação, as fotografias, as tomas recentes, os contactos e as definições para a conta, sem apagar os dados guardados no modo convidado. Assim, o utente consegue recuperar a sua lista se trocar ou perder o telemóvel. As regras de acesso estão versionadas em [firestore.rules](firestore.rules).

Em qualquer altura, o utente pode apagar da nuvem e do telemóvel todos os seus registos, mantendo a conta e o perfil, ou, após confirmar a palavra-passe, apagar definitivamente a conta e os respetivos dados, sem afetar os dados do modo convidado (Artigo 17.º do RGPD).

Quando a leitura assistida por IA está ligada, a verificação de compatibilidade da lista remove nome, data de nascimento, e-mail, fotografias e notas pessoais antes de enviar apenas os princípios ativos, dosagens, formas e horários.
