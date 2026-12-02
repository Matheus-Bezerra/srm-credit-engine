import { useQuery } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { FxRate } from '@/http/types/fx/fx-rate';

export const fetchCurrentFxRateQueryKey = () => [{ url: '/fx-rates/current' }] as const;

/** Só USD/BRL é operado; a API usa esse par por padrão. */
export async function fetchCurrentFxRate(signal?: AbortSignal) {
  const res = await api.get<FxRate>('/fx-rates/current', { signal });
  return res.data;
}

export function useFetchCurrentFxRate() {
  return useQuery({
    queryKey: fetchCurrentFxRateQueryKey(),
    queryFn: ({ signal }) => fetchCurrentFxRate(signal),
    // A cotação do provedor muda a cada 15 min; 30 s de cache evita consultar o provedor a cada visita.
    staleTime: 30_000,
  });
}
