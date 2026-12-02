import { useMutation, useQueryClient } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { SettleBatchResponse, SettleBatchVariables } from '@/http/types/settlements/settle-batch';

export const settleBatchMutationKey = () => [{ url: '/settlements/batch', method: 'POST' }] as const;

/*
 * O lote roda em sequência numa só requisição. Com o câmbio fora, cada item em USD espera até ~6,6 s antes de o
 * circuito abrir (DECISIONS), então o timeout padrão de 15 s do cliente cortaria um lote que ainda está andando.
 * Se mesmo assim estourar, o reenvio com a mesma chave é seguro: os itens já feitos voltam como 200.
 */
const BATCH_TIMEOUT_MS = 60_000;

export async function settleBatch({
  body,
  idempotencyKey,
}: SettleBatchVariables): Promise<SettleBatchResponse> {
  // 207 é 2xx: o axios entrega como sucesso, e a falha de cada item vem no próprio item.
  const res = await api.post<SettleBatchResponse>('/settlements/batch', body, {
    headers: { 'Idempotency-Key': idempotencyKey },
    timeout: BATCH_TIMEOUT_MS,
  });
  return res.data;
}

export function useSettleBatch() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationKey: settleBatchMutationKey(),
    mutationFn: settleBatch,
    // onSettled, não onSuccess: se a resposta se perdeu (rede, timeout), parte do lote pode já estar liquidada.
    onSettled: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: [{ url: '/settlements' }] }),
        queryClient.invalidateQueries({ queryKey: [{ url: '/receivables' }] }),
      ]),
  });
}
