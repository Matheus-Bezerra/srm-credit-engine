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
| **Horários: API em Brasília sem offset, banco em `timestamptz`** | O enunciado não define o fuso. O Brasil não tem horário de verão, e o `GET` pode ser colado no `POST`. Só a borda converte (`America/Sao_Paulo`); D+0 e vencimento são datas de São Paulo (P1). Entrada com `Z` ou offset dá 400, porque o Jackson descartaria o `Z` e erraria 3 h. Logs ficam em UTC por ora (etapa 7). Custo: a string não carrega o fuso. | Se houver outros fusos ou o horário de verão voltar. |
| **Par guardado como USD/BRL** (`rate` = reais por dólar) | Convenção de mercado. O enunciado escreve "USD→BRL" no texto e "BRL/USD" no cabeçalho, mas 5,4321 só faz sentido como reais por dólar. Guardar 1 ÷ 5,4321 perderia precisão e poderia quebrar o C3, que manda usar a taxa informada. Conversão: BRL ÷ taxa = USD. | Se entrar outro par. |
