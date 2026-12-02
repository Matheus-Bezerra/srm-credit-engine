import { useRef, useState } from 'react';

import { useSettleBatch } from '@/http/hooks/settlements/use-settle-batch';
import type { Currency } from '@/http/types/common';
import type { BatchSettlementItem } from '@/http/types/settlements/settle-batch';
import { type BatchKey, batchKeyFor, mergeBatchResults, retryableItems } from '@/utils/batch-settlement';
import { type ApiErrorInfo, errorHandler, isRetryable } from '@/utils/error-handler';

/*
 * Liquida um lote de pendentes numa moeda. Dois níveis de falha:
 *
 *   - a requisição inteira falha (rede, timeout, 5xx): "Tentar de novo" reenvia o lote todo com a mesma chave, e o
 *     que já tinha sido liquidado volta como 200. Um 400 (lote inválido) descarta a chave;
 *   - a requisição responde (200/207) e alguns itens são recusados: "Tentar de novo os recusados" reenvia só os de
 *     falha transitória, com a mesma chave, e o resultado novo substitui o antigo item a item.
 */

export type BatchOutcome =
  | { status: 'done'; currency: Currency; items: BatchSettlementItem[] }
  | { status: 'error'; currency: Currency; error: ApiErrorInfo; retryable: boolean };

export function useSettleBatchFlow() {
  const settleBatch = useSettleBatch();
  const batchKey = useRef<BatchKey | null>(null);
  const [outcome, setOutcome] = useState<BatchOutcome | null>(null);

  async function send(receivableIds: string[], currency: Currency) {
    const current = batchKeyFor(batchKey.current, currency, () => crypto.randomUUID());
    batchKey.current = current;
    const response = await settleBatch.mutateAsync({
      body: {
        settlements: receivableIds.map((receivableId) => ({ receivableId, paymentCurrency: currency })),
      },
      idempotencyKey: current.key,
    });
    return response.results;
  }

  function fail(error: unknown, currency: Currency) {
    const info = errorHandler(error);
    const retryable = isRetryable(info.status);
    if (!retryable) batchKey.current = null;
    setOutcome({ status: 'error', currency, error: info, retryable });
  }

  /** Primeiro envio, ou reenvio do lote inteiro depois de uma falha da requisição. */
  async function submit(receivableIds: string[], currency: Currency) {
    try {
      const items = await send(receivableIds, currency);
      setOutcome({ status: 'done', currency, items });
    } catch (error) {
      fail(error, currency);
    }
  }

  /** Reenvia só os itens recusados por falha transitória. */
  async function retryFailed() {
    if (outcome?.status !== 'done') return;
    const ids = retryableItems(outcome.items);
    if (ids.length === 0) return;
    try {
      const items = await send(ids, outcome.currency);
      setOutcome({ ...outcome, items: mergeBatchResults(outcome.items, items) });
    } catch (error) {
      fail(error, outcome.currency);
    }
  }

  function reset() {
    batchKey.current = null;
    setOutcome(null);
  }

  return { submit, retryFailed, reset, pending: settleBatch.isPending, outcome };
}
