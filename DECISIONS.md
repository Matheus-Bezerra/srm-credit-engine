# Decisões e cortes

O que foi deliberadamente cortado ou simplificado, e por quê. Atualizado quando a decisão acontece, não no fim. As etapas numeradas são as do [docs/roadmap.md](docs/roadmap.md).

## Resumo dos cortes

| Corte | Por quê | Detalhe |
|---|---|---|
| **Sem broker nem fila: liquidação síncrona** | O operador precisa da resposta na hora e o cálculo é local; um broker traria consistência eventual sem problema que o justifique. | Etapa 10 |
| **Sem estorno** | O enunciado diz que alterar uma liquidação não é operação do sistema; prazo e aprovação dependem do negócio (Q10). | Etapa 5 |
| **Sem login (`settled_by`) e sem CRUD de cedentes** | Sem autenticação o valor seria sempre o mesmo, e o enunciado não pede cadastro. | Etapa 2 |
| **Sem retenção nem arquivamento de liquidações** | É registro de auditoria, e o prazo de guarda é regra de compliance (Q11). | Etapa 5 |
| **Sem totais agregados no extrato** | Somar BRL com USD seria erro, e agrupar por moeda seria escopo extra. | Etapa 6 |
| **Sem tracing, alertas nem agregação de logs** | Há um só serviço, e o `correlationId` basta. | Etapa 7 |
| **Sem lint de backend na CI** | Exigiria reformatar todo o Java; os testes seguram o comportamento. | Etapa 9 |
| **Limites conhecidos, não corrigidos** | Sem prazo de espera pelo lock do recebível (risco só com acesso direto ao banco) e painel de métricas que perde a primeira liquidação de cada moeda e tipo. Cada um tem o gatilho para fechar. | Etapas 5 e 10 |

As decisões abaixo, por etapa, trazem o custo de cada uma e quando revisitar.

## Etapa 2 — Scaffold e esquema

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Sem coluna `settled_by`** | Sem autenticação no escopo, o valor seria sempre o mesmo. A auditoria já grava valores, câmbio e timestamps. | Quando houver login. |
| **Cedentes só por seed**, sem CRUD | O enunciado não pede cadastro. Três cedentes fictícios bastam. | Se precisar de cadastro: `POST /assignors` com validação de CNPJ. |
| **Sem cotação de câmbio no seed** | Uma cotação fixa ficaria velha (> 4 h) e travaria o pagamento em USD. Ela vem do mock ou do endpoint manual. | — |
| **Sem retenção de `fx_rates`** | Uma linha por janela de 15 min (~35 mil por ano), irrelevante. Cotações usadas em liquidações não podem ser apagadas. | Com volume real: job de limpeza. |
| **Moedas só BRL e USD** (P13) | Moeda nova exige `ALTER TYPE`, o enum Java, um provedor e o `CHECK` de câmbio. | Se entrarem mais moedas. |

## Etapa 3 — Motor de precificação

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **`TermConvention` é enum de uma constante** | Uma interface com uma implementação seria abstração sem uso. DU/252 (Q1) seria uma constante nova. | Se Q1 virar DU/252: entra o calendário de feriados. |
| **Spread fixo na strategy** | O SPEC P3 define por tipo, e a liquidação grava o valor usado. Configuração seria complexidade sem pedido. | Se a mesa precisar mudar sem deploy. |
| **`Currency` e `ReceivableType` como enum no código** | Valor novo exige regra (strategy, provedor, arredondamento). Com enum, o motor não sobe se faltar strategy. A divergência com o Postgres é coberta por teste. Regra: o que muda regra fica no código, dado puro fica no banco. | Se os tipos virarem só parâmetros. |
| **`exp`/`ln` próprios** (`DecimalMath`) | ~15 linhas, conferidas contra constantes publicadas e contra a potência exata. Menos superfície que uma biblioteca. | Se precisar de outras funções. |
| **`Money` recusa mais de 2 casas** | Arredondar no construtor esconderia um cálculo intermediário vazando. O único arredondamento é `Money.rounded`, no fim (P5). | — |
| **Motor recusa resultado que arredonda para zero** | Face de R$ 0,01 em USD vira US$ 0,00 e o banco recusaria. Melhor um erro claro antes. | — |

## Etapa 4 — Câmbio e simulação

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Provedor mock no próprio processo**, com falhas configuráveis | Exercita timeout, retry e circuito sem serviço extra, e trocar por um cliente real não muda o resto. Descartado: WireMock. | Com provedor real (PTAX ou spot, Q4). |
| **Resilience4j montado em código**, não por anotações | A ordem `Retry(CircuitBreaker(TimeLimiter))` fica visível e testada; os parâmetros ficam no YAML. Circuito aberto e erro de programação não são repetidos. | — |
| **Simulação em USD sem cotação válida responde 503** | O operador descobre antes de liquidar. BRL nunca consulta câmbio, e vencimento inválido é checado antes (422, não 503). | — |
| **Cotação reaproveitada por 15 min, mais um job agendado** | O painel simula a cada digitação; sem isso, cada uma chamaria o provedor. O job (`fx.scheduler.*`, desligável) mantém a cotação fresca sem tráfego, evita o 503 de manhã e usa o mesmo `FxRateService`. Custo: chama o provedor sem uso, até 96 linhas por dia. | Com provedor pago ou com limite de chamadas. |
| **Cotação manual: sem vigência futura e sem alteração** | Uma cotação agendada ficaria invisível até lá. Correção é uma nova cotação posterior; mesma vigência dá 409. | Se a mesa pedir cotações agendadas. |
| **Simulação é `POST` com 200; `POST /fx-rates` é 201 sem `Location`** | A simulação recebe corpo e não cria recurso. Não existe `GET` por id, então o `Location` levaria a um 404. | Se surgir `GET` por id. |
| **Taxa base só leitura** (seed) | O enunciado não pede manutenção, e a liquidação grava o valor usado. | Se o comitê (Q3) precisar alterar. |
| **Horários: API em Brasília sem offset, banco em `timestamptz`** | O enunciado não define o fuso. O Brasil não tem horário de verão, e o `GET` pode ser colado no `POST`. Só a borda converte (`America/Sao_Paulo`); D+0 e vencimento são datas de São Paulo (P1). Entrada com `Z` ou offset dá 400, porque o Jackson descartaria o `Z` e erraria 3 h. Logs ficam em UTC (etapa 7). Custo: a string não carrega o fuso. | Se houver outros fusos ou o horário de verão voltar. |
| **Par guardado como USD/BRL** (`rate` = reais por dólar) | Convenção de mercado. O enunciado escreve "USD→BRL" no texto e "BRL/USD" no cabeçalho, mas 5,4321 só faz sentido como reais por dólar. Guardar 1 ÷ 5,4321 perderia precisão e poderia quebrar o C3, que manda usar a taxa informada. Conversão: BRL ÷ taxa = USD. | Se entrar outro par. |

## Etapa 5 — Cadastro e liquidação

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Lote item a item, sem transação única** | Um título ruim não pode travar o pagamento dos outros cedentes (P9). Cada item usa a mesma liquidação unitária, e o erro vira o status e o problema daquele item. Responde 200 se tudo deu certo e **207** se algum foi recusado: um 200 esconderia a falha parcial, e um 4xx contradiria os itens que foram liquidados. | Se a mesa quiser tudo-ou-nada (Q8). |
| **Lote de no máximo 100 itens (decisão nossa); chave de cada item derivada** (`<lote>/<recebível>`) | O enunciado não fixa o tamanho: 100 é o limite que definimos. O lote roda em sequência numa requisição, então sem teto ela seguraria uma thread por minutos. Medido (local, Postgres real): 100 itens levam de 0,2 a 0,3 s. Pela configuração, com o câmbio fora os primeiros itens em USD esperam até 6,6 s cada até o circuito abrir. A chave derivada torna o reenvio idempotente item a item e nunca colide com a chave de uma liquidação unitária. Lote inválido é recusado inteiro, antes de liquidar qualquer item. | Lotes maiores (um borderô inteiro): aceitar e responder 202 com consulta de andamento (evolução assíncrona, etapa 10). |
| **`Idempotency-Key` obrigatória, em formato UUID** | Sem login, a chave é global entre operadores; uma chave como `1` colidiria. Guardada na forma canônica (minúsculas). | Com autenticação: escopo da chave por usuário. |
| **Chaves de idempotência sem expiração** | Cerca de 150 bytes por liquidação. O replay fica perfeito para sempre, e a chave mostra qual requisição criou cada liquidação. A proteção contra pagar duas vezes não depende dela (status, `@Version` e `UNIQUE(receivable_id)`): sem a chave, um retry tardio receberia 409, nunca um pagamento duplicado. | Com volume alto: expirar em N dias (o trigger passaria a permitir DELETE só das chaves mais antigas que N). |
| **Pedido simultâneo com a mesma chave espera e recebe 200** | Um segundo pedido com a mesma chave espera o primeiro terminar (o lock da linha e o `UNIQUE` fazem isso). Depois, ele lê a chave já gravada e devolve a liquidação original, com 200. **Descartado:** responder 409 enquanto o primeiro pedido está em andamento (estilo Stripe). Isso evitaria precificar duas vezes, mas exigiria um estado "em processamento" e uma limpeza de chaves órfãs. **Custo aceito:** os dois pedidos calculam o preço, mas só um grava. | Se a precificação ficar cara. |
| **Sem prazo de espera pelo lock do recebível** (limite conhecido) | O Postgres espera para sempre por padrão (`lock_timeout` = 0): uma sessão externa com transação aberta sobre um recebível faria a liquidação esperar sem fim. As transações da aplicação duram milissegundos, então o risco só existe com acesso direto ao banco, e fechá-lo em código acrescentaria mais mecanismo do que ele justifica. | Com acesso direto ao banco em produção: `SET lock_timeout` na conexão (`connection-init-sql` do Hikari), uma linha de configuração. |
| **Sem retenção nem arquivamento de liquidações** | É registro de auditoria, e o prazo de guarda é regra de compliance (Q11). As linhas são pequenas e o volume não pede nada agora. | Com volume: particionar `settlements` por mês em `settled_at` e arquivar com `DETACH PARTITION`. O `UNIQUE(receivable_id)` terá que mudar, porque em tabela particionada a unicidade inclui a chave de partição. |
| **Sem estorno** | O enunciado diz que alterar uma liquidação não é operação do sistema. Corrigir seria um lançamento reverso, e prazo e aprovação dependem do negócio (Q10). | Quando a Q10 for respondida. |
| **Origem do câmbio lida por join**, sem coluna no snapshot | A cotação gravada nunca muda nem é apagada, então `fx_rate_id` basta; evita uma migration que mexeria no CHECK do câmbio. Custo: a leitura da liquidação consulta `fx_rates` (subselect pela chave primária). | Se o extrato (etapa 6) filtrar por origem em volume. |
| **Vencimento de hoje ou do passado recusado já no cadastro (422)** | A liquidação é em D+0, então esse título nunca poderia ser liquidado. A regra vale no cadastro; um título que vence depois de cadastrado recebe 422 na liquidação. | — |

## Etapa 6 — Extrato

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **SQL nativo (`JdbcClient`) só no extrato, sem service** | É o diferencial que o enunciado cita para relatórios. O `WHERE` junta trechos fixos com parâmetros nomeados (nada concatenado), e o enum exige `CAST` (etapa 2). Descartado: `(:x IS NULL OR col = :x)`, que força plano genérico. O controller chama a porta direto (atalho de duas camadas) e total e página rodam em `REPEATABLE READ`, para não divergirem. | Se o extrato ganhar regra de negócio. |
| **A coleção devolve o mesmo `SettlementResponse` do `GET /settlements/{id}`** | Um só formato, sem DTO extra. O nome do cedente o frontend resolve pelo `assignorId` com `GET /assignors`. Descartado: DTO próprio do grid com `assignorName` por join. | Se o grid precisar de campos que não são da liquidação. |
| **Filtros opcionais e paginação offset** (`page`/`size`) | O operador vê tudo antes de filtrar, e o grid precisa do total de páginas. Limites: sem período, o `COUNT` percorre todas as linhas que batem; páginas fundas custam mais, e liquidação nova desloca as páginas já vistas. | Com milhões de linhas: período máximo (ex.: 90 dias) e paginação por cursor (`settled_at`, `id`). |
| **Sem totais agregados** | O enunciado pede filtros e paginação. Somar BRL com USD seria erro, e agrupar por moeda seria escopo extra. | Se a mesa pedir o fechamento do período. |

## Etapa 7 — Observabilidade

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Câmbio sem contador próprio: reusa as métricas do Resilience4j** | O circuit breaker já publica chamadas por resultado (`successful`, `failed`, `ignored`), as recusadas com o circuito aberto e o estado. Um `fx_provider_calls{outcome}` nosso duplicaria isso. O SPEC foi ajustado. | Se precisar de um resultado que o Resilience4j não distingue. |
| **Duas métricas de negócio:** `settlements_total{currency,type}` e `pricing_duration` | É o que o enunciado pede (liquidações por minuto e latência do motor). O contador sobe só depois do commit: replay idempotente e corrida perdida não contam, senão um retry inflaria o painel. O timer mede só o cálculo, sem a leitura da taxa nem a ida ao câmbio. | Se a mesa pedir valor liquidado (soma em BRL e USD), que exige tratar moedas à parte. |
| **Micrometer direto nos services**, sem porta nem adapter | É só a API de métricas; uma porta seria camada sem uso. É a concessão à arquitetura hexagonal, e os testes usam `SimpleMeterRegistry`. | Se a aplicação trocar de biblioteca de métricas. |
| **Logs sempre JSON, formato ECS nativo do Spring Boot** | Sem dependência nem XML do Logback, e o mesmo formato no teste, no IDE e no Compose. Escolhido em vez do `logstash` porque o ECS escreve o instante em UTC (`Z`); o `logstash` usa o fuso da máquina. Custo: rodar no IDE fica menos legível. | Se a leitura local incomodar: perfil só com texto. |
| **`correlationId` por requisição, aceito do cliente só se for UUID** | Liga todas as linhas de uma requisição e volta no header `X-Correlation-Id`. Texto livre do cliente entraria no log (linhas falsas, valores enormes), então vira um UUID novo. | Se houver outros serviços: propagar o id nas chamadas. |
| **Limite: o `correlationId` não aparece nos logs da chamada ao câmbio** | A chamada ao provedor roda numa thread virtual própria (timeout do Resilience4j), e o MDC é da thread da requisição. O log de sucesso ou falha da liquidação, na thread da requisição, traz o id. | Se esses logs precisarem do id: propagar o MDC ao executor. |
| **Dashboard do Grafana provisionado, com 4 visualizações** | Liquidações por minuto, p95 da precificação contra a meta de 50 ms, chamadas ao câmbio e estado do circuito. Vem do repositório, sem importar à mão. Os nomes das séries foram conferidos no `/actuator/prometheus` real. | Se surgirem outros fluxos a acompanhar. |
| **Sem tracing distribuído, alertas nem agregação de logs** | Há um só serviço, então o `correlationId` basta; alertas e Loki/ELK pedem infraestrutura que o enunciado não cobra. | Com mais de um serviço ou plantão real. |

## Etapa 8 — Frontend

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Lote nos pendentes: uma moeda por lote, sem total na confirmação** | A API aceita moeda por item, mas a mesa paga um borderô numa moeda; um seletor por linha só acrescentaria estado. A confirmação lista os títulos sem somar nada, porque o front não faz conta com dinheiro, e o valor pago de cada item só existe depois que a API liquida. A seleção sobrevive à troca de página e para em 100 (o teto do lote); "selecionar todos" pega os 100 pendentes mais recentes. Reenvio: só os itens com falha transitória (5xx), com a mesma chave de lote; 404/409/422 são definitivos. | Se a mesa precisar de moedas diferentes no mesmo lote, ou de um total previsto (exigiria a API simular o lote). |
| **Listas renderizadas no cliente, sem busca de dados no servidor (SSR)** | As telas são uma mesa interna, sem SEO, e filtro, paginação, seleção em lote e reenvio já dependem de estado no cliente. Buscar no servidor criaria um segundo caminho até a API (URL interna do Docker, repasse de cabeçalhos como `Idempotency-Key`). **Não é uma decisão de segurança:** não há login nem segredo a esconder. Custo: o primeiro HTML vem sem a tabela. | Com autenticação: um BFF no Next guarda o token no servidor. Se a espera incomodar: prefetch da página inicial no Server Component. |

## Etapa 9 — CI

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Sem lint de backend: só build e testes (`./mvnw verify`)** | O `pom.xml` não tem formatador, e adicionar um exigiria reformatar todo o Java só para o CI passar. Os testes já seguram o comportamento; o frontend mantém lint, tipos e formatação. | Se o estilo do Java divergir: Spotless com `spotless:check`. |
| **O job `docker` só constrói as imagens, sem subir os containers** | Pega Dockerfile e `COPY` quebrados; subir o Compose e checar o health seria mais lento e frágil, e a API já é testada contra Postgres real pelo Testcontainers. | Se surgir bug que só aparece com os containers rodando. |

## Etapa 10 — Entrega e documentação

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Liquidação síncrona, sem broker nem fila** | O operador precisa da resposta na hora (200, 409 ou 422), a idempotência e o ACID cabem numa transação e o cálculo é local. Um broker traria consistência eventual e um consumidor para operar, sem problema que o justifique neste volume. Fica documentado, não implementado. | Quando o volume ou um consumidor externo exigir: outbox, consumidores particionados por recebível e idempotência por `messageId`. |
| **C4 só nos níveis 1 e 2, em `flowchart` do Mermaid** | É o que o enunciado pede. A sintaxe `C4Context` do Mermaid ainda é experimental e posiciona mal as caixas; o `flowchart` com as convenções do C4 renderiza no GitHub sem imagem para manter. Componentes e código já estão no `CLAUDE.md` e no `er.md`. | Se o Mermaid estabilizar a sintaxe C4. |
| **Demo como GIF versionado no repositório (2,7 MB) e Swagger como print** | Quem avalia vê o fluxo sem subir nada. Custo: binário no histórico do Git para sempre, e ele envelhece se a tela mudar. Um vídeo externo ficaria fora do repositório, mas poderia sumir. | Se a tela mudar muito: regravar, ou trocar por um link. |
| **`REVIEW.md` com tabela e texto só nos itens críticos** | Os 12 problemas cabem numa linha cada (impacto e correção); só os 4 de maior severidade ganharam parágrafo. Priorizar é o que o exercício avalia. | — |
| **Limite conhecido: o painel "Liquidações por minuto" não mostra a primeira liquidação de cada moeda e tipo** | O contador `settlements_total` só nasce na primeira liquidação, já valendo 1, e o `rate()` mede o aumento entre duas coletas. Medido: as 4 primeiras liquidações apareceram como 0 e as 4 seguintes como 1,3 a 2,6 por minuto. Com o sistema em uso contínuo isso some no ruído; numa demo logo após subir, a primeira fica invisível. Os painéis também ficam em "No data" até o primeiro uso, pelo mesmo motivo. Correção conhecida: registrar as 4 combinações de moeda e tipo em zero na subida da API (`fix(observability)`). | Antes da defesa, se sobrar tempo. |
