import { parseAsInteger, useQueryState } from 'nuqs';

import { useFetchReceivables } from '@/http/hooks/receivables/use-fetch-receivables';
import type { FetchReceivablesParams } from '@/http/types/receivables/fetch-receivables';

export const PENDING_PAGE_SIZE = 20;

/** Pendentes paginados, com a página na URL (começa em 1 na URL; a API conta a partir de 0). */
export function usePendingReceivables() {
  const [page, setPage] = useQueryState('page', parseAsInteger.withDefault(1));
  const params: FetchReceivablesParams = {
    status: 'PENDING',
    page: Math.max(page, 1) - 1,
    size: PENDING_PAGE_SIZE,
  };

  return { query: useFetchReceivables(params), page: params.page + 1, setPage };
}
