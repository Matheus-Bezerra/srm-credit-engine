import { useRef, useState } from 'react';

import { isRetryable } from '@/hooks/use-settle-flow';
import { useSettleReceivable } from '@/http/hooks/settlements/use-settle-receivable';
import type { Currency } from '@/http/types/common';
import type { SettleReceivableResult } from '@/http/types/settlements/settle-receivable';
import { type ApiErrorInfo, errorHandler } from '@/utils/error-handler';

/*
 * Liquida um recebível que já está cadastrado (pendente). Mesma regra do painel: o retry de uma falha transitória
 * reusa a Idempotency-Key, então uma resposta perdida nunca vira um segundo pagamento. Trocar a moeda é outra
 * liquidação e gera chave nova (a API recusa a mesma chave com moeda diferente).
 */

type SettleRequest = { receivableId: string; paymentCurrency: Currency };

type PendingSettlement = SettleRequest & { idempotencyKey: string };

export type PendingSettleOutcome =
  | { status: 'success'; request: SettleRequest; result: SettleReceivableResult }
  | { status: 'error'; request: SettleRequest; error: ApiErrorInfo; retryable: boolean };

const isSameRequest = (a: SettleRequest, b: SettleRequest) =>
  a.receivableId === b.receivableId && a.paymentCurrency === b.paymentCurrency;

export function useSettlePending() {
  const settle = useSettleReceivable();
  const pendingSettlement = useRef<PendingSettlement | null>(null);
  const [outcome, setOutcome] = useState<PendingSettleOutcome | null>(null);

  async function submit(request: SettleRequest): Promise<PendingSettleOutcome> {
    const last = pendingSettlement.current;
    const current =
      last && isSameRequest(last, request) ? last : { ...request, idempotencyKey: crypto.randomUUID() };
    pendingSettlement.current = current;

    try {
      const result = await settle.mutateAsync({
        body: { receivableId: current.receivableId, paymentCurrency: current.paymentCurrency },
        idempotencyKey: current.idempotencyKey,
      });
      pendingSettlement.current = null;
      const next: PendingSettleOutcome = { status: 'success', request, result };
      setOutcome(next);
      return next;
    } catch (error) {
      const info = errorHandler(error);
      const retryable = isRetryable(info.status);
      if (!retryable) pendingSettlement.current = null;
      const next: PendingSettleOutcome = { status: 'error', request, error: info, retryable };
      setOutcome(next);
      return next;
    }
  }

  return { submit, pending: settle.isPending, outcome, reset: () => setOutcome(null) };
}
