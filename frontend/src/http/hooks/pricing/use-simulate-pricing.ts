import { keepPreviousData, useQuery } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { SimulatePricingBody, SimulatePricingResponse } from '@/http/types/pricing/simulate-pricing';

export const simulatePricingQueryKey = (body: SimulatePricingBody | null) =>
  [{ url: '/pricing/simulations', body }] as const;

export async function simulatePricing(body: SimulatePricingBody, signal?: AbortSignal) {
  const res = await api.post<SimulatePricingResponse>('/pricing/simulations', body, { signal });
  return res.data;
}

/**
 * A simulação é um POST, mas não grava nada: por isso é query, não mutation. Assim ganha cache por entrada (voltar a
 * um valor já digitado não chama a API) e cancelamento da chamada anterior quando a entrada muda (o `signal`).
 *
 * `body` nulo desliga a query (formulário incompleto). `keepPreviousData` mantém o último resultado na tela enquanto
 * o novo carrega, para não piscar a cada tecla.
 */
export function useSimulatePricing(body: SimulatePricingBody | null) {
  return useQuery({
    queryKey: simulatePricingQueryKey(body),
    queryFn: ({ signal }) => simulatePricing(body!, signal),
    enabled: body !== null,
    placeholderData: keepPreviousData,
    // A cotação USD muda a cada 15 min; um resultado de 30 s atrás ainda vale para a tela.
    staleTime: 30_000,
  });
}
