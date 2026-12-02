# Decisões e cortes

O que foi deliberadamente cortado ou simplificado, e por quê. Atualizado quando a decisão acontece, não no fim.

## Etapa 2 — Scaffold e esquema

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Sem coluna `settled_by`** | Sem autenticação no escopo, o valor seria sempre o mesmo. A auditoria já grava valores, câmbio e timestamps. | Quando houver login. |
| **Cedentes só por seed**, sem CRUD | O enunciado não pede cadastro. Três cedentes fictícios bastam. | Se precisar de cadastro: `POST /assignors` com validação de CNPJ. |
| **Sem cotação de câmbio no seed** | Uma cotação fixa ficaria velha (> 4 h) e travaria o pagamento em USD. Ela vem do mock ou do endpoint manual. | — |
| **Sem retenção de `fx_rates`** | Uma linha por janela de 15 min (~35 mil por ano), irrelevante. Cotações usadas em liquidações não podem ser apagadas. | Com volume real: job de limpeza. |
| **PostgreSQL 18, não 19** | A 19.0 é a primeira versão da linha; a 18 já foi validada com Flyway e Testcontainers. | Na primeira manutenção da 19. |
| **Enum nativo do Postgres** | A lista fica definida uma vez e o banco recusa o resto. Custo: mudar um valor exige recriar o tipo, e SQL nativo precisa de `CAST(:x AS currency)` (o extrato vai precisar). Descartado: `VARCHAR` + `CHECK`. | Se as moedas mudarem com frequência. |
| **Moedas só BRL e USD** (P13) | Moeda nova exige `ALTER TYPE`, o enum Java, um provedor e o `CHECK` de câmbio. | Se entrarem mais moedas. |
| **Entidades JPA, services e trigger adiados** | Cada um entra na etapa em que é usado e testado. | — |

## Etapa 3 — Motor de precificação

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Só domínio**, sem bean nem endpoint | Motor em Java puro, testado em milissegundos. A simulação entrou na etapa 4, já com USD. | Feito na etapa 4. |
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
| **Lote de no máximo 100 itens (decisão nossa); chave de cada item derivada** (`<lote>/<recebível>`) | O enunciado não fixa o tamanho do lote: 100 é o limite que definimos, e a mesa pode pedir outro. O lote roda em sequência dentro de uma requisição, então sem teto ela seguraria uma thread por minutos. Medido (local, Docker, Postgres real): 100 itens levam de 0,2 a 0,3 s (2 a 3 ms por item), em BRL e em USD com a cotação já gravada; a primeira rodada, com a JVM fria, levou de 0,4 a 0,5 s. O pior caso, com o provedor de câmbio fora, não foi medido: pela configuração, os primeiros itens em USD esperam até 6,6 s cada até o circuito abrir, e depois falham em milissegundos. A chave derivada torna o reenvio do lote idempotente item a item e nunca colide com a chave de uma liquidação unitária (UUID puro). Lote inválido é recusado inteiro, antes de liquidar qualquer item. | Se a mesa precisar de lotes maiores. Lotes de milhares (um borderô inteiro): aceitar e responder 202 com consulta de andamento (evolução assíncrona, etapa 10). |
| **`Idempotency-Key` obrigatória, em formato UUID** | Sem login, a chave é global entre operadores; uma chave como `1` colidiria. Guardada na forma canônica (minúsculas). | Com autenticação: escopo da chave por usuário. |
| **Chaves de idempotência sem expiração** | Cerca de 150 bytes por liquidação. O replay fica perfeito para sempre, e a chave mostra qual requisição criou cada liquidação. A proteção contra pagar duas vezes não depende dela (status, `@Version` e `UNIQUE(receivable_id)`): sem a chave, um retry tardio receberia 409, nunca um pagamento duplicado. | Com volume alto: expirar em N dias (o trigger passaria a permitir DELETE só das chaves mais antigas que N). |
| **Pedido simultâneo com a mesma chave espera e recebe 200** | Todo conflito (lock da linha, `UNIQUE`, chave primária da chave) só falha depois que a outra transação termina, então a releitura da chave vê o resultado final. Descartado: gravar a chave como "em processamento" e responder 409 (estilo Stripe), que evita precificar duas vezes mas exige estado intermediário e limpeza de chave órfã. Custo aceito: os dois pedidos precificam. | Se a precificação ficar cara. |
| **Câmbio buscado antes e fora da transação (ACID)** | Recebível, liquidação e chave entram juntos ou nenhum. A chamada de rede pode levar até 6,6 s; dentro da transação, seguraria lock e conexão. A cotação do mock se confirma sozinha: é dado de referência válido, e se a liquidação falhar depois só sobra uma cotação útil para as próximas. A versão do recebível lida antes do câmbio é a conferida no UPDATE, então o lock otimista cobre ler, precificar e gravar. Isolamento READ COMMITTED (padrão do Postgres): SERIALIZABLE daria abortos sem ganho, porque o conflito é sempre na mesma linha. | Se surgirem conflitos entre linhas diferentes. |
| **Sem prazo de espera pelo lock do recebível** (limite conhecido) | O Postgres espera para sempre por padrão (`lock_timeout` = 0). Uma sessão externa com transação aberta sobre um recebível faria a liquidação esperar sem fim, e num lote os itens seguintes esperariam junto. As transações da aplicação duram milissegundos, então o risco só existe com acesso direto ao banco. Fechá-lo com código (prazo por transação, exceção nova e mapeamento para 409) acrescentaria mais mecanismo do que o risco justifica. | Com acesso direto ao banco em produção: `SET lock_timeout` na conexão (`connection-init-sql` do Hikari), uma linha de configuração. |
| **Triggers também em `idempotency_keys` e contra TRUNCATE** | Apagar a chave permitiria liquidar de novo com a mesma requisição, e o TRUNCATE não dispara trigger de linha. Limite: o dono do esquema ou um superusuário desliga triggers (a limpeza entre testes faz isso com `SET LOCAL session_replication_role = replica`). A defesa contra ele é privilégio e auditoria do banco. | Com papel da aplicação separado do dono do esquema. |
| **Sem retenção nem arquivamento de liquidações** | É registro de auditoria, e o prazo de guarda é regra de compliance (Q11). As linhas são pequenas e o volume não pede nada agora. | Com volume: particionar `settlements` por mês em `settled_at` e arquivar com `DETACH PARTITION`. O `UNIQUE(receivable_id)` terá que mudar, porque em tabela particionada a unicidade inclui a chave de partição. |
| **Sem estorno** | O enunciado diz que alterar uma liquidação não é operação do sistema. Corrigir seria um lançamento reverso, e prazo e aprovação dependem do negócio (Q10). | Quando a Q10 for respondida. |
| **Origem do câmbio lida por join**, sem coluna no snapshot | A cotação gravada nunca muda nem é apagada, então `fx_rate_id` basta; evita uma migration que mexeria no CHECK do câmbio. Custo: a leitura da liquidação consulta `fx_rates` (subselect pela chave primária). | Se o extrato (etapa 6) filtrar por origem em volume. |
| **Corpo da liquidação só com `receivableId` e moeda** | Valor, prazo, taxas e câmbio são calculados no servidor na hora; aceitar valor do cliente permitiria pagar o que a tela mostrou, e não o que vale agora. | — |
| **Sem chave natural do título** | O enunciado não traz número da duplicata ou do cheque, então cadastrar o mesmo título duas vezes cria dois recebíveis. | Com o número do título: `UNIQUE(cedente, número)`. |
| **Vencimento de hoje ou do passado recusado já no cadastro (422)** | A liquidação é em D+0, então esse título nunca poderia ser liquidado. A regra vale no cadastro; um título que vence depois de cadastrado recebe 422 na liquidação. | — |

## Etapa 6 — Extrato

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **SQL nativo (`JdbcClient`) só no extrato, sem service** | É o diferencial que o enunciado cita para relatórios. O `WHERE` junta trechos fixos com parâmetros nomeados (nada concatenado), e o enum exige `CAST` (etapa 2). Descartado: `(:x IS NULL OR col = :x)`, que força plano genérico. O controller chama a porta direto (atalho de duas camadas) e total e página rodam em `REPEATABLE READ`, para não divergirem. | Se o extrato ganhar regra de negócio. |
| **A coleção devolve o mesmo `SettlementResponse` do `GET /settlements/{id}`** | Um só formato, sem DTO extra. O nome do cedente o frontend resolve pelo `assignorId` com `GET /assignors`. Descartado: DTO próprio do grid com `assignorName` por join. | Se o grid precisar de campos que não são da liquidação. |
| **Filtros opcionais e paginação offset** (`page`/`size`) | O operador vê tudo antes de filtrar, e o grid precisa do total de páginas. Limites: sem período, o `COUNT` percorre todas as linhas que batem; páginas fundas custam mais, e liquidação nova desloca as páginas já vistas. | Com milhões de linhas: período máximo (ex.: 90 dias) e paginação por cursor (`settled_at`, `id`). |
| **Sem totais agregados** | O enunciado pede filtros e paginação. Somar BRL com USD seria erro, e agrupar por moeda seria escopo extra. | Se a mesa pedir o fechamento do período. |
| **Sem critério de volume (100 mil liquidações) e sem medição** | O número era nosso, não do enunciado, e saiu do SPEC. Os índices da V1 continuam, mas **não medi nem rodei `EXPLAIN`**. O comentário da V1 que cita o número não foi editado, para não mudar o checksum do Flyway. | Antes de afirmar desempenho: gerar volume e usar `EXPLAIN ANALYZE`. |

## Etapa 7 — Observabilidade

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Câmbio sem contador próprio: reusa as métricas do Resilience4j** | O circuit breaker já publica chamadas por resultado (`successful`, `failed`, `ignored`), as recusadas com o circuito aberto e o estado. Um `fx_provider_calls{outcome}` nosso duplicaria isso. O SPEC foi ajustado. | Se precisar de um resultado que o Resilience4j não distingue. |
| **Duas métricas de negócio:** `settlements_total{currency,type}` e `pricing_duration` | É o que o enunciado pede (liquidações por minuto e latência do motor). O contador sobe só depois do commit: replay idempotente e corrida perdida não contam, senão um retry inflaria o painel. O timer mede só o cálculo, sem a leitura da taxa nem a ida ao câmbio. | Se a mesa pedir valor liquidado (soma em BRL e USD), que exige tratar moedas à parte. |
| **Micrometer direto nos services**, sem porta nem adapter | É só a API de métricas; uma porta seria camada sem uso. É a concessão à arquitetura hexagonal, e os testes usam `SimpleMeterRegistry`. | Se a aplicação trocar de biblioteca de métricas. |
| **Logs sempre JSON, formato ECS nativo do Spring Boot** | Sem dependência nem XML do Logback, e o mesmo formato no teste, no IDE e no Compose. Escolhido em vez do `logstash` porque o ECS escreve o instante em UTC (`Z`); o `logstash` usa o fuso da máquina. Custo: rodar no IDE fica menos legível. | Se a leitura local incomodar: perfil só com texto. |
| **Logs em UTC, não em Brasília** | O banco guarda `timestamptz` normalizado em UTC; só a borda da API converte para Brasília. Log, Postgres, Prometheus e Grafana ficam alinhados sem conversão. | Se o operador passar a ler o log direto. |
| **`correlationId` por requisição, aceito do cliente só se for UUID** | Liga todas as linhas de uma requisição e volta no header `X-Correlation-Id`. Texto livre do cliente entraria no log (linhas falsas, valores enormes), então vira um UUID novo. | Se houver outros serviços: propagar o id nas chamadas. |
| **Limite: o `correlationId` não aparece nos logs da chamada ao câmbio** | A chamada ao provedor roda numa thread virtual própria (timeout do Resilience4j), e o MDC é da thread da requisição. O log de sucesso ou falha da liquidação, na thread da requisição, traz o id. | Se esses logs precisarem do id: propagar o MDC ao executor. |
| **Dashboard do Grafana provisionado, 4 painéis** | Liquidações por minuto, p95 da precificação contra a meta de 50 ms, chamadas ao câmbio e estado do circuito. Vem do repositório, sem importar à mão. Os nomes das séries foram conferidos no `/actuator/prometheus` real. | Se surgirem outros fluxos a acompanhar. |
| **Sem tracing distribuído, alertas nem agregação de logs** | Há um só serviço, então o `correlationId` basta; alertas e Loki/ELK pedem infraestrutura que o enunciado não cobra. | Com mais de um serviço ou plantão real. |
| **`SimulationService` renomeado para `PricingService`** | Calcula o preço para dois clientes: a simulação do operador e a liquidação. O nome antigo sugeria que a liquidação dependia da simulação. A camada HTTP manteve os nomes (`SimulationRequest`/`Response`) para não mudar os schemas do Swagger. | — |

## Etapa 8 — Frontend

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Lote nos pendentes: uma moeda por lote, sem total na confirmação** | A API aceita moeda por item, mas a mesa paga um borderô numa moeda; um seletor por linha só acrescentaria estado. A confirmação lista os títulos sem somar nada, porque o front não faz conta com dinheiro, e o valor pago de cada item só existe depois que a API liquida. A seleção sobrevive à troca de página e para em 100 (o teto do lote); "selecionar todos" pega os 100 pendentes mais recentes. Reenvio: só os itens com falha transitória (5xx), com a mesma chave de lote; 404/409/422 são definitivos. | Se a mesa precisar de moedas diferentes no mesmo lote, ou de um total previsto (exigiria a API simular o lote). |
| **Listas renderizadas no cliente, sem busca de dados no servidor (SSR)** | O Next entra no roteamento, no layout em Server Components, nas fontes e no build `standalone`; os dados das listas vêm do navegador com React Query. As telas são uma mesa interna, sem SEO, e filtro, paginação, seleção em lote e reenvio dos recusados já dependem de estado no cliente. Leitura e escrita saem pelo mesmo cliente HTTP: buscar no servidor criaria um segundo caminho até a API (URL interna do Docker, repasse de cabeçalhos como `Idempotency-Key`). **Não é uma decisão de segurança:** não há login nem segredo a esconder, os dados são fictícios e a API já é exposta com CORS; as mutações continuariam saindo do navegador de qualquer jeito. Custo: o primeiro HTML vem sem a tabela, que aparece depois do carregamento. | Quando entrar autenticação: um BFF no Next guarda o token no servidor e tira a API da rede pública. Se a espera da primeira página incomodar: prefetch da página inicial no Server Component, hidratada no React Query. |

## Etapa 9 — CI

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Sem lint de backend: só build e testes (`./mvnw verify`)** | O `pom.xml` não tem formatador, e adicionar um exigiria reformatar todo o Java só para o CI passar. Os testes já seguram o comportamento; o frontend mantém lint, tipos e formatação. | Se o estilo do Java divergir: Spotless com `spotless:check`. |
| **O job `docker` só constrói as imagens, sem subir os containers** | Pega Dockerfile e `COPY` quebrados; subir o Compose e checar o health seria mais lento e frágil, e a API já é testada contra Postgres real pelo Testcontainers. | Se surgir bug que só aparece com os containers rodando. |
