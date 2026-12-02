import { useMutation } from '@tanstack/react-query';

import { api } from '@/http/client';
import type { Receivable, RegisterReceivableBody } from '@/http/types/receivables/register-receivable';

export const registerReceivableMutationKey = () => [{ url: '/receivables' }] as const;

export async function registerReceivable(body: RegisterReceivableBody) {
  const res = await api.post<Receivable>('/receivables', body);
  return res.data;
}

export function useRegisterReceivable() {
  return useMutation({
    mutationKey: registerReceivableMutationKey(),
    mutationFn: registerReceivable,
  });
}
