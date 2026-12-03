# Uso de IA

Registro da colaboração com IA (Claude Code), escrito durante o trabalho e não reconstruído no fim. Segue o que o enunciado pede: os planos que dei à IA, onde ela errou e como detectei, e o que não deleguei.

## Como trabalho com a IA

- **Spec antes de código.** O `SPEC.md` e o `CLAUDE.md` são o contrato; divergência entre código e spec se resolve a favor da spec.
- **Plano aprovado antes de codar.** A IA propõe o plano (esquema, arquivos, testes), eu questiono e só então ela implementa.
- **Revisão commit a commit.** A IA faz um passo, para e mostra o resultado; só commita quando eu digo "pode commitar".
- **Versões e APIs nunca de memória.** Conferidas na documentação atual (context7), no `start.spring.io` e no Maven Central/Docker Hub.
- **Estrago de propósito.** Para saber se um teste vale, retiro a regra e vejo o teste falhar (ex.: `HALF_UP` no lugar de `HALF_EVEN`, a releitura da chave de idempotência, a fiação do agendador).
- **Oráculo independente.** Os valores esperados vêm do enunciado ou de outra implementação (Python `decimal`, `bc`), nunca do código que está sendo testado.

## O que não deleguei, e por quê

- **As premissas do SPEC** (prazo em dias corridos ÷ 30, câmbio vigente na liquidação, janela de 4 h, HALF_EVEN só no fim): a IA levantou opções, mas a escolha e a defesa são minhas.
- **A política de precisão** (`BigDecimal` + `DECIMAL128`, `NUMERIC`, string no JSON): é onde um erro vira dinheiro errado.
- **Os cortes de escopo** do `DECISIONS.md`: priorizar é decisão de quem responde pelo projeto.
- **A conferência dos golden cases**: os valores vêm do enunciado, não de um cálculo da IA.

## Planos dados à IA (resumo)

As etapas numeradas são as do [docs/roadmap.md](docs/roadmap.md), uma branch e um PR por etapa.

| Etapa | O que pedi, e o que decidi eu |
|---|---|
| 2. Esquema | Migration com as 6 tabelas do SPEC, CHECKs, `UNIQUE` de liquidação e `version`, sem entidades nem services. Escolhi enum nativo do Postgres, contra a recomendação inicial da IA |
| 3. Motor | Só domínio em Java puro (`Money`, `Term`, `exp`/`ln` próprios, uma strategy por tipo), com testes de C1 a C3 e das bordas |
| 4. Câmbio | Mock em processo com falhas injetáveis, timeout + retry + circuit breaker e fallback de 4 h. Decidi 503 também na simulação |
| 5. Liquidação | Idempotência com UUID obrigatório, optimistic lock, câmbio fora da transação e lote item a item. Exigi um teste determinístico para duas requisições com a mesma chave |
| 6. Extrato | SQL nativo parametrizado (`JdbcClient`), sem service. **Cortei** os totais por moeda e o critério de 100 mil linhas que a IA propôs: o enunciado não pede, e priorizar é critério de avaliação |
| 7. Observabilidade | Duas métricas de negócio, logs JSON em UTC e dashboard com 4 visualizações; reusar as métricas do Resilience4j no câmbio |
| 8. Frontend | Design seguindo a skill `impeccable`, com o `PRODUCT.md` como contexto e ciclos de crítica, correção e nova crítica; liquidação em lote (uma moeda por lote, sem somar dinheiro no front) |
| 10. Documentação | README curto, C4 níveis 1 e 2, `REVIEW.md` do Anexo A; pedi a conferência de cada afirmação contra o código |

## Erros da IA e como foram detectados

| # | Etapa | O que a IA errou | Como detectei | Correção |
|---|---|---|---|---|
| 1 | 2 | `fx_rates` crescendo sem limite: uma cotação nova por liquidação em USD | **Minha revisão do plano:** perguntei se a tabela cresceria para sempre | Mock em janelas de 15 min, provedor só chamado quando a cotação é de janela anterior, `ON CONFLICT DO NOTHING` |
| 2 | 2 | `fx_rates` sem restrição de moedas: `settlements` limitava a `BRL`/`USD`, mas aqui só `base <> quote`, e o banco aceitaria `EUR→JPY` | **Minha revisão do esquema:** perguntei por que a validação não era a mesma | CHECK de conjunto, com teste que recusa `EUR`. A IA ainda sugeriu travar o par em `USD→BRL`; **descartei**, porque as moedas são gravadas pelo próprio sistema |
| 3 | 3 | Testes e código escritos juntos, e nenhum teste visto falhando. Com `HALF_UP`, **os golden cases continuaram passando** | Ao rodar a suíte; depois, defeito inserido de propósito | Teste de empate no `Money`: golden cases sozinhos não provam a política de arredondamento |
| 4 | 5 | `Decimals` (formato dos decimais do JSON) criado no pacote de DTOs sem ser DTO | **Minha revisão.** A IA oscilou: propôs um pacote novo e depois recuou | **Decisão minha:** pacote `adapter/in/web/format`, num commit de refactor separado |
| 5 | 5 | **Janela de corrida na idempotência:** se o primeiro pedido confirmava no meio, o segundo, com a mesma chave, via o título já liquidado e respondia 409 em vez de devolver a liquidação original | **Questionei o cenário de duas requisições com a mesma chave no plano e de novo na revisão do código.** A janela é estreita demais para aparecer em testes com threads | Reler a chave antes do 409, com um teste unitário que força cada janela na ordem exata; retirei a correção e o teste falhou. Não pagava em dobro (o lock e o `UNIQUE` seguravam), mas errava **justo o caso que a idempotência existe para tratar** |
| 6 | 6 | DTO próprio para a linha do extrato, sem necessidade (anti-padrão "volume sem critério") | **Minha revisão:** perguntei por que existia | Apagados os dois tipos; coleção e item usam o mesmo formato |
| 7 | 7 | Plano com testes demais e genéricos (caminho feliz do header, do timer, de configuração) | **Minha revisão do plano:** lembrei que o enunciado trata happy path em massa como anti-padrão | Ficaram dois testes, cada um provando uma regra: só UUID entra no log, e o contador não sobe no replay idempotente |
| 8 | 7 | Teste do extrato instável: ordenava o empate com `UUID.compareTo` (com sinal), e o Postgres ordena byte a byte | Falhou uma vez em 139 testes na suíte completa | `aec6b03`: `Long.compareUnsigned`, igual ao banco |
| 9 | 8 | Botão de liquidar habilitado com a simulação carregando, em erro ou de outro valor: o operador podia pagar o que não tinha visto | **Decidi rodar a skill `impeccable` sobre o painel** e, na crítica, apontamos juntos esse achado de maior prioridade; priorizei por tocar em dinheiro | Só habilita com simulação atual e sem erro (`2d44a19`) |
| 10 | 8 | API depreciada escrita de memória (`queryClient.fetchQuery`), contra a regra "versões e APIs nunca de memória" | **Eu detectei:** o aviso do IDE na versão instalada (TanStack Query 5.108) | `queryClient.query`, que a tipagem indicava, com o mesmo comportamento |
| 11 | 8 | Gaveta do lote quebrada no celular: copiou o `w-full` das existentes, que perde para o `w-3/4` do shadcn e deixava 75% da tela, espremendo as linhas | **Eu verifiquei:** pedi o teste no navegador a 375 px | Corrigida na gaveta do lote e nas duas que já tinham o mesmo defeito (liquidação e extrato) |
