# Uso de IA

Registro da colaboração com IA (Claude Code), escrito durante o trabalho e não reconstruído no fim. Cada etapa registra: o plano dado à IA, o que ela gerou, o que eu revisei e **os erros dela, com como foram detectados**.

## Como trabalho com a IA

- **Spec antes de código.** O `SPEC.md` e o `CLAUDE.md` são o contrato. A IA lê os dois antes de qualquer tarefa, e uma divergência entre código e spec é resolvida a favor da spec.
- **Plano aprovado antes de codar.** Em cada etapa a IA propõe um plano (esquema, arquivos, testes, verificação), eu questiono e só então ela implementa.
- **Revisão commit a commit.** A IA implementa um passo do plano por vez e para: mostra o que mudou, o resultado dos testes e a mensagem de commit sugerida, e só commita quando eu digo "pode commitar". Cada revisão fica pequena e o histórico legível; o `git log` da etapa 8 mostra commits de uma ideia cada.
- **Versões nunca de memória.** Dependências e imagens são conferidas na documentação atual (context7), no `start.spring.io` e no Maven Central/Docker Hub.
- **Verificação executável.** "Pronto" significa build, testes e Compose rodando, com a saída mostrada.

## O que não deleguei

- **As premissas do SPEC** (prazo em dias corridos ÷ 30, câmbio vigente na liquidação, janela de 4 h, HALF_EVEN só no fim). A IA levantou opções; a escolha e a defesa são minhas.
- **A política de precisão** (`BigDecimal` + `DECIMAL128`, `NUMERIC` no banco, string no JSON).
- **Os cortes de escopo** registrados no `DECISIONS.md`.
- **A conferência dos golden cases**: os valores esperados vêm do enunciado, nunca de um cálculo da IA.

## Etapa 2 — Scaffold e esquema

### Plano dado à IA (resumo)
Projeto Spring em `api/`, Compose com `postgres`, `api`, `prometheus` e `grafana`, migration V1 com as 6 tabelas do SPEC (tipos do §3, CHECKs, UNIQUE de liquidação, `version` para optimistic lock, índices do extrato), seed de taxa base e cedentes, diagrama ER e testes que provam o esquema contra um Postgres real. Sem entidades nem services: esses entram nas etapas em que são testados.

### Versões e fontes

| Item | Versão | Fonte |
|---|---|---|
| Spring Boot | 4.2.0 | `start.spring.io/metadata/client` (versão estável padrão) |
| Java | 25 (LTS) | instalado localmente (Temurin 25.0.4); gerado pelo `start.spring.io` |
| springdoc-openapi | 3.2.1 | Maven Central: o pai da 3.2.1 é o Boot 4.2.0 |
| Testcontainers | 2.x, via BOM do Boot | `start.spring.io` |
| PostgreSQL | `postgres:18-alpine` | Docker Hub (a 19.0 existe; a escolha da 18 está no `DECISIONS.md`) |
| Prometheus / Grafana | `prom/prometheus:v3.16.0` / `grafana/grafana:13.3.2` | Docker Hub (tags conferidas) |
| JDK/JRE nas imagens | `eclipse-temurin:25-jdk` / `25-jre-alpine` | Docker Hub (tags conferidas) |

### O que a IA gerou
Esqueleto via `start.spring.io`, ajustes do `pom.xml`, `application.yml`, migrações V1 e V2, `Dockerfile`, `docker-compose.yml`, configuração do Prometheus e do Grafana, `SchemaIntegrationTest`, `docs/er.md` e este registro.

### Erros da IA e como foram detectados

1. **Design de `fx_rates` com crescimento sem limite (detectado na minha revisão do plano).** A IA propôs que cada liquidação em USD consultasse o provedor e gravasse uma cotação nova. Perguntei se a tabela cresceria para sempre: sim, uma linha por liquidação. A correção, registrada no plano para a etapa 4, foi o mock publicar em janelas de 15 min, o provedor só ser chamado quando a cotação gravada é de uma janela anterior, e a gravação usar `ON CONFLICT DO NOTHING` sobre a `UNIQUE (base, quote, valid_from)`.
2. **Teste do `/actuator/prometheus` falhou com 404 (detectado pelo próprio teste).** A IA supôs que o endpoint estaria exposto no `@SpringBootTest`, mas o Boot não liga exportadores de métricas em testes. A documentação (context7) confirmou o comportamento; a correção foi `@AutoConfigureMetrics` no teste. A configuração de produção estava certa: o Compose expôs o endpoint e o Prometheus fez o scrape (`up = 1`).
3. **Cliente HTTP de teste do Boot 3 (detectado antes de compilar, na consulta à documentação).** A primeira versão do teste usava `TestRestTemplate` sem o módulo que o Boot 4 exige. Troquei por `RestTestClient` + `spring-boot-resttestclient`, como mostra a documentação do Boot 4.
4. **`fx_rates` sem restrição de moedas (detectado na minha revisão do esquema).** A IA pôs CHECK de `BRL`/`USD` em `settlements.payment_currency`, mas em `fx_rates` só `base <> quote`: o banco aceitaria `EUR→JPY` ou `abc`. Perguntei por que não havia a mesma validação. A correção intermediária foi um CHECK de conjunto, com teste que prova a recusa de `EUR`. Na conversa, a IA chegou a propor travar o par em `USD→BRL`; descartei porque as moedas são gravadas pelo próprio sistema.
5. **Afirmação imprecisa sobre o CHECK do câmbio (detectada ao ser questionada).** A IA disse que o `ck_settlements_fx_matches_currency` "falharia em silêncio" ao entrar uma moeda nova. Na verdade o banco recusaria a liquidação, com o nome do constraint na mensagem (falha alta, só um lugar a mais para editar). Corrigido na conversa antes de qualquer decisão se apoiar nisso.
6. **Troca de `CHECK` por enum nativo (decisão minha, contra a recomendação inicial da IA).** A IA defendeu `VARCHAR` + `CHECK` e não pôs a escolha em discussão no plano; só a expliquei depois, quando perguntei. Pesei os dois lados e escolhi o enum nativo: a lista fica definida uma vez. A IA converteu `currency`, `receivable_type`, `receivable_status` e `fx_rate_source`. O custo apareceu no teste: **sem `CAST(:currency AS currency)`, o `INSERT` falha com `BadSqlGrammarException`**, porque o driver envia o parâmetro como `varchar`. Confirmei removendo o `CAST` (2 testes falham) e restaurando. A IA tinha acrescentado o `CAST` de forma preventiva; só registro como verificado porque rodei sem ele. Consequência para a etapa 6 (extrato): todo parâmetro enum no `JdbcClient` precisa do `CAST`; o custo está no `DECISIONS.md`.

### Revisado ou corrigido no código gerado
- O `start.spring.io` gerou o Testcontainers com `postgres:latest`; fixado em `postgres:18-alpine`, a mesma imagem do Compose (testes reproduzíveis).
- Os CNPJs do seed tiveram os dígitos verificadores calculados e conferidos (`11.222.333/0001-81` é o CNPJ de teste clássico).

### Verificação executada
- `./mvnw verify`: 6 testes passaram (`SchemaIntegrationTest`, Postgres real via Testcontainers): tabelas criadas pelo Flyway, seed (base 0,01 e 3 cedentes), CHECK de câmbio rejeitando USD sem cotação e BRL com cotação, enum recusando `EUR` em `fx_rates`, `/actuator/prometheus` com 200.
- `docker compose up --build`: `postgres` e `api` ficaram `healthy`. `/actuator/health` = `UP`, Swagger UI e `/v3/api-docs` = 200, target `api` do Prometheus `up`, datasource do Grafana "Successfully queried the Prometheus API", `\dt` com as 6 tabelas + `flyway_schema_history`.

## Etapa 3 — Motor de precificação

### Plano dado à IA (resumo)
Só o domínio, em Java puro: `Money` e `Currency`, `ExchangeRate`, `Term` e `TermConvention` (dias corridos ÷ 30), `exp`/`ln` próprios em `DECIMAL128`, uma `PricingStrategy` por tipo e o `PricingEngine`. Testes de C1 a C3 e das bordas do SPEC. A simulação pela API ficou para a etapa 4 (decisão minha, para não fazer duas vezes).

### Oráculo dos valores esperados
- **C1 a C3:** valores do enunciado, sem cálculo nosso.
- **Bordas de 1 e 31 dias:** valores do SPEC, recalculados pela IA com `decimal` do Python (34 dígitos), uma implementação independente do código Java. **45 dias (R$ 96.363,86):** a IA calculou por três caminhos que concordam até a 30ª casa: Python `decimal`, `bc` com `e(n·l(x))` e `bc` sem exp/ln, usando `1,025^1,5 = 1,025 × √1,025`. **Conferi o valor por conta própria**, fora da IA, antes de integrar a etapa.

### Erros da IA e como foram detectados
1. **Testes e implementação escritos no mesmo passo (detectado pela própria IA ao rodar a suíte).** O plano dizia "testes primeiro", mas a IA gerou os testes e o código antes da primeira execução. Tudo passou de primeira, então nenhum teste tinha sido visto falhando. A correção foi inserir defeitos de propósito: com `HALF_UP` no lugar de `HALF_EVEN`, 2 testes do `MoneyTest` falham; com o prazo fracionário truncado em meses inteiros, os 3 testes de 1, 31 e 45 dias falham. Os dois defeitos foram revertidos.
2. **Lição do item anterior:** com `HALF_UP`, **os golden cases continuaram passando**, porque nenhum deles cai num empate exato. Golden cases sozinhos não provam a política de arredondamento; quem prova é o teste de empate no `Money`.

### Verificação executada
- `./mvnw verify`: 44 testes, 0 falhas (38 de domínio, sem contexto Spring, e os 6 do `SchemaIntegrationTest` com Postgres via Testcontainers).
- Nenhum `double`/`float` em `src/main`; nenhum import de Spring ou Jakarta em `domain`.

## Etapa 4 — Câmbio e simulação

### Plano dado à IA (resumo)
Cotações com vigência, porta `FxRateProvider` com mock em processo (falhas injetáveis), timeout + retry + circuit breaker, fallback para a última cotação dentro de 4 h e endpoint manual. Simulação `POST /pricing/simulations` em BRL e USD com a taxa base vigente. Como são os primeiros endpoints, entram aqui o handler global (ProblemDetail) e o Swagger. Decisões minhas no plano: mock em processo (não WireMock), 503 na simulação sem cotação e o nome genérico `fetchRate(base, quote)` na porta.

### Versões e fontes

| Item | Versão | Fonte |
|---|---|---|
| `resilience4j-spring-boot4` | 2.4.0 | context7 (o módulo existe para o Boot 4) e `maven-metadata.xml` do Maven Central (última release). O POM declara Boot 4.0.0; roda no 4.2.0 com o BOM do Boot, confirmado pelos testes e pelo Compose. |

### Erros da IA e como foram detectados
1. **Implementação divergiu de uma decisão já registrada (detectado pela própria IA ao reler este arquivo).** Na etapa 2 ficou acertado que o provedor só seria chamado quando a cotação gravada fosse de uma janela anterior. A primeira versão do `FxRateService` chamava o provedor em toda simulação USD; os testes passavam, porque nenhum cobria a regra. A correção foi o `refresh-interval` de 15 min, com um teste que conta as chamadas ao provedor. Para provar que o teste vale, retirei o atalho de propósito: o teste falhou, e voltou a passar com o código restaurado.
2. **Classe de outro módulo (detectado na compilação).** A IA usou `io.github.resilience4j.decorators.Decorators`, que fica em `resilience4j-all`, fora do starter. Em vez de mais uma dependência, a composição passou a usar `Retry.decorateCallable` e `CircuitBreaker.decorateCallable`, o que também deixou a ordem mais explícita.
3. **Job agendado nomeado `...IT` (detectado ao conferir a contagem).** Eram 79 testes e acrescentei 3 (2 do job e 1 de fiação), então esperava 82, mas a suíte mostrou 81. O Surefire só roda `*Test`, e o `FxRateRefreshJobIT` nunca executou. Renomeado para `FxRateRefreshJobWiringTest`; a contagem foi a 82. Depois retirei o `@EnableScheduling` de propósito e o teste falhou, provando que ele cobre a fiação.
4. **Causa errada para um erro intermitente (detectado ao ler o stack trace).** Um `ERROR ... Unexpected error occurred in scheduled task` apareceu em algumas rodadas da suíte, com todos os testes verdes. A IA supôs que o Testcontainers derrubava o Postgres antes de o agendador parar e adicionou `@DirtiesContext` com essa justificativa. Rodando de novo, o erro continuou em 2 de 3 rodadas; só ao capturar o stack trace apareceu a causa real: `NullPointerException` em `FxRateService.currentRate`, porque o job dispara na subida do contexto, quando o provedor falso (`@MockitoBean`) ainda não foi configurado pelo `@BeforeEach` e devolve `null`. Correção: `fx.scheduler.initial-delay` (0s em produção, 1s no teste). Não protegi o código contra `null`: um provedor real não devolve `null`, e proteger esconderia o problema do teste no código de produção. O `@DirtiesContext` ficou, com o comentário corrigido, por outro motivo (o job de 200 ms não deve continuar rodando no resto da suíte).
5. **Stub do Mockito refeito com `when(...)` (detectado pelo teste).** A base dos testes deixa o provedor lançando exceção; um teste tentou trocar o comportamento com `when(mock.fetchRate(...))`, que chama o stub anterior e lança a exceção. Corrigido com `doReturn(...).when(mock)`.

### Verificação executada
- `./mvnw verify`: 86 testes, 0 falhas (5 rodadas seguidas, sem erro de agendador no log). Os 2 últimos são o `ApiProblemContractTest`: a resposta real de erro só tem os campos do `ApiProblem`, e cada exemplo do Swagger tem esses campos e o status da resposta onde aparece. Estraguei um exemplo de propósito (status trocado e um campo inventado) e o teste falhou. Novos nesta etapa: frescor da cotação na borda de 4 h; mock determinístico por janela; composição da resiliência (timeout, retry, circuito aberto sem chamar o provedor, erro de programação sem retry); regras do `FxRateService`; `ON CONFLICT` e vigência contra Postgres real; C1 e C3 **pela API**, com os valores como string; 400/409/422/503 em ProblemDetail; enum `fx_rate_source` comparado com o Postgres.
- `docker compose up --build`:
  - Swagger lista `/pricing/simulations`, `/fx-rates` e `/fx-rates/current`;
  - simulação BRL de R$ 100.000 a 90 dias = `"92859.94"`;
  - USD com a cotação do mock e com a manual;
  - a `settlementDate` saiu no dia de São Paulo enquanto em UTC já era o dia seguinte (SPEC P1).
- Com `FX_MOCK_FAILURE_RATE=1`:
  - o circuito abriu (`resilience4j_circuitbreaker_state{state="open"} 1`);
  - com ele aberto, a resposta caiu de ~600 ms para ~9 ms;
  - a cotação manual dentro da janela foi servida como fallback.
- Job de câmbio: com o Compose de pé, o job gravou a cotação do mock sem nenhuma requisição (ver contagem em `fx_rates` e o log do ciclo).

## Etapa 5 — Cadastro e liquidação

### Plano dado à IA (resumo)
Cadastro de recebíveis (`PENDING`), liquidação unitária e em lote com `Idempotency-Key` (UUID), optimistic lock com a versão lida antes do câmbio, câmbio buscado fora da transação, trigger de imutabilidade e leituras (`GET` de recebível, de liquidação, pendentes paginados e cedentes). Decisões minhas no plano: endpoint de lote, chave UUID obrigatória, origem do câmbio por join (sem coluna nova), chaves sem expiração e um commit revisado por vez. Antes de aprovar, questionei o caso de duas requisições com a mesma chave em andamento; a resposta (todo conflito espera a outra transação terminar, então a segunda devolve o replay) virou um teste determinístico no plano.

### Erros da IA e como foram detectados
1. **Utilitário no pacote de DTOs (detectado na minha revisão).** O `Decimals` (formato dos decimais no JSON) foi criado em `dto/` na etapa 4, embora não seja DTO: não tem estado e nunca é serializado. Nesta etapa a IA ainda acrescentou a regex de entrada nele e deixou o javadoc desatualizado. Ao ser questionada, primeiro propôs um pacote próprio e depois recuou para mantê-lo em `dto/` com o javadoc corrigido. A decisão foi minha: pacote `adapter/in/web/format`, num commit de refactor separado.
2. **Duplo clique respondido com 409 numa janela de corrida (detectado pela minha pergunta na revisão).** O plano previa que o segundo pedido com a mesma chave sempre devolvesse a liquidação original. A IA tratou o conflito na escrita (o `UPDATE` com versão), mas deixou passar uma janela: se o primeiro pedido confirmar entre a checagem da chave e a leitura do recebível, o segundo vê o título já liquidado e responde 409, quando deveria ser 200. Não pagava duas vezes, mas respondia errado justamente ao caso que a idempotência existe para tratar. Correção: com o título já liquidado, a chave é relida antes do 409. Um teste unitário força cada janela na ordem exata (com threads ela é estreita demais para acontecer sob comando); retirei a correção de propósito e o teste falhou com o 409.

### Verificação executada
- `./mvnw verify`: 129 testes, 0 falhas, sem nenhum "Erro inesperado" no log. O commit do refactor do `ExceptionProblems` foi conferido sozinho, num worktree limpo: 125 testes, 0 falhas.
- Concorrência, 5 rodadas seguidas sem falha; em todas o log mostrou 15 requisições perdendo a corrida na escrita, ou seja, as transações se sobrepuseram de verdade no Postgres.
- Retirei a releitura da chave no conflito de propósito: os dois testes que dependem dela (mesma chave com threads e o determinístico) falharam com 409, e o de chaves diferentes seguiu passando. Retirei também a correção da janela de corrida e o teste unitário falhou. Em ambos, o código foi restaurado e conferido.
- Compose: o container foi recriado com a imagem nova, o `/v3/api-docs` lista `/settlements`, `/settlements/batch` e `/settlements/{id}`, e um lote vazio responde 400.
- Medição do lote (teste temporário, descartado; local, Docker, Postgres real): 100 itens em BRL levaram 507 ms na primeira rodada (JVM fria) e de 205 a 293 ms nas três seguintes; em USD, com a cotação já gravada, 359 ms e de 212 a 248 ms. O pior caso com o provedor de câmbio fora não foi medido, porque nos testes de API o provedor é um mock que falha na hora, sem passar pela resiliência; o valor do DECISIONS vem da configuração.

## Etapa 6 — Extrato

### Plano dado à IA (resumo)
`GET /settlements` com filtros opcionais de período (datas de Brasília), cedente e moeda, paginação no servidor e SQL nativo com `JdbcClient`, ligado por uma porta de leitura, sem service. Decisões minhas no plano: rota na própria coleção de liquidações, sem totais, sem o critério de 100 mil liquidações e um commit revisado por vez. A IA tinha proposto totais por moeda e a medição de p95 com 100 mil linhas; perguntei o que o enunciado pede e os dois saíram (o critério de volume era nosso, não do desafio).

### Erros da IA e como foram detectados
1. **DTO próprio para a linha do extrato, sem necessidade (detectado na minha revisão).** A IA criou `SettlementStatementEntryResponse` e um record `Entry` na porta, para trazer o nome do cedente por join e omitir taxas e cotação. Perguntei por que existia; a IA reconheceu que nenhum dos motivos obrigava e que coleção e item deveriam ter o mesmo formato. Decisão minha: apagar os dois tipos. A porta passou a devolver `Settlement` e a rota, o `SettlementResponse`. É o anti-padrão "volume sem critério" do `CLAUDE.md`.

### Verificação executada
- `./mvnw verify`: 136 testes, 0 falhas, antes e depois da troca do formato da linha.
- Os 7 testes do extrato cobrem: fronteiras do período em datas de Brasília, cedente, moeda (com o `CAST` do enum), ordem e paginação com empate de instante, formato da linha e os 400.
- Compose: o container foi recriado com a imagem nova; `GET /settlements` responde 200 e o `/v3/api-docs` lista os seis parâmetros, todos opcionais.
- Medição da simulação (critério `Simulação: p95 < 50 ms` do SPEC, que até aqui ninguém tinha medido; script temporário, descartado). Local, Docker, Postgres real, contêiner `api` já aquecido, todas as requisições com 200, tempo medido no cliente (ida e volta por `localhost`). Com 1 e 8 clientes: 800 requisições por cenário depois de 200 de aquecimento; com 100 clientes: 4.000 depois de 400.

  | Cenário | 1 cliente (p50 / p95 / p99) | 8 clientes | 100 clientes |
  |---|---|---|---|
  | BRL, 90 dias (prazo inteiro, `pow` exato) | 1,0 / 1,5 / 2,3 ms | 2,5 / 8,9 / 27,4 ms | 7,6 / 22,2 / 34,3 ms |
  | BRL, 45 dias (prazo fracionário, `exp`/`ln`) | 0,9 / 2,0 / 3,8 ms | 2,0 / 4,5 / 6,7 ms | 8,6 / 25,7 / 65,0 ms |
  | USD, 90 dias (cotação já gravada) | 0,8 / 1,1 / 2,0 ms | 1,9 / 3,9 / 7,0 ms | 8,3 / 21,2 / 28,8 ms |

  O p95 ficou entre 1,1 e 25,7 ms, abaixo de 50 ms em todos os cenários, inclusive com 100 clientes simultâneos (o máximo isolado foi 101 ms, e o p99 do cheque chegou a 65 ms). Uma segunda rodada de 1 e 8 clientes, feita por engano com o mesmo script, deu p95 de 0,8 a 2,6 ms: a variação entre rodadas é grande, então os números valem como ordem de grandeza. Limites: o USD usou a cotação já gravada (sem chamar o provedor, que pode levar segundos quando a cotação passa de 15 min); é máquina de desenvolvimento; o cliente de teste (Python, mesma máquina) divide CPU com o servidor e infla os tempos com 100 clientes; e o pool de conexões não está configurado (padrão do Hikari); não verifiquei se a espera por conexão explica a alta de p50 com 100 clientes.

## Etapa 7 — Observabilidade

### Plano dado à IA (resumo)
Logs JSON com `correlationId`, duas métricas de negócio (`settlements_total{currency,type}` e `pricing_duration`), dashboard do Grafana provisionado e atualização de SPEC, DECISIONS e roadmap, sem dependência nova. Decisões minhas no plano: reusar as métricas do Resilience4j no câmbio (sem contador próprio), logs sempre JSON, logs em UTC (a IA tinha o fuso como "a confirmar"; perguntei se o banco estava em Brasília, e não está: só a borda da API converte), dashboard de 4 painéis, poucos testes e um commit revisado por vez. Durante a etapa decidi também renomear `SimulationService` para `PricingService`, porque a liquidação usa o mesmo cálculo e o nome sugeria o contrário.

### Erros da IA e como foram detectados
1. **Testes demais e genéricos no plano (detectado na minha revisão do plano).** A IA propôs testes do caminho feliz do header, da perda de corrida, do timer e de configuração. Lembrei que o enunciado cobra o contrário (testes de happy path em massa são anti-padrão). Ficaram dois, cada um provando uma regra: só UUID entra no log e o MDC não vaza; o contador não sobe no replay idempotente.
2. **Teste instável do extrato, de código da IA (detectado na suíte completa desta etapa; causa não confirmada, ainda sem correção).** `combinedFiltersArePagedNewestFirstWithStableOrder` falhou uma vez em 139 e passou em 3 rodadas isoladas. A hipótese: o teste ordena o empate com `UUID.compareTo` do Java (com sinal), e o Postgres ordena `s.id DESC` byte a byte (sem sinal), então os dois divergem em cerca de metade dos sorteios. Ainda não forcei os UUIDs para provar. A correção prevista é comparar como texto em minúsculas, em commit separado.

### Verificação executada
- `./mvnw test`: 138 testes, 0 falhas depois do refactor. Na primeira rodada completa, 139 testes e 1 falha (o teste do item 2). A contagem caiu de 139 para 138 depois que apaguei os relatórios do Surefire; suspeito de relatório velho, mas não confirmei.
- Logs: `ecs` e não `logstash`, porque o ECS escreve o instante em UTC (`Z`) e o `logstash` usa o fuso da máquina (conferido na documentação do Spring Boot via context7). A saída dos testes mostrou JSON com `correlationId` nas linhas da requisição.
- Compose: reconstruí o `api`, gerei uma simulação e duas liquidações (BRL e USD, as duas 201) e conferi no `/actuator/prometheus` as séries `settlements_total`, `pricing_duration_seconds_bucket` e `resilience4j_circuitbreaker_*` **antes** de escrever o JSON do dashboard (os nomes do plano eram de memória).
- Grafana: o dashboard carregou sozinho (`/api/search`), e as 5 consultas dos painéis rodaram no Grafana e voltaram com sucesso. Abri `localhost:3000` e o dashboard apareceu.
- Não medi o p95 de novo, não testei o circuito abrindo no dashboard (`FX_MOCK_FAILURE_RATE=1`) e não olhei os valores dos painéis com tráfego contínuo.

## Etapa 8 — Frontend: revisão de design com a skill impeccable

### Como usei
Depois de o painel funcionar, rodei a skill `impeccable` sobre `frontend/src/app` em ciclos de crítica, correção e nova crítica, com commits pequenos. Três instrumentos: `critique` (as 10 heurísticas de Nielsen, com dois agentes), `audit` (acessibilidade, desempenho, tema, responsivo) e o detector determinístico, que também roda a cada arquivo escrito e fechou com 0 achados. Notas: crítica 25/40, audit 14/20, nova crítica 30/40.

### Erros da IA que a revisão achou, e o que fiz
1. **Liquidar sem simulação atual (P1 da primeira crítica).** O botão ficava habilitado com a simulação carregando, em erro ou de outro valor, então o operador podia pagar um valor que não tinha visto. Corrigido em `2d44a19`: só habilita com simulação atual e sem erro. É o achado que mais pesa: toca no dinheiro, e o projeto não tem teste de componente que o cobrisse.
2. **Acessibilidade (audit).** Anel de foco com ~1,8:1 de contraste (medido pelo audit), sem skip link, `aria-live` que relia a simulação inteira a cada dígito, botão "Liquidar" sem o cedente no nome e `<main>` aninhado. Corrigido em `9b074a4`. A razão de contraste depois da correção não consta nos relatórios; só sei que o tom do `--ring` ficou mais escuro.
3. **Liquidação sem confirmação visível.** O botão não dizia valor nem cedente, o toast repetia o recibo e cobria a gaveta, e o botão ficava abaixo da dobra em tela baixa (`c5af30c`, `c6eca3d`).
4. **Menores:** números alinhados à esquerda e coluna de moeda repetida (`0528668`), título da página sem hierarquia sobre as seções (`5c3f775`), placeholder "5,4321" que parecia dado real e texto que escondia a regra das 4 h (`fb984a5`), e o Extrato sem a derivação do preço, que virou um componente compartilhado com o Painel (`b3a3ec9`, o único refactor, e a gaveta `e12d78b`).

### O que não apliquei, e limites
- **Fora de propósito:** totais por moeda (o `DECISIONS.md` já corta totais) e ordenação por coluna. Foram minhas as escolhas do que aceitar; a skill só sugere.
- **Abertos na segunda crítica (4 P2):** idade da cotação e valor a pagar na lista de Pendentes dependem de campo novo na API; o cabeçalho do Extrato sem cue de moeda e os botões de data de 20 px são ajustes que deixei para depois.
- **A nota é da mesma ferramenta que sugeriu as correções:** serve como indicador, não como prova. O mobile do audit foi só emulado por iframe, e os relatórios ficam em `.impeccable/`, local e fora do git.

## Etapa 8 — Frontend: liquidação em lote nos pendentes

### Plano dado à IA (resumo)
Usar o `POST /settlements/batch`, que nenhuma tela chamava: checkbox na lista de pendentes, barra flutuante com "Liquidar"/"Limpar" e uma gaveta que confirma e depois mostra o resultado item a item (200/207). Decisões minhas no plano: uma moeda por lote, confirmação sem total (o front não soma dinheiro), seleção que sobrevive à troca de página com "selecionar todos" até o teto de 100, e um commit revisado por vez. Na revisão, perguntei se um 207 faria o painel repetir o envio sozinho: não faz (mutations com `retry: 0`, e só os itens 5xx oferecem reenvio, por clique do operador).

### Erros da IA e como foram detectados
1. **API depreciada escrita de memória (detectado por mim, no aviso do IDE).** A IA usou `queryClient.fetchQuery`, depreciado na versão instalada (TanStack Query 5.108). A tipagem indicava o substituto, `queryClient.query`, com o mesmo comportamento. É a regra "versões nunca de memória" valendo também para a API de uma biblioteca, não só para o número da versão.
2. **Layout quebrado no celular (detectado quando pedi o teste no navegador, em 375 px).** A gaveta do lote copiou o `w-full` das gavetas existentes, que perde para o `data-[side=right]:w-3/4` do shadcn: ficava com 75% da tela e espremia as linhas. O mesmo defeito já existia nas gavetas de liquidação e do extrato; corrigido nas três. No mesmo teste, a IA viu que o checkbox de seleção parcial mostrava o mesmo ✓ da página inteira.
3. **Afirmação não medida numa mensagem de commit (apontada pela própria IA).** A mensagem do `fix` das gavetas diz que, no desktop, elas ficavam com 384 px; o valor foi deduzido das classes, e só o "depois" (448 px) foi medido.

### Verificação executada
- `npm run lint && npm run typecheck && npm test && npm run build`: 12 testes, 3 novos (regras puras do lote). Estraguei cada regra de propósito (reenviar também 4xx, ignorar o resultado do reenvio, gerar chave nova a cada envio): cada defeito derrubou exatamente o seu teste, e o código foi restaurado.
- API: um lote com um título já liquidado respondeu 207 (um 409 com `problem`, um 201 com `settlement`); o reenvio com a mesma chave devolveu o item feito como 200.
- Navegador (desktop e 375 px): lote todo aceito, 207 com o motivo da recusa e sem botão de reenvio, aviso de "selecionar todos" e barra numa linha. **Não testado:** o reenvio de itens 5xx (exige o câmbio fora) e o teto de 100 na tela (o banco tinha 35 pendentes).
