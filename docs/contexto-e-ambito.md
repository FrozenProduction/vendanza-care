# Contexto e âmbito do VendanzaCare

O VendanzaCare destina-se aos utentes e cuidadores da ULS de Barcelos/Esposende (ULSBE). A equipa de Projeto Aplicado (PA) definiu com a ULSBE as necessidades a que a aplicação responde.

## Literacia em saúde e segurança do doente

No estudo de validação do HLS-EU-PT, 61% dos inquiridos em Portugal apresentaram literacia em saúde problemática ou inadequada. A média dos nove países foi de 49,2%. Na promoção da saúde, a proporção em Portugal atingiu 60,2%. Nos cuidados de saúde, apenas 44,2% dos inquiridos atingiram um nível suficiente ou excelente.

As dificuldades foram mais frequentes entre pessoas mais velhas, com menor escolaridade ou em situação de desemprego. Em casa, compreender as instruções de uma receita pode ser tão importante como esclarecer dúvidas na consulta.

Nos países de rendimento elevado, um em cada dez doentes hospitalizados sofre um evento adverso, segundo estimativas da OMS. O quarto objetivo do plano mundial de segurança do doente prevê a participação dos doentes e das famílias. Em Portugal, o Plano Nacional para a Segurança dos Doentes inclui a comunicação segura e os cuidados no domicílio.

## Como o VendanzaCare complementa a aplicação MyHSMM

A aplicação MyHSMM permite consultar marcações de consultas, exames e cirurgias, cancelá-las ou pedir o reagendamento. Também permite pedir relatórios médicos e resultados de exames, consultar tempos de espera na urgência e localizar farmácias de serviço.

O VendanzaCare ajuda o utente a compreender os cuidados, organizar a medicação e preparar a consulta. Funciona de forma autónoma, sem acesso ao processo clínico hospitalar.

## Funções e limites clínicos

| Área | O que o utente pode fazer | Limite |
|---|---|---|
| Educação para a saúde | Ler ou ouvir 12 guias com 52 secções em português e inglês. Ver 12 vídeos com 24 pistas de legendas. | A aplicação não interpreta sintomas nem faz diagnósticos. |
| Atividades dos guias | Sem internet, preencher listas de verificação interativas (`cirurgia`, `quedas`) e responder a questionários de autoavaliação (`erros`, `prevencao`). Cada resposta tem uma explicação imediata. | As atividades ajudam a rever os conteúdos. Não avaliam o estado de saúde do utente. |
| Medicação | Fotografar a embalagem, rever os dados, definir horários e registar tomas. Consultar uma estimativa da adesão nos últimos 7 dias. | A aplicação não prescreve medicamentos, não altera doses nem recomenda a suspensão do tratamento. |
| Consulta | Escolher entre 17 perguntas de quatro temas para levar à consulta. Escrever ou ditar uma pergunta na barra de pesquisa. | O ditado usa o serviço de reconhecimento de voz do Android. O funcionamento sem internet depende do dispositivo. Não há consulta clínica em tempo real. |
| Urgência | Mostrar o cartão com código QR ou exportá-lo em PDF A4 sem internet. Partilhar o resumo em texto. Abrir o marcador para o 112, o SNS 24 ou o Centro de Informação Antivenenos. | Cabe ao utente confirmar a chamada. |

Os 12 guias, os 12 vídeos, as listas de verificação, os questionários de autoavaliação e o dicionário de medicamentos aguardam aprovação clínica formal da ULSBE antes da distribuição aos utentes.

O motor de pesquisa local `QuestionMatcher` está implementado e testado. A aplicação inclui **0 respostas aprovadas pela ULSBE**. Enquanto aguarda essa validação, encaminha o utente para o médico, o farmacêutico ou o SNS 24.

### Leitura e compatibilidade da medicação

O utente revê os campos da ficha antes de guardar o medicamento. A leitura local usa o ML Kit. Se o utente ativar a IA na nuvem, a aplicação pode enviar a fotografia escolhida para leitura. A imagem pode conter dados pessoais impressos numa etiqueta.

A verificação local procura princípios ativos repetidos. A análise de possíveis interações entre medicamentos exige ligação à internet e IA na nuvem ativa. O resultado é informativo. O diálogo `CompatibilityDialog` apresenta sempre um aviso clínico fixo, independentemente da resposta do modelo. O aviso recomenda a confirmação com um profissional de saúde antes de alterar a medicação.

Na verificação da lista, `CompatibilitySanitizer` exclui os campos do perfil, as fotografias e as notas livres. O pedido inclui o princípio ativo ou nome do medicamento, a dosagem, a forma farmacêutica e os horários. A aplicação não procura dados pessoais nos campos editáveis da medicação.

No guia de cirurgia, o texto, a narração e as legendas em ambos os idiomas estão alinhados. Todos remetem para a equipa clínica qualquer decisão sobre ajustar ou suspender a medicação.

## Privacidade e proteção de dados

### Modo convidado

O modo convidado (`local_guest`) segue a orientação da ULSBE para a minimização de dados na primeira versão (v1). Dispensa a criação de conta e mantém os registos da aplicação no telemóvel, fora da nuvem. O utente pode consultar e alterar os registos sem internet. O ditado opcional depende do serviço de voz do Android.

Os 12 guias abrangem os 12 temas educativos da ULSBE. Ficam fora da v1 a conversa clínica em tempo real, o jogo pediátrico de realidade aumentada e a plataforma de gestão editorial na Web.

A IA na nuvem começa desativada (`cloudAiEnabled = false`). O convidado pode ativá-la com um toque após ler o aviso de envio de dados. Essa escolha não ativa a sincronização com o Firestore.

### Serviços opcionais e consentimento

No registo da conta, o utente assinala uma caixa de consentimento explícito. Esse consentimento abrange o armazenamento e a sincronização dos dados de saúde na nuvem. O projeto prevê como fundamento o [artigo 9.º, n.º 2, alínea a), do RGPD](https://eur-lex.europa.eu/eli/reg/2016/679/pt).

A opção `cloudAiEnabled` controla em conjunto a leitura de imagens e a verificação de medicação na nuvem. No protótipo, começa desativada no modo convidado (`false`) e ativa nas contas com sessão iniciada (`true`). O utente pode alterar esta opção nas **Definições**.

O protótipo ainda não pede consentimento explícito separado para a IA na nuvem. A entrada em produção exige que a aplicação o obtenha antes do primeiro envio. Ambos os serviços exigem a revisão do encarregado de proteção de dados (DPO) e a aprovação da ULSBE.

A conta permite recuperar os dados noutro telemóvel. O Cloud Firestore guarda o perfil, as definições, os contactos, a medicação com miniaturas e as tomas. A localização europeia `eur3` refere-se apenas ao Cloud Firestore. Não determina onde a IA processa os pedidos.

A leitura das tomas inclui a data de corte, 14 dias antes da data atual. Ao marcar ou desmarcar uma toma e ao sincronizar as tomas, a aplicação elimina do telemóvel os registos anteriores a essa data. Os registos mais antigos não expiram automaticamente no servidor. As [regras de acesso](firestore.rules) restringem os dados de cada conta ao respetivo titular.

O utente pode importar a medicação, as fotografias, as tomas recentes e os contactos do modo convidado. A importação das definições copia a escala do texto e o idioma e reúne as perguntas selecionadas. Só mantém a IA na nuvem ativa se já estivesse ativa em ambos os perfis. Não inclui o progresso nas listas de verificação. Os originais permanecem no telemóvel.

### Eliminação de dados

A aplicação disponibiliza duas opções para exercer o direito ao apagamento previsto no artigo 17.º do RGPD.

- **Apagar todos os dados** elimina a medicação, as fotografias, as tomas, os contactos, a seleção de perguntas e o progresso nas listas de verificação da conta. Mantém o perfil e a sessão.
- **Apagar conta permanentemente** requer a palavra-passe atual. Elimina também o perfil, as preferências e a conta de autenticação.

Ambas as opções eliminam da cache o PDF do cartão de urgência exportado pela conta e preservam os dados do modo convidado. As cópias que o utente tenha guardado noutras aplicações ficam fora do controlo do VendanzaCare. A eliminação na nuvem decorre por lotes e exige ligação à internet. Uma interrupção pode deixar o processo incompleto. A [arquitetura da aplicação](../architecture.md) descreve os limites desta operação.

## Referências

1. [Estudo de validação do HLS-EU-PT em Portugal](https://www.sciencedirect.com/science/article/pii/S0870902516300311). *Revista Portuguesa de Saúde Pública*, 2016, 34(3), pp. 259-275.
2. Organização Mundial da Saúde. [Global Patient Safety Action Plan 2021-2030](https://www.who.int/publications/i/item/9789240032705), 2021, objetivo estratégico 4.
3. Ministério da Saúde. [Plano Nacional para a Segurança dos Doentes 2021-2026](https://diariodarepublica.pt/dr/detalhe/despacho/9390-2021-171891094). Despacho n.º 9390/2021, de 24 de setembro.
4. ULS de Barcelos/Esposende. *Aplicação para dispositivos móveis «MyHSMM» disponível online*, 18 de fevereiro de 2021, p. 1.
