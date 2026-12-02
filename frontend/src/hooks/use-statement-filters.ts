import { parseAsInteger, parseAsString, parseAsStringLiteral, useQueryStates } from 'nuqs';

import type { Currency } from '@/http/types/common';
import type { FetchStatementParams } from '@/http/types/settlements/fetch-statement';

export const STATEMENT_PAGE_SIZE = 20;

export type StatementFilterValues = {
  from: string | null;
  to: string | null;
  assignorId: string | null;
  currency: Currency | null;
};

const statementSearchParams = {
  from: parseAsString,
  to: parseAsString,
  assignorId: parseAsString,
  currency: parseAsStringLiteral(['BRL', 'USD'] as const),
  page: parseAsInteger.withDefault(1),
  /** Liquidação aberta na gaveta: na URL, para recarregar ou compartilhar o link reabrir o detalhe. */
  settlement: parseAsString,
};

export function useStatementFilters() {
  const [filters, setFilters] = useQueryStates(statementSearchParams);

  const params: FetchStatementParams = {
    from: filters.from ?? undefined,
    to: filters.to ?? undefined,
    assignorId: filters.assignorId ?? undefined,
    currency: filters.currency ?? undefined,
    page: Math.max(filters.page, 1) - 1,
    size: STATEMENT_PAGE_SIZE,
  };

  return {
    filters,
    params,
    applyFilters: (applied: StatementFilterValues) =>
      setFilters({ ...applied, page: null, settlement: null }),
    setPage: (page: number) => setFilters({ page, settlement: null }),
    selectSettlement: (id: string | null) => setFilters({ settlement: id }),
    clearFilters: () =>
      setFilters({ from: null, to: null, assignorId: null, currency: null, page: null, settlement: null }),
    hasFilters: Boolean(filters.from || filters.to || filters.assignorId || filters.currency),
  };
}
