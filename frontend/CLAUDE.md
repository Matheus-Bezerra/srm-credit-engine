# CLAUDE.md (frontend)

Vale junto com o `CLAUDE.md` da raiz (regras de git, commits, idioma). Aqui ficam só as regras do frontend.

**Leia antes de qualquer tarefa:** [docs/architecture.md](docs/architecture.md), com a estrutura de pastas, o padrão de integração com a API e a direção visual.

## Regras que não se negociam

- **Dinheiro é string.** Nada de `Number()`, `parseFloat` ou conta com valor, taxa ou câmbio. O frontend só formata o que a API devolve (`src/utils/format.ts`).
- **API só via `src/http/`.** Componentes e páginas usam os hooks de `src/http/hooks/<domínio>/`, nunca `axios` direto.
- **Sem estado global.** Dados da API ficam no TanStack Query, filtros na URL (`nuqs`) e o resto em estado local. Para adicionar Zustand ou Context com dados, é preciso justificar no `DECISIONS.md`.
- **Liquidação idempotente.** O retry reusa a mesma `Idempotency-Key` e o mesmo `receivableId`. O botão fica desabilitado enquanto envia.
- **Erros da API** passam por `src/utils/error-handler.ts`, e a tela mostra o `detail` do ProblemDetail.
- **Código em inglês**: nomes, rotas (`/statement`), arquivos em kebab-case. **Textos de tela em português.**
- **Datas da API** chegam sem offset (horário de Brasília) e são formatadas como texto, sem `new Date()`, para não deslocar o fuso.

## Componentes

- `src/components/ui/` é gerado pelo shadcn: adicione com `shadcn add <componente>` e evite editar à mão. Fica fora do lint e do Prettier.
- Componente usado por uma só tela fica em `app/<rota>/_components/`; se uma segunda tela passar a usar, ele sobe para `src/components/`.
- Hooks ficam em `src/hooks/` (fluxo, debounce) ou `src/http/hooks/` (chamada à API). Schemas de formulário ficam em `src/schemas/`.
- Separe apresentação e lógica: o componente recebe props, e o hook cuida da query, da mutation e do fluxo.

## Antes de dizer que terminou

```bash
npm run lint && npm run typecheck && npm test && npm run format:check && npm run build
```
