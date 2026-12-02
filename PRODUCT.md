# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

**Principal: o operador da mesa de um fundo de recebíveis.** Ele precifica títulos (duplicatas e cheques pré-datados) que um cedente oferece, decide se liquida, paga em BRL ou USD e confere depois o que foi pago. Trabalha numa mesa com monitor grande; o celular precisa funcionar, mas é secundário.

**Secundário: quem avalia o desafio técnico.** Lê o código, roda o projeto e acompanha a defesa ao vivo. Precisa entender o fluxo sem explicação prévia.

## Product Purpose

Precificar e liquidar recebíveis com caixa multimoedas, sem erro de centavo e sem liquidar duas vezes. O painel mostra o valor líquido em tempo real enquanto o operador digita, liquida com segurança contra retry e duplo clique, e registra cada liquidação de forma imutável e auditável.

Sucesso: o operador sabe exatamente quanto vai pagar antes de pagar, e o que foi pago é reproduzível depois (taxa, câmbio e vigência gravados).

## Positioning

O frontend não calcula dinheiro: todo valor, taxa e câmbio vem da API como string decimal e só é formatado. A liquidação é idempotente de ponta a ponta (a nova tentativa reusa a mesma chave), e a tela mostra de onde veio cada número (taxa base, spread, cotação, origem e horário da cotação).

## Operating Context

Fluxo do dia a dia:

1. **Painel:** escolher cedente, tipo, valor de face, vencimento e moeda; ver a simulação ao vivo; registrar e liquidar.
2. **Pendentes:** títulos cadastrados e não liquidados; liquidar um a um numa gaveta com simulação, ou marcar vários (até 100) e liquidar em lote, numa moeda só.
3. **Extrato:** histórico de liquidações com filtros (período, cedente, moeda) e paginação no servidor.
4. **Câmbio:** cotação USD/BRL vigente e registro de cotação manual quando o provedor está fora.

Horários são de Brasília. Sem login nem perfis: qualquer operador vê e faz tudo.

## Capabilities and Constraints

- Moeda do título sempre BRL; pagamento em BRL ou USD.
- Cotação com mais de 4 h é recusada (503); sem cotação válida, a simulação e a liquidação em USD param e a tela explica por quê.
- Liquidação não se altera nem se apaga; correção seria estorno, fora do escopo.
- Erros chegam como ProblemDetail (RFC 9457) e a tela mostra o `detail` da API.
- Lote (`POST /settlements/batch`): a tela de Pendentes liquida até 100 títulos de uma vez, numa moeda. Um item recusado não afeta os outros, e a gaveta mostra o resultado de cada um; só falha transitória (5xx) oferece reenvio.
- Termos de domínio: cedente, recebível, duplicata mercantil, cheque pré-datado, valor de face, valor presente, deságio, taxa base, spread, liquidação, extrato, cotação.

## Brand Commitments

- Nome: **SRM Credit Engine**, com o subtítulo "Mesa de recebíveis".
- Interface em português do Brasil; código em inglês.
- Voz sóbria de back-office: frases curtas e factuais, sem texto de marketing nem emoji.

## Evidence on Hand

- Golden cases C1–C3 do enunciado (por exemplo, Duplicata de R$ 100.000 em 3 meses → R$ 92.859,94), usados como dados de demonstração.
- Cedentes de exemplo do seed do banco local.
- Não há clientes, depoimentos nem métricas reais: nunca inventar.

## Product Principles

1. **O número certo antes do clique.** O operador vê o valor exato, e de onde ele vem, antes de liquidar.
2. **Errar alto, nunca em silêncio.** Toda falha aparece com o motivo da API e o próximo passo; nada é engolido.
3. **Repetir é seguro.** Retry e duplo clique nunca geram uma segunda liquidação, e a tela diz isso ao operador.
4. **Histórico é fato.** O que foi liquidado não muda; a interface trata o extrato como registro, não como algo editável.
5. **Escopo enxuto.** Só o que a mesa usa; volume não é qualidade.

## Accessibility & Inclusion

Meta: **WCAG 2.2 AA**. Contraste AA, foco visível, fluxo inteiro por teclado, e resultados e erros anunciados a leitores de tela (`aria-live`, `role="alert"`).
