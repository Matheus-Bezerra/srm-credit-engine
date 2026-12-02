import axios from 'axios';

import { env } from '@/config/env';

/**
 * Única instância HTTP do app. Os hooks de `src/http/hooks` usam esta; páginas e componentes nunca chamam axios.
 *
 * O timeout fica acima do pior caso da API com o câmbio fora (3 tentativas de 2 s + backoff ≈ 7 s), para o 503 dela
 * chegar à tela em vez de um erro de rede genérico do navegador.
 */
export const api = axios.create({
  baseURL: env.NEXT_PUBLIC_API_URL,
  headers: { 'Content-Type': 'application/json' },
  timeout: 15_000,
});
