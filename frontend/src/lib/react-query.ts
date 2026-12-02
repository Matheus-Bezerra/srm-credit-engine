import { QueryClient } from '@tanstack/react-query';

/**
 * Sem retry automático: um 409/422 é resposta definitiva, e repetir um 503 de câmbio é decisão do operador
 * (o retry da liquidação reusa a mesma Idempotency-Key, ver use-settle-flow).
 */
export function makeQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: 0,
        refetchOnWindowFocus: false,
        staleTime: 30_000,
      },
      mutations: {
        retry: 0,
      },
    },
  });
}
