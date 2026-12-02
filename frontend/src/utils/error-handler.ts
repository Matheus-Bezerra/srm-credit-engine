import { isAxiosError } from 'axios';

import type { ProblemDetail } from '@/http/types/common';

export type ApiErrorInfo = {
  /** Status HTTP; `null` quando não houve resposta (API fora do ar, timeout, CORS). */
  status: number | null;
  title: string;
  description: string;
  /** Erros por campo da validação (400), para mostrar ao lado de cada input. */
  fieldErrors: Record<string, string[]>;
};

function isProblemDetail(data: unknown): data is ProblemDetail {
  return typeof data === 'object' && data !== null && 'title' in data && 'status' in data;
}

/** Traduz qualquer erro de chamada à API num formato único para a tela. A mensagem vem da API sempre que existir. */
export function errorHandler(error: unknown): ApiErrorInfo {
  if (isAxiosError(error)) {
    const data: unknown = error.response?.data;

    if (isProblemDetail(data)) {
      return {
        status: data.status,
        title: data.title,
        description: data.detail ?? data.title,
        fieldErrors: Object.fromEntries((data.errors ?? []).map((e) => [e.field, e.messages])),
      };
    }

    if (!error.response) {
      return {
        status: null,
        title: 'API indisponível',
        description: 'Não foi possível falar com a API. Verifique a conexão e tente de novo.',
        fieldErrors: {},
      };
    }

    return {
      status: error.response.status,
      title: 'Erro inesperado',
      description: `A API respondeu ${error.response.status} sem detalhes.`,
      fieldErrors: {},
    };
  }

  return {
    status: null,
    title: 'Erro inesperado',
    description: 'Ocorreu um erro inesperado.',
    fieldErrors: {},
  };
}
