import { keepPreviousData, useQuery } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { FetchStatementParams, FetchStatementResponse } from '@/http/types/settlements/fetch-statement';

/** Começa com o mesmo `{ url: '/settlements' }` que a liquidação invalida: uma liquidação nova marca o extrato como velho. */
export const fetchStatementQueryKey = (params: FetchStatementParams) =>
  [{ url: '/settlements', params }] as const;

export async function fetchStatement(params: FetchStatementParams, signal?: AbortSignal) {
  const res = await api.get<FetchStatementResponse>('/settlements', { params, signal });
  return res.data;
}

export function useFetchStatement(params: FetchStatementParams) {
  return useQuery({
    queryKey: fetchStatementQueryKey(params),
    queryFn: ({ signal }) => fetchStatement(params, signal),
    placeholderData: keepPreviousData,
  });
}
