import { useMutation, useQueryClient } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { FxRate } from '@/http/types/fx/fx-rate';
import type { RegisterManualFxRateBody } from '@/http/types/fx/register-manual-fx-rate';

export const registerManualFxRateMutationKey = () => [{ url: '/fx-rates', method: 'POST' }] as const;

export async function registerManualFxRate(body: RegisterManualFxRateBody) {
  const res = await api.post<FxRate>('/fx-rates', body);
  return res.data;
}

export function useRegisterManualFxRate() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationKey: registerManualFxRateMutationKey(),
    mutationFn: registerManualFxRate,
    // A cotação nova pode virar a vigente e muda as simulações em USD: as duas ficam velhas no cache.
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: [{ url: '/fx-rates/current' }] }),
        queryClient.invalidateQueries({ queryKey: [{ url: '/pricing/simulations' }] }),
      ]),
  });
}
