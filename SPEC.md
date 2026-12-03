# SPEC — SRM Credit Engine

> Fonte da verdade do projeto. Premissas para as ambiguidades do enunciado, perguntas ao negócio, decisões de precisão e critérios de aceite. Os golden cases (seção 4.3 do enunciado) têm premissas fixas próprias e são atendidos independentemente das escolhas abaixo.

## 1. Premissas adotadas

| # | Ambiguidade | Premissa | Por quê |
|---|---|---|---|
| P1 | Unidade do prazo | Prazo = (vencimento − data da liquidação) em dias corridos **÷ 30**, expoente fracionário. Liquidação em D+0 (`America/Sao_Paulo`), sempre recalculada. Vencimento ≤ data da liquidação → 422. | As taxas são ao mês, então o prazo é em meses; o mês comercial (30 dias) dá o mesmo preço para o mesmo número de dias. Moeda de pagamento não afeta o prazo. Convenção isolada em `TermConvention` (DU/252 seria troca local, ver Q1; D+0 vs D+1 em Q2). |
| P2 | Taxa base | **1,00% a.m.**, parâmetro configurável com data de vigência, gravado em cada liquidação. Taxas são frações (`0.01`), nunca "1.0". | Sem fonte oficial definida (ver Q3). Gravar o valor usado torna o histórico auditável mesmo se a taxa mudar. |
| P3 | Spread | Por tipo, via Strategy: Duplicata Mercantil `0.015`, Cheque Pré-datado `0.025` a.m. Novo tipo = nova strategy registrada. | Requisito do enunciado; a regra fica desacoplada do cálculo. |
| P4 | Fórmula | `VP = Face / (1 + base + spread)^(dias/30)`. Prazo inteiro usa `BigDecimal.pow(int)` (exato); prazo fracionário usa `exp(n·ln(1+i))` com `MathContext.DECIMAL128`. Deságio = Face − VP(BRL). | Com expoente inteiro o resultado é exato. Com expoente fracionário é uma aproximação com 34 dígitos significativos, muito além do necessário para os centavos. |
| P5 | Arredondamento | **HALF_EVEN, 2 casas, só no resultado final** em BRL. Em USD, converte-se o VP BRL **já arredondado** e arredonda-se de novo (HALF_EVEN, 2 casas). | Igual aos golden cases; arredondar etapas intermediárias acumula erro. Half-even evita viés sistemático para cima. |
| P6 | Qual câmbio vale | A taxa BRL/USD **vigente no instante da liquidação** (maior `valid_from` ≤ agora), congelada e gravada no registro (valor, id e vigência da taxa). Não se usa a taxa do vencimento: é futura e desconhecida. Fonte: **mock atrás de `FxRateProvider`** (e endpoint manual), com `source` gravado; PTAX/spot real fica para o negócio (Q4). | O fundo paga hoje, então o câmbio relevante é o de hoje. Gravar a taxa permite auditoria e reprodução do cálculo. A porta permite trocar a fonte sem mexer no motor. |
| P7 | Taxa obsoleta | Taxa com mais de **4 h** (configurável; vale também para o fallback da P8) → liquidação em USD recusada com 503 e mensagem clara. A simulação em USD segue a mesma regra (503 sem cotação válida) e, quando calcula, mostra a taxa, a origem e o horário dela. | Pagar com câmbio velho é pior que não pagar; o operador decide atualizar. |
| P8 | Provedor de câmbio indisponível | Só em pagamento em USD (em BRL não consulta o provedor). A busca da taxa ocorre **antes** da transação de liquidação, com timeout + retry + circuit breaker. Sem taxa válida → 503 e **nada é gravado**. Fallback: última taxa persistida, só se estiver dentro da janela de P7. Cotação gravada há menos de **15 min** (a janela de publicação do mock) é usada sem consultar o provedor. Um job agendado (a cada 15 min) mantém a cotação fresca mesmo sem tráfego; o caminho sob demanda continua valendo se o job falhar. | Não segurar transação/lock esperando rede; a liquidação é tudo ou nada. |
| P9 | Modelo de liquidação | `POST /receivables` cadastra o título (cedente, tipo, face em BRL, vencimento futuro) com status `PENDING`; `POST /settlements` o liquida (status `SETTLED`), com `receivableId`, moeda de pagamento e header `Idempotency-Key`. Um recebível é liquidado no máximo uma vez. `POST /settlements/batch` liquida de 1 a 100 itens (limite definido por nós, ver DECISIONS), cada um na sua própria transação (a chave de cada item é `<chave do lote>/<recebível>`); lote vazio, com mais de 100 itens ou com recebível repetido é recusado inteiro (400). Responde 200 se todos os itens deram certo e 207 se algum foi recusado, com status e problema por item. | O enunciado fala em lote, mas cada recebível é independente; liquidar o lote inteiro numa transação faria um item ruim travar todos (ver Q8). O 207 evita esconder a falha parcial num 200. |
| P10 | Idempotência | O header `Idempotency-Key` é obrigatório e deve ser um UUID (400 senão). Mesma chave + mesmo pedido → devolve a liquidação original (200, header `Idempotent-Replayed`). Mesma chave + pedido diferente → 422. Recebível já liquidado com outra chave → 409. Chave guardada com o hash do pedido canônico (`receivableId` + moeda, não os bytes do corpo) na mesma transação da liquidação, e sem expiração. Dois pedidos simultâneos com a mesma chave: um grava (201) e o outro espera o commit do primeiro e recebe a original (200). | Retry de rede e duplo clique precisam ser seguros sem esconder erro de uso. Sem login, a chave é global; o UUID evita colisão entre operadores. Todo conflito espera a outra transação terminar, então a releitura da chave sempre vê o resultado final. |
| P11 | Concorrência | `@Version` no recebível (optimistic lock) + `UNIQUE(settlements.receivable_id)` como rede de segurança. Conflito → 409. | Conflito é raro; optimistic não segura lock e escala melhor que `SELECT FOR UPDATE`. |
| P12 | Imutabilidade | `settlements` e `idempotency_keys` só recebem INSERT; triggers no Postgres rejeitam UPDATE, DELETE e TRUNCATE. Correção = novo lançamento de estorno (fora do escopo, ver DECISIONS). | "Alterar uma liquidação não é uma operação do sistema" vale também para quem tem acesso ao banco. A chave é protegida junto: apagá-la permitiria liquidar de novo. Quem é dono do esquema ou superusuário consegue desligar triggers; o limite está no DECISIONS. |
| P13 | Moedas | Título sempre em BRL; pagamento em BRL ou USD. | Escopo do enunciado; nova moeda = nova taxa + enum. |
| P14 | Extrato | `GET /settlements` lista as liquidações, mais recentes primeiro (`settled_at` e, no empate, o id), com paginação no servidor (`page` a partir de 0, `size` de 1 a 100, padrão 20). Filtros opcionais e combináveis: período (`from`/`to`), cedente (`assignorId`) e moeda de pagamento (`currency`). O período é de **datas de Brasília, inclusivas nas duas pontas**, convertidas para o intervalo semiaberto `[from 00:00, to+1 00:00)` em `settled_at`. `from` depois de `to` → 400. Cedente inexistente → 200 com página vazia. Cada linha é a mesma da consulta por id. Sem totais. | O filtro é a data que o operador vê, não a de UTC (23:30 em Brasília já é o dia seguinte em UTC). O intervalo semiaberto usa o índice de `settled_at` e não deixa nenhum instante de fora. Cedente inexistente é filtro sem resultado, não a busca de um recurso. O enunciado pede filtros e paginação, não totais. |

## 2. Perguntas ao negócio

- **Q1** **Convenção de prazo:** dias corridos/30 está correto para a mesa, ou devemos precificar em DU/252 ou outra convenção para alinhar com a marcação a mercado da carteira?
- **Q2** **Data de pagamento ao cedente:** a liquidação é paga no mesmo dia (D+0) ou no dia útil seguinte (D+1)? Isso muda o início do prazo e o valor.
- **Q3** **Taxa base:** é fixada pelo comitê de crédito, atrelada ao CDI, ou varia por cedente/rating?
- **Q4** **Câmbio:** PTAX (Bacen) ou spot de mercado? Qual horário de corte? Há spread cambial do fundo?
- **Q5** **Tolerância de idade da taxa:** 4 h é aceitável? Em finais de semana e feriados vale a última PTAX?
- **Q6** **Vencimento em feriado ou fim de semana:** prorroga para o próximo dia útil (muda o prazo)?
- **Q7** **Alçada:** quem pode liquidar e até qual valor? Liquidações grandes exigem aprovação dupla?
- **Q8** **Lote:** um item inválido bloqueia o lote inteiro ou o restante segue?
- **Q9** **Arredondamento regulatório:** o regulamento do fundo ou a conciliação com o administrador exige outra política (por exemplo, truncar em vez de arredondar)?
- **Q10** **Estorno:** como corrigir uma liquidação errada (lançamento reverso, prazo, quem aprova)?
- **Q11** **Retenção:** por quanto tempo liquidações e chaves de idempotência devem ser guardadas (regulador, administrador do fundo)? Liquidações antigas podem ser arquivadas e as chaves, expiradas?

## 3. Precisão numérica

| Camada | Tipo | Detalhe |
|---|---|---|
| Java | `BigDecimal` | Intermediários com `MathContext.DECIMAL128` (34 dígitos); `setScale(2, HALF_EVEN)` só no resultado. `double` proibido em qualquer valor financeiro. |
| Postgres | `NUMERIC` | Valores `NUMERIC(19,2)`; taxas `NUMERIC(12,8)`; câmbio `NUMERIC(18,8)`; prazo em dias `INTEGER`. |
| API (JSON) | string decimal | `"92859.94"` em vez de número, para o JavaScript não converter em float. |
| Frontend | exibição | Não calcula; só formata o que a API retorna. |

Momento do arredondamento: (1) VP em BRL arredondado uma vez no fim; (2) se USD, conversão sobre o VP arredondado e novo arredondamento; (3) deságio = face − VP arredondado (exato, sem novo arredondamento).

## 4. Critérios de aceite

**Corretude**
- Os 3 golden cases do enunciado (base 1% a.m., prazo em meses inteiros) reproduzidos ao centavo em teste automatizado (`GoldenCasesTest`, em `api/src/test/java/dev/matheus/creditengine/domain/pricing/`; os valores esperados vêm do enunciado, não do código):

| # | Tipo | Face | Prazo | Pagamento | Câmbio | Valor presente | Deságio |
|---|---|---:|---:|---|---:|---:|---:|
| C1 | Duplicata | R$ 100.000,00 | 3 meses | BRL | n/a | R$ 92.859,94 | R$ 7.140,06 |
| C2 | Cheque | R$ 25.000,00 | 2 meses | BRL | n/a | R$ 23.337,77 | R$ 1.662,23 |
| C3 | Duplicata | R$ 100.000,00 | 3 meses | USD | 5,4321 | US$ 17.094,67 | R$ 7.140,06 |

- Casos de borda testados (Duplicata de R$ 100.000, liquidada em D+0):

| Caso | Entrada | Resultado |
|---|---|---|
| Prazo mínimo aceito | vence em 1 dia | R$ 99.917,73 |
| Mais de um mês comercial | vence em 31 dias | R$ 97.480,71 |
| Prazo fracionário | 45 dias (1,5 mês) | R$ 96.363,86 (caminho `exp`/`ln`) |
| Empate exato no arredondamento | valor terminando em `.xx5` | arredonda para o par (half-even); testado no `Money`, porque um VP com empate exato não ocorre na prática |
| Vencimento hoje ou no passado | prazo ≤ 0 | **422** |
| Face zero ou negativa | `faceValue` ≤ 0 | **400** |

**Segurança**
- Queries 100% parametrizadas; input validado (Bean Validation) com erro por campo.
- Erros em ProblemDetail sem stack trace nem detalhes internos; nenhum erro com 2xx.
- CORS restrito à origem do frontend; segredos só via variáveis de ambiente.

**Integridade**
- Retry da mesma requisição não gera segunda liquidação (teste).
- Duas requisições simultâneas com a mesma chave: uma grava e a outra recebe a mesma liquidação (teste, inclusive com a primeira ainda em andamento).
- Um item recusado do lote não afeta os outros, e reenviar o lote não liquida de novo (teste).
- Duas liquidações simultâneas do mesmo recebível: exatamente uma grava, a outra recebe 409 (teste com threads reais e Postgres).
- UPDATE/DELETE em `settlements` falha no banco (teste).
- Queda do provedor de câmbio no meio da liquidação não deixa registro parcial (teste).

**Desempenho** (ambiente local, Docker)
- Simulação: p95 < 50 ms.

**Usabilidade**
- Simulação atualiza em até ~300 ms após parar de digitar (debounce), mostrando VP, deságio, taxa e câmbio usados.
- Botão de liquidar desabilitado durante o envio; a mesma `Idempotency-Key` é reutilizada em retry.
- Grid com paginação server-side e filtros por período, cedente e moeda.

**Operação**
- Logs JSON com `correlationId`.
- Métricas `settlements_total{currency,type}` e `pricing_duration` em `/actuator/prometheus`; as chamadas ao câmbio vêm das métricas do Resilience4j (`resilience4j_circuitbreaker_*`). Dashboard provisionado no Grafana.
