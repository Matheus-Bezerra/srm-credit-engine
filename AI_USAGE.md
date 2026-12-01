# Uso de IA

Registro da colaboração com IA (Claude Code), escrito durante o trabalho e não reconstruído no fim. Cada etapa registra: o plano dado à IA, o que ela gerou, o que eu revisei e **os erros dela, com como foram detectados**.

## Como trabalho com a IA

- **Spec antes de código.** O `SPEC.md` e o `CLAUDE.md` são o contrato. A IA lê os dois antes de qualquer tarefa, e uma divergência entre código e spec é resolvida a favor da spec.
- **Plano aprovado antes de codar.** Em cada etapa a IA propõe um plano (esquema, arquivos, testes, verificação), eu questiono e só então ela implementa.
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
