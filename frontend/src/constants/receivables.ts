import type { Currency, ReceivableType } from '@/http/types/common';

export const RECEIVABLE_TYPE_LABELS: Record<ReceivableType, string> = {
  DUPLICATA_MERCANTIL: 'Duplicata mercantil',
  CHEQUE_PRE_DATADO: 'Cheque pré-datado',
};

export const CURRENCY_LABELS: Record<Currency, string> = {
  BRL: 'BRL (real)',
  USD: 'USD (dólar)',
};

export const FX_SOURCE_LABELS = {
  MOCK: 'Provedor (simulado)',
  MANUAL: 'Manual',
} as const;

/** Teto do POST /settlements/batch (decisão nossa, ver DECISIONS.md). O painel não deixa selecionar mais que isso. */
export const MAX_BATCH_ITEMS = 100;
