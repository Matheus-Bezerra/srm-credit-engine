# REVIEW: `POST /settlements` (Anexo A)

**Veredito: mudanças obrigatórias.** O endpoint paga o valor errado, pode pagar duas vezes o mesmo título, aceita SQL vindo do cliente e responde `200 OK` quando a gravação falha.

Severidade, do maior para o menor impacto de negócio:

| Nível | Quando |
|---|---|
| 🔴 **S1 Crítico** | Perde dinheiro, paga em dobro ou compromete o banco. Bloqueia o merge |
| 🟠 **S2 Alto** | Valor ou registro errado em parte dos casos. Bloqueia o merge |
| 🟡 **S3 Médio** | Auditoria, contrato e operação. Corrigir antes de liberar para a mesa |
| ⚪ **S4 Baixo** | Design e manutenção |

| # | Sev. | Problema | Impacto | Correção (no projeto) |
|---|---|---|---|---|
| 1 | 🔴 S1 | Taxas `1.0` e `1.5` usadas como fração | 250% ao mês em vez de 2,5% | Frações `0.01`/`0.015`, gravadas na liquidação (`PricingEngine`, `GoldenCasesTest`) |
| 2 | 🔴 S1 | Nada impede liquidar duas vezes | Cedente recebe em dobro | Idempotency-Key + optimistic lock + `UNIQUE(receivable_id)` (`SettlementService`, `SettlementConcurrencyTest`) |
| 3 | 🔴 S1 | SQL concatenado com dado do cliente | Leitura, alteração ou remoção de qualquer dado | Consultas parametrizadas (JPA e `JdbcClient`) |
| 4 | 🔴 S1 | Sem transação, `catch` vazio, `200 OK` no erro | Pagamento sem registro ou título pago de novo | Transação única + ProblemDetail com status semântico (`ApiExceptionHandler`) |
| 5 | 🟠 S2 | `number` (ponto flutuante) para dinheiro | Diferenças de centavo na conciliação | Decimal, HALF_EVEN só no fim (`Money`, `DecimalMath`) |
| 6 | 🟠 S2 | Prazo lido do cadastro | Desconto sobre um prazo que já passou | Prazo calculado na liquidação (`TermConvention`) |
| 7 | 🟠 S2 | Câmbio sem validade, resiliência nem registro | Paga com cotação velha; queda trava a requisição | Validade de 4 h, timeout/retry/circuit breaker, taxa gravada (`FxRateService`) |
| 8 | 🟠 S2 | Moeda e tipo desconhecidos caem num padrão | `"EUR"` grava reais rotulados como euro | Validação com 400/404; tipo sem strategy impede a subida |
| 9 | 🟡 S3 | Liquidação guarda só valor e moeda | Pagamento impossível de reproduzir na auditoria | Snapshot do cálculo + tabela append-only (triggers da V3) |
| 10 | 🟡 S3 | `200 { ok: true }` sem id | Operador não consegue referenciar o pagamento | `201` com recurso e `Location` |
| 11 | 🟡 S3 | Sem logs nem métricas | Duplicidade descoberta pelo cedente | Logs com `correlationId`, `settlements_total`, Grafana |
| 12 | ⚪ S4 | HTTP, SQL e fórmula no mesmo handler | Sem onde testar a precificação, e por isso 1, 5 e 6 passaram | Domínio puro, serviço e adaptadores separados (hexagonal) |

## 🔴 Bloqueantes (S1)

**1. Taxas em escala errada.** `1 + 1.0 + 1.5 = 3.5`. No golden case C1 (R$ 100.000,00 em 3 meses), o código paga `100000 / 3.5³ = R$ 2.332,36` num título que vale `100000 / 1.025³ = R$ 92.859,94`. Vem em primeiro porque erra **todas** as liquidações, sem ataque nem concorrência. Um teste com os golden cases teria barrado o merge.

**2. Liquidação duplicada.** Não há checagem de status, chave de idempotência, lock nem restrição única. Duplo clique, retry depois de timeout ou dois operadores no mesmo título pagam duas vezes, e recuperar o dinheiro exige cobrar o cedente. Só checar `status = 'PENDING'` não resolve: duas requisições passam pela checagem antes de qualquer uma gravar. Por isso são três camadas: a idempotência cobre o retry, o optimistic lock cobre a concorrência e o `UNIQUE` cobre quem contornar a aplicação. É a causa provável do incidente do Anexo B.

**3. SQL injection.** `receivableId = "1 OR 1=1"` faz o `UPDATE` marcar todos os títulos como liquidados. `currency = "BRL'); DELETE FROM settlements; --"` apaga o histórico, porque o driver `pg` aceita vários comandos numa consulta sem parâmetros. Fica atrás dos itens 1 e 2 só porque exige alguém malicioso.

**4. Estado parcial tratado como sucesso.** INSERT e UPDATE estão fora de uma transação, e o comentário do `catch` mostra que o autor sabia disso. Há dois cenários:
- **O UPDATE falha:** a liquidação existe, o título continua `PENDING`, volta para a fila e é pago de novo.
- **O INSERT falha:** nada é gravado, mas o operador recebe `ok: true` e manda pagar.

A correção é tudo ou nada numa transação, com o erro saindo com status semântico (404, 409, 422, 503).

## 🟠 Detalhes dos S2

- **Ponto flutuante:** `(1.005).toFixed(2)` dá `"1.00"`. O arredondamento não segue regra definida, e o auditor não reproduz o número. Em USD, o certo é arredondar o valor em BRL, converter e arredondar de novo.
- **Prazo:** um título cadastrado com 90 dias e liquidado 30 dias depois tem 60 dias de prazo real. Se `term` estiver em dias, `3.5^90` leva o valor a zero.
- **Câmbio:** se o provedor cai, a exceção escapa do handler `async`. No Express 4 a requisição fica pendurada, o cliente faz retry, e isso volta ao item 2. A chamada precisa ficar **fora** da transação.
- **Padrões silenciosos:** qualquer tipo que não seja `"DUPLICATA"` recebe o spread de cheque, e um título inexistente vira `TypeError`, com 500 ou sem resposta.

## Prevenção sistêmica

Este código compila e devolve um número plausível no caminho feliz; nenhum problema aparece num teste manual rápido. A defesa precisa ser automática, não depender da atenção do revisor numa sexta-feira:

| Barreira | Teria barrado |
|---|---|
| Golden cases e teste de concorrência real na CI | 1, 2, 5, 6 |
| Tipo `Money` decimal; `number` para dinheiro barrado no lint | 5 |
| Lint proibindo template string em `db.query` | 3 |
| Restrições no banco: `UNIQUE`, `CHECK`, triggers append-only | 2, 4, 9 |
| Checklist curto só em PRs de liquidação: transação, idempotência, decimal, queda da dependência | 2, 4, 7 |
| Código gerado por IA entra com teste da regra de negócio, e código de dinheiro exige segundo revisor | todos |
