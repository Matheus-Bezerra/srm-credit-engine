# Arquitetura do frontend

Painel do operador do SRM Credit Engine: simula a precificação em tempo real, registra e liquida recebíveis e mostra o extrato. Os padrões vêm do frontend do copa-manager, adaptados para o Next.js (App Router).

## Princípios

1. **O frontend não calcula dinheiro.** Valores, taxas e câmbio chegam da API como **string decimal** e só são formatados. Nunca usar `Number()`, `parseFloat` nem aritmética sobre eles: o `float` do JavaScript perde centavos. A formatação usa `Intl.NumberFormat` com a string, que não passa por float.
2. **Apresentação separada de lógica.** Componentes recebem dados prontos e emitem eventos. As chamadas à API ficam em `src/http/`, e as regras de fluxo, como a chave de idempotência, ficam em hooks.
3. **Sem estado global.** Não há login nem sessão. Cada tipo de estado tem um único lugar:
   - Dados do servidor: TanStack Query.
   - Filtros e página do extrato: URL, via `nuqs`.
   - Fluxo de liquidação: estado local do hook.
4. **Erros como a API manda.** A API responde ProblemDetail (RFC 9457) com `title`, `detail`, `status` e `errors[]`. A tela mostra o `detail` e decide o que fazer pelo `status`.

## Stack

- Next.js (App Router) + React + TypeScript strict.
- Tailwind 4 + shadcn/ui (base Radix, estilo Mira, ícones Hugeicons).
- TanStack Query + axios.
- nuqs (estado na URL).
- react-hook-form + zod.
- ESLint + Prettier.
- Vitest para as funções puras com regra (formatação de dinheiro e data, tratamento de erro). Teste prova regra, não configuração.

## Estrutura de pastas

```text
src/
├── app/                       # Rotas (App Router)
│   ├── layout.tsx             # Fontes, Providers, sidebar + header
│   ├── providers.tsx          # QueryClient, NuqsAdapter, Tooltip, Toaster
│   ├── page.tsx               # /           Painel
│   ├── _components/           # Componentes do Painel
│   ├── receivables/           # /receivables  Pendentes (+ _components/)
│   ├── statement/             # /statement    Extrato   (+ _components/)
│   └── fx-rates/              # /fx-rates     Câmbio    (+ _components/)
├── components/
│   ├── ui/                    # shadcn/ui (gerado pela CLI; não editar à mão sem motivo)
│   └── *.tsx                  # Compartilhados: app-sidebar, app-header, notice, pagination, simulation-result
├── config/env.ts              # Variáveis de ambiente validadas com zod
├── constants/                 # Valores fixos (nav, rótulos de enums…)
├── hooks/                     # Hooks que não chamam a API direto: genéricos e de fluxo
├── http/
│   ├── client.ts              # Instância axios (baseURL, headers)
│   ├── types/<domínio>/       # Contratos da API, escritos à mão espelhando os DTOs
│   └── hooks/<domínio>/       # Função de request + query key + hook do TanStack Query
├── schemas/
├── lib/                       # Configuração de libs: utils (cn), react-query, zod
└── utils/                     # Funções puras: format (moeda, taxa, data), error-handler
```

**Pastas privadas.** No App Router, a pasta `_components/` não vira rota; é o equivalente do `-components/` do copa-manager. Um componente usado por uma única tela fica ao lado dela. Se uma segunda tela passar a usar, ele sobe para `src/components/`.

## Integração com a API

Cada endpoint segue o mesmo pacote de peças:

| Peça               | Nome                                                | Exemplo                                |
| ------------------ | --------------------------------------------------- | -------------------------------------- |
| Tipos              | `http/types/<domínio>/<ação>.ts`                    | `types/settlements/fetch-statement.ts` |
| Função de request  | `<ação>`                                            | `fetchStatement(params)`               |
| Query/mutation key | `<ação>QueryKey`                                    | `fetchStatementQueryKey(params)`       |
| Hook               | `use<Ação>` em `http/hooks/<domínio>/use-<ação>.ts` | `useFetchStatement(params)`            |

Regras:

- **Páginas e componentes nunca chamam `axios` direto**, só os hooks de `src/http/hooks`.
- **Tipos escritos à mão.** São poucos endpoints, e o contrato está no Swagger (`/v3/api-docs`). Se a API mudar, o tipo muda no mesmo PR.
- **Depois de uma mutation**, invalide as queries afetadas, por exemplo o extrato após liquidar. Sem atualização otimista: a liquidação só vale depois da confirmação do servidor.
- **Erros** passam por `utils/error-handler.ts`, que extrai `title`, `detail` e os erros por campo do ProblemDetail.

### Endpoints usados

| Tela                                         | Endpoint                                                 |
| -------------------------------------------- | -------------------------------------------------------- |
| Painel: lista de cedentes                    | `GET /assignors`                                         |
| Painel: simulação ao vivo (debounce ~300 ms) | `POST /pricing/simulations`                              |
| Painel: registrar o recebível                | `POST /receivables`                                      |
| Painel: liquidar                             | `POST /settlements` com header `Idempotency-Key`         |
| Extrato (filtros e paginação server-side)    | `GET /settlements?from&to&assignorId&currency&page&size` |
| Pendentes: lista paginada                    | `GET /receivables?status=PENDING&page&size`              |
| Pendentes: simular e liquidar na gaveta      | `POST /pricing/simulations` e `POST /settlements`        |
| Pendentes: liquidar os selecionados em lote  | `POST /settlements/batch` com header `Idempotency-Key`   |
| Câmbio: cotação vigente                      | `GET /fx-rates/current`                                  |
| Câmbio: cotação manual                       | `POST /fx-rates`                                         |

### Idempotência na liquidação

A chave (`crypto.randomUUID()`) é gerada no primeiro clique em liquidar e guardada no estado do fluxo, junto com o `receivableId` registrado.

- Um retry depois de 503 ou erro de rede **reusa os dois**: não registra o recebível de novo e não troca a chave.
- Qualquer mudança no formulário descarta o fluxo e começa outro.
- Resposta `200` com `Idempotent-Replayed: true` quer dizer que a liquidação já tinha acontecido. A tela mostra o resultado original.
- **Lote:** a chave é do lote e fica presa à moeda. A API deriva a chave de cada item (`<lote>/<recebível>`), então reenviar o lote, ou só os itens com falha transitória, devolve como `200` o que já foi feito. A resposta é `207` quando algum item é recusado, e a gaveta mostra o resultado de cada um.

## Formulários

- react-hook-form + zod (`@hookform/resolvers`), com o schema em `src/schemas/`.
- O zod valida o formato, com o mesmo regex do backend para valores. As regras de negócio, como vencimento e cedente, continuam no backend, e as mensagens dele aparecem na tela.
- O valor é digitado e enviado como string. Nunca vira número.

## Visual

Dashboard de back-office, sóbrio:

- **Layout:** sidebar com Painel, Pendentes, Extrato e Câmbio, e header fino com o título da página.
- **Cores:** paleta neutra e uma cor de destaque (`--primary`, azul petróleo). Verde e vermelho só com significado: status e erro.
- **Números:** fonte IBM Plex, com `tabular-nums` e alinhamento à direita.
- **O que evitar:** gradientes, glow, emojis, ícone em todo título, card dentro de card e texto de marketing.

## Comandos

```bash
npm run dev          # http://localhost:3000 (API em NEXT_PUBLIC_API_URL)
npm run lint         # ESLint
npm run typecheck    # next typegen && tsc --noEmit
npm test             # Vitest
npm run format       # Prettier (escreve)
npm run format:check # Prettier (só confere; usado na CI)
npm run build
```

No Docker Compose (a partir da raiz), o serviço `frontend` sobe a build de produção (`output: 'standalone'`) em http://localhost:3000. A `NEXT_PUBLIC_API_URL` entra como build arg, porque o Next a embute no bundle: trocar a URL exige rebuild (`docker compose up -d --build frontend`). Para desenvolver, `npm run dev` fora do Docker é mais rápido; pare o container antes, porque os dois usam a porta 3000.
