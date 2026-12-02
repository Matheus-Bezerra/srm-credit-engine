import { useQuery } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { FetchAssignorsResponse } from '@/http/types/assignors/fetch-assignors';

export const fetchAssignorsQueryKey = () => [{ url: '/assignors' }] as const;

export async function fetchAssignors() {
  const res = await api.get<FetchAssignorsResponse>('/assignors');
  return res.data;
}

/** Cedentes são dados de referência (seed, sem CRUD): buscados uma vez por sessão. */
export function useFetchAssignors() {
  return useQuery({
    queryKey: fetchAssignorsQueryKey(),
    queryFn: fetchAssignors,
    staleTime: Infinity,
  });
}
