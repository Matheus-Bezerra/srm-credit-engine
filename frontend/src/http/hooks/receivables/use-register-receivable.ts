import { useMutation, useQueryClient } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { Receivable, RegisterReceivableBody } from '@/http/types/receivables/register-receivable';

export const registerReceivableMutationKey = () => [{ url: '/receivables' }] as const;

export async function registerReceivable(body: RegisterReceivableBody) {
  const res = await api.post<Receivable>('/receivables', body);
  return res.data;
}

export function useRegisterReceivable() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationKey: registerReceivableMutationKey(),
    mutationFn: registerReceivable,
    // Um recebível novo entra PENDING: a lista de pendentes em cache fica velha.
    onSuccess: () => queryClient.invalidateQueries({ queryKey: [{ url: '/receivables' }] }),
  });
}
