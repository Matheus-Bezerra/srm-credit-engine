import { useMutation, useQueryClient } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { Settlement } from '@/http/types/settlements/settlement';
import type {
  SettleReceivableResult,
  SettleReceivableVariables,
} from '@/http/types/settlements/settle-receivable';

export const settleReceivableMutationKey = () => [{ url: '/settlements', method: 'POST' }] as const;

export async function settleReceivable({
  body,
  idempotencyKey,
}: SettleReceivableVariables): Promise<SettleReceivableResult> {
  const res = await api.post<Settlement>('/settlements', body, {
    headers: { 'Idempotency-Key': idempotencyKey },
  });
  return {
    settlement: res.data,
    // O axios entrega os headers em minúsculas; a API só manda este no 200 de replay.
    replayed: res.headers['idempotent-replayed'] === 'true',
  };
}

export function useSettleReceivable() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationKey: settleReceivableMutationKey(),
    mutationFn: settleReceivable,
    // A liquidação entra no extrato e tira o recebível dos pendentes: as duas listas em cache ficam velhas (por prefixo).
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: [{ url: '/settlements' }] }),
        queryClient.invalidateQueries({ queryKey: [{ url: '/receivables' }] }),
      ]),
  });
}
