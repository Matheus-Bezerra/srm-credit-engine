import type { Currency } from '@/http/types/common';
import type { BatchSettlementItem } from '@/http/types/settlements/settle-batch';
import { isRetryable } from '@/utils/error-handler';

/*
 * Regras do lote no painel, sem React, para poderem ser testadas sozinhas.
 *
 * A API deriva a chave de cada item como `<chave do lote>/<recebível>`. Então reenviar com a mesma chave de lote,
 * o lote inteiro ou só parte dele, nunca liquida um item duas vezes: o que já foi feito volta como 200.
 */

/** A chave do lote e a moeda para a qual ela foi criada. */
export type BatchKey = { key: string; currency: Currency };

/**
 * Mesma moeda reaproveita a chave (é o mesmo pedido). Outra moeda é outro pedido e precisa de chave nova: a API
 * recusa com 422 a mesma chave de item com moeda diferente.
 */
export function batchKeyFor(last: BatchKey | null, currency: Currency, newKey: () => string): BatchKey {
  return last?.currency === currency ? last : { key: newKey(), currency };
}

export const isItemSettled = (item: BatchSettlementItem) => item.status < 300;

/** Itens que vale reenviar: falha transitória (5xx, como o 503 sem câmbio). 404/409/422 são definitivos. */
export function retryableItems(items: BatchSettlementItem[]): string[] {
  return items
    .filter((item) => !isItemSettled(item) && isRetryable(item.status))
    .map((item) => item.receivableId);
}

/** O resultado de um reenvio substitui o do mesmo recebível; a ordem é a do primeiro envio. */
export function mergeBatchResults(
  previous: BatchSettlementItem[],
  next: BatchSettlementItem[],
): BatchSettlementItem[] {
  const byId = new Map(next.map((item) => [item.receivableId, item]));
  return previous.map((item) => byId.get(item.receivableId) ?? item);
}
