import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query';

import { api } from '@/http/client';
import type {
  FetchReceivablesParams,
  FetchReceivablesResponse,
} from '@/http/types/receivables/fetch-receivables';

/** Começa com `{ url: '/receivables' }`: registrar ou liquidar invalida a lista por prefixo. */
export const fetchReceivablesQueryKey = (params: FetchReceivablesParams) =>
  [{ url: '/receivables', params }] as const;

export async function fetchReceivables(params: FetchReceivablesParams, signal?: AbortSignal) {
  const res = await api.get<FetchReceivablesResponse>('/receivables', { params, signal });
  return res.data;
}

export function useFetchReceivables(params: FetchReceivablesParams) {
  return useQuery({
    queryKey: fetchReceivablesQueryKey(params),
    queryFn: ({ signal }) => fetchReceivables(params, signal),
    placeholderData: keepPreviousData,
  });
}

export function useLoadReceivables() {
  const queryClient = useQueryClient();

  return (params: FetchReceivablesParams) =>
    queryClient.query({
      queryKey: fetchReceivablesQueryKey(params),
      queryFn: ({ signal }) => fetchReceivables(params, signal),
    });
}
