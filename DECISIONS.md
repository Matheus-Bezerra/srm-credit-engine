# Decisões e cortes

O que foi deliberadamente cortado ou simplificado, e por quê. Atualizado quando a decisão acontece, não no fim.

## Etapa 2 — Scaffold e esquema

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Sem coluna `settled_by`** (quem liquidou) | Não há autenticação no escopo, então o valor seria sempre o mesmo: um dado de auditoria que não identifica ninguém é pior que nenhum. O enunciado pede, para auditoria, valores, câmbio usado e timestamps, e isso está gravado. | Quando houver login: uma migration adiciona a coluna, preenchida com o usuário do token. |
| **Cedentes só por seed**, sem CRUD | O enunciado não pede cadastro de cedente. Três cedentes fictícios (CNPJ com dígitos válidos) bastam para o painel e para o filtro do extrato. | Se o produto precisar cadastrar cedentes, entra `POST /assignors` com validação de CNPJ. |
| **Sem cotação de câmbio no seed** | Uma cotação fixa ficaria velha (> 4 h, SPEC P7) e bloquearia todo pagamento em USD. A primeira cotação vem do provedor mock ou do endpoint manual (etapa 4). | — |
| **Sem retenção de `fx_rates`** | O mock publica em janelas de 15 min e só se grava uma linha por janela (≤ 96 por dia por par, ~35 mil por ano), irrelevante para o Postgres. Cotações usadas por liquidações não podem ser apagadas (FK, auditoria). | Com volume real, um job apaga as cotações não referenciadas com mais de N dias. |
| **PostgreSQL 18, não 19** | A 19.0 acabou de sair (primeira versão da linha). A 18 já foi validada com Flyway e Testcontainers no projeto de referência; o ganho da 19 não pesa neste case. | Na primeira versão de manutenção da 19, conferindo o suporte do Flyway. |
| **Enum nativo do Postgres** (`currency`, `receivable_type`, `receivable_status`, `fx_rate_source`) | A lista de valores fica definida uma vez e o banco recusa qualquer valor fora dela, sem repetir `CHECK` em cada tabela. Custos aceitos: remover ou renomear valor exige recriar o tipo, e parâmetro enum em SQL nativo precisa de `CAST(:x AS currency)` (o extrato da etapa 6 vai precisar). Descartado: `VARCHAR` + `CHECK`. | Se as moedas mudarem com frequência: tabela `currencies` com FK. |
| **Moedas só BRL e USD** (SPEC P13) | Uma moeda nova exige: `ALTER TYPE currency ADD VALUE`, o enum Java, o `FxRateProvider` e a regra `ck_settlements_fx_matches_currency`, que cita `BRL` e `USD` de propósito para a regra ficar legível. | Se entrarem mais moedas. |
| **Entidades JPA, services e trigger de imutabilidade adiados** | Cada um entra na etapa em que é usado e testado (3 a 5). Criar agora seria camada vazia. | — |

## Etapa 3 — Motor de precificação

| Decisão | Por quê | Quando revisitar |
|---|---|---|
| **Só domínio nesta etapa**: sem bean Spring, sem endpoint de simulação | O motor é Java puro, testado sem contexto Spring (44 testes em milissegundos). Uma simulação só em BRL teria de ser refeita na etapa 4 para aceitar USD; ela entra lá, com câmbio e taxa base vigente. | Etapa 4. |
| **`TermConvention` é enum de uma constante**, não interface | Uma interface com uma implementação seria abstração sem uso. Trocar para DU/252 (Q1) é acrescentar uma constante; o motor já recebe a convenção por parâmetro. | Se o negócio responder Q1 com DU/252: aí entra o calendário de feriados. |
| **Spread fixo na strategy**, não em configuração | O SPEC P3 define o spread por tipo; a liquidação grava o spread usado, então mudar o valor depois não altera o histórico. Configuração com vigência, como a taxa base, seria complexidade sem pedido. | Se a mesa precisar mudar spread sem deploy. |
| **`Currency` e `ReceivableType` como enum no código**, não carregados do banco | Um valor novo nunca é só dado: tipo novo exige strategy, moeda nova exige provedor de câmbio, CHECK e arredondamento próprios. Com enum, o `PricingEngine` não sobe se faltar strategy. O risco de os enums do Java e do Postgres divergirem é coberto por um teste que compara os dois (`SchemaIntegrationTest`). Regra usada: valor que muda regra fica no código; dado puro (cedentes, taxa base) fica no banco. | Se os tipos passarem a ser só parâmetros (sem regra própria). |
| **`exp`/`ln` próprios** (`DecimalMath`), sem biblioteca | Dois métodos de ~15 linhas, calculados com 50 dígitos e conferidos contra constantes publicadas (ln 2, e) e contra a potência inteira exata. Uma dependência inteira (ex.: big-math) seria mais superfície para auditar. | Se precisarmos de outras funções transcendentes. |
| **`Money` recusa mais de 2 casas** em vez de arredondar | Arredondar no construtor esconderia um cálculo intermediário vazando para o resultado. O único arredondamento é `Money.rounded`, chamado no fim (SPEC P5). | — |
| **Motor recusa resultado que arredonda para zero** | Face de R$ 0,01 paga em USD vira US$ 0,0018 → 0,00; o banco recusaria (`paid_amount > 0`). Erro claro no motor é melhor que uma violação de constraint na liquidação. | — |
