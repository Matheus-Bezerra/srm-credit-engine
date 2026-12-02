/**
 * Valor decimal como a API devolve: string ("92859.94", "0.015", "5.4321"). O alias deixa explícito que o campo é
 * dinheiro, taxa ou câmbio e não pode virar `number` (ver utils/format).
 */
export type DecimalString = string;

/** Data `yyyy-MM-dd`, no calendário de Brasília. */
export type IsoDate = string;

/** Data-hora de Brasília sem offset, `yyyy-MM-ddTHH:mm:ss` (ex.: "2026-11-30T22:23:07"). */
export type IsoLocalDateTime = string;

export type PageResponse<T> = {
  content: T[];
  /** Começa em 0. */
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

/** Erro da API (RFC 9457). `errors` só vem nas falhas de validação (400). */
export type ProblemDetail = {
  type?: string;
  title: string;
  status: number;
  detail?: string;
  instance?: string;
  errors?: { field: string; messages: string[] }[];
};

export type Currency = 'BRL' | 'USD';

export type ReceivableType = 'DUPLICATA_MERCANTIL' | 'CHEQUE_PRE_DATADO';
