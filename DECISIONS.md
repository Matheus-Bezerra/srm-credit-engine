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
